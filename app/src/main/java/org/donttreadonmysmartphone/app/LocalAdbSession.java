package org.donttreadonmysmartphone.app;

import android.content.Context;
import android.os.Build;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.security.PrivateKey;
import java.security.cert.Certificate;
import java.util.UUID;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import io.github.muntashirakon.adb.AbsAdbConnectionManager;
import io.github.muntashirakon.adb.AdbStream;

/** Experimental local ADB client. No remote hosts, no automatic pairing, no root requirement. */
final class LocalAdbSession {
    private static final String HOST = "127.0.0.1";
    private static final int MAX_OUTPUT = 128 * 1024;
    static final long MAX_APK = 1024L*1024*1024;
    private static final ScheduledExecutorService DEADLINES = Executors.newSingleThreadScheduledExecutor();
    private static LocalAdbSession instance;
    private final Context context;
    private Manager manager;
    private volatile boolean ready;
    private LocalAdbSession(Context c) { context = c.getApplicationContext(); }
    static synchronized LocalAdbSession get(Context c) {
        if (instance == null) instance = new LocalAdbSession(c);
        return instance;
    }
    boolean isReady() { return ready; }
    private static void checkPort(int port) {
        if (port < 1 || port > 65535) throw new IllegalArgumentException("Porta inválida.");
    }
    private static void checkApi() {
        if (Build.VERSION.SDK_INT < 30) throw new UnsupportedOperationException("Pareamento sem fio nativo requer Android 11+.");
    }
    private Manager manager() throws Exception {
        if (manager == null) manager = new Manager(LocalAdbIdentity.load(context));
        return manager;
    }
    synchronized void pair(int port, String code) throws Exception {
        checkApi(); checkPort(port);
        if (code == null || !code.matches("[0-9]{6}")) throw new IllegalArgumentException("Informe os seis dígitos do Android.");
        if (ready) throw new IOException("Desconecte a sessão antes de parear.");
        LocalAdbEvents.add(LocalAdbEvents.Event.PAIR_STARTED);
        try {
            if (!manager().pair(HOST,port,code)) throw new IOException("Pareamento recusado.");
            LocalAdbEvents.add(LocalAdbEvents.Event.PAIR_OK);
        } catch (Exception e) {
            LocalAdbEvents.add(LocalAdbEvents.Event.PAIR_FAILED);
            throw e;
        }
    }
    synchronized void connect(int port) throws Exception {
        checkApi(); checkPort(port);
        if (ready && manager != null && manager.isConnected()) throw new IOException("Desconecte a sessão atual antes de conectar novamente.");
        ready = false;
        LocalAdbEvents.add(LocalAdbEvents.Event.CONNECT_STARTED);
        Manager m = null;
        try {
            // A disconnected transport may have destroyed its key object.
            if (manager != null) {
                try { manager.close(); } finally { manager = null; }
            }
            m = manager();
            if (!m.connect(HOST,port)) throw new IOException("Conexão ADB não confirmada.");
            Result result = exchange("id -u",null,20);
            if (result.exit != 0 || !"2000".equals(result.output.trim())) throw new IOException("UID shell 2000 não confirmado.");
            ready = true;
            LocalAdbEvents.add(LocalAdbEvents.Event.CONNECT_UID_2000);
        } catch (Exception e) {
            ready = false;
            LocalAdbEvents.add(LocalAdbEvents.Event.CONNECT_FAILED);
            if (m != null) { try { m.close(); } catch (Exception ignored) {} }
            manager = null;
            throw e;
        }
    }
    synchronized void disconnect() throws Exception {
        ready = false;
        try { if (manager != null) manager.close(); }
        finally { manager = null; LocalAdbEvents.add(LocalAdbEvents.Event.DISCONNECTED); }
    }
    synchronized String execute(String command) throws Exception {
        requireReady();
        if (command == null || command.trim().isEmpty() || command.indexOf(0) >= 0) throw new IllegalArgumentException("Comando inválido.");
        Result r = exchange(command,null,25);
        return r.output + "\n[exit=" + r.exit + ", uid=2000, ADB local]";
    }
    synchronized String install(File apk) throws Exception {
        requireReady();
        long size = apk.length();
        if (!apk.isFile() || size <= 0 || size > MAX_APK) throw new IOException("APK ausente, vazio ou acima do limite de 1 GiB.");
        // Standard Android package installation; never change verifier, downgrade or signature rules.
        LocalAdbEvents.add(LocalAdbEvents.Event.INSTALL_STARTED);
        Result r;
        try { r = exchange("cmd package install -r -S "+size,apk,600); }
        catch (Exception e) { LocalAdbEvents.add(LocalAdbEvents.Event.INSTALL_UNCONFIRMED); throw e; }
        if (r.exit != 0 || !Pattern.compile("(?m)^Success\\s*$").matcher(r.output).find()) {
            Matcher failure = Pattern.compile("\\bINSTALL_(?:FAILED|PARSE_FAILED)_[A-Z0-9_]{1,100}\\b").matcher(r.output);
            LocalAdbEvents.add(LocalAdbEvents.Event.INSTALL_REFUSED, failure.find() ? failure.group() : null);
            return "Instalação não confirmada pelo Android (exit="+r.exit+").\n"+r.output;
        }
        LocalAdbEvents.add(LocalAdbEvents.Event.INSTALL_OK);
        return "Android informou instalação bem-sucedida.\n"+r.output;
    }
    private void requireReady() throws IOException {
        if (!ready || manager == null || !manager.isConnected()) {
            ready = false; throw new IOException("ADB local não conectado.");
        }
    }
    private static String quote(String s) { return "'"+s.replace("'","'\\''")+"'"; }
    private Result exchange(String command, File payload, int seconds) throws Exception {
        String marker = "__DTOMS_"+UUID.randomUUID().toString().replace("-","")+"__=";
        String wrapped = "/system/bin/sh -c "+quote(command)+"; r=$?; printf '\\n"+marker+"%s\\n' \"$r\"";
        // exec service supplies raw stdin for APKs; shell service handles command output.
        String service = (payload == null ? "shell:" : "exec:") + wrapped;
        AtomicBoolean timedOut = new AtomicBoolean(false);
        try (AdbStream stream = manager.openStream(service)) {
            ScheduledFuture<?> deadline = DEADLINES.schedule(()->{
                timedOut.set(true);
                try { stream.close(); } catch (Exception ignored) {}
            },seconds,TimeUnit.SECONDS);
            try {
                if (payload != null) {
                    try (InputStream in = new FileInputStream(payload)) {
                        byte[] b = new byte[4096]; int n;
                        while ((n=in.read(b))!=-1) {
                            if (timedOut.get()) throw new IOException("Tempo limite.");
                            stream.write(b,0,n); stream.flush();
                        }
                    }
                }
                ByteArrayOutputStream capture = new ByteArrayOutputStream();
                byte[] b = new byte[4096];
                String tail = "";
                Pattern end = Pattern.compile("(?m)^"+Pattern.quote(marker)+"([0-9]{1,3})\\r?\\n");
                while (!timedOut.get()) {
                    int n=stream.read(b,0,b.length);
                    if(n<0) break;
                    int keep=Math.min(n,MAX_OUTPUT-capture.size());
                    if(keep>0)capture.write(b,0,keep);
                    tail += new String(b,0,n,StandardCharsets.UTF_8);
                    Matcher m=end.matcher(tail);
                    if(m.find()) {
                        if(timedOut.get())break;
                        String output=new String(capture.toByteArray(),StandardCharsets.UTF_8);
                        int markerPos=output.indexOf(marker);
                        if(markerPos>=0) output=output.substring(0,markerPos);
                        else if(capture.size()>=MAX_OUTPUT) output+="\n[saída limitada a 128 KiB]";
                        return new Result(output.trim(),Integer.parseInt(m.group(1)));
                    }
                    if(tail.length()>256)tail=tail.substring(tail.length()-256);
                }
                throw new IOException("Resposta final não confirmada; não repetir operação automaticamente.");
            } finally { deadline.cancel(false); }
        } catch (IOException e) {
            ready=false;
            throw new IOException(timedOut.get()?"Tempo limite; resultado da operação desconhecido. Verifique antes de repetir.": "ADB: resposta não confirmada.",e);
        }
    }
    private static final class Result {
        final String output; final int exit;
        Result(String output,int exit){this.output=output;this.exit=exit;}
    }
    private static final class Manager extends AbsAdbConnectionManager {
        private final LocalAdbIdentity identity;
        Manager(LocalAdbIdentity identity) {
            this.identity=identity; setApi(Build.VERSION.SDK_INT);
            setHostAddress(HOST); setTimeout(15,TimeUnit.SECONDS);
        }
        @Override protected PrivateKey getPrivateKey(){return identity.key;}
        @Override protected Certificate getCertificate(){return identity.certificate;}
        @Override protected String getDeviceName(){return "Dont-Tread-On-My-Smartphone";}
    }
}
