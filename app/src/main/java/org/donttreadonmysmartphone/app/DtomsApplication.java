package org.donttreadonmysmartphone.app;

import android.content.Context;
import android.util.AtomicFile;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.charset.StandardCharsets;

/** Private last Java crash; no messages, input, contacts, credentials or remote telemetry. */
public final class DtomsApplication extends org.enterprise.sostoque.SosApp {
    private static AtomicFile file(Context context) {
        return new AtomicFile(new File(context.getNoBackupFilesDir(),"last-java-crash.txt"));
    }
    @Override public void onCreate() {
        Thread.UncaughtExceptionHandler previous = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try {
                StringBuilder report = new StringBuilder("Falha Java — versão ").append(BuildConfig.VERSION_NAME).append('\n');
                Throwable current=error;
                for(int i=0;i<4 && current!=null;i++,current=current.getCause()){
                    report.append(current.getClass().getName()).append('\n');
                    StackTraceElement[] frames=current.getStackTrace();
                    for(int j=0;j<Math.min(frames.length,24);j++) {
                        StackTraceElement frame=frames[j];
                        report.append(frame.getClassName()).append('.').append(frame.getMethodName())
                            .append(':').append(frame.getLineNumber()).append('\n');
                    }
                }
                AtomicFile target=file(this);
                FileOutputStream out=target.startWrite();
                try { out.write(report.toString().getBytes(StandardCharsets.UTF_8)); target.finishWrite(out); }
                catch(Exception e){target.failWrite(out);}
            } catch(Throwable ignored) {}
            finally {
                if(previous!=null) previous.uncaughtException(thread,error);
                else android.os.Process.killProcess(android.os.Process.myPid());
            }
        });
        super.onCreate();
    }
    static String lastCrash(Context context) {
        try {
            AtomicFile target=file(context);
            if(target.getBaseFile().length()>65536) return "Relatório de crash acima do limite.";
            return new String(target.readFully(),StandardCharsets.UTF_8);
        }catch(Exception ignored){return "Nenhum crash Java registrado.";}
    }
    static void clearCrash(Context context){file(context).delete();}
}
