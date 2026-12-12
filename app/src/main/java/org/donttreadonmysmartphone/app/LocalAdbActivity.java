package org.donttreadonmysmartphone.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.InputType;
import android.widget.*;
import java.io.*;
import java.security.MessageDigest;
import java.util.concurrent.*;

/** Private screen. The user initiates pairing, connection and every installation. */
public final class LocalAdbActivity extends Activity {
    private static final int PICK_APK=171, EXPORT_LOG=173;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private TextView status;
    private EditText pairPort,code,connectPort;
    private LinearLayout root;
    private boolean busy;
    private File pending;
    private LocalAdbSession session;
    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        session=LocalAdbSession.get(this);
        ScrollView scroll=new ScrollView(this);
        root=new LinearLayout(this); root.setOrientation(LinearLayout.VERTICAL);
        int p=(int)(16*getResources().getDisplayMetrics().density);root.setPadding(p,p,p,p);
        scroll.addView(root);SafeScreenInsets.attach(this,scroll);setContentView(scroll);scroll.requestApplyInsets();
        text("Motor ADB local — experimental",24);
        text("Somente o próprio aparelho (127.0.0.1). Android 11+ com Depuração sem fio disponível. Não concede root. Não altera Play Protect nem regras de assinatura. Revogue o pareamento nas opções do Android quando não precisar.",16);
        status=text(session.isReady()?"UID 2000 verificado":"Desconectado",18);
        button("Abrir opções do desenvolvedor",()->startActivity(new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)));
        text("1. Prepare a notificação de pareamento e abra as opções do desenvolvedor. Na Depuração sem fio, escolha Parear dispositivo com código. Na notificação, responda apenas com os seis dígitos. A porta é detectada por mDNS, apenas no próprio aparelho. Caso a descoberta falhe, use os campos manuais.",16);
        button("Preparar notificação de pareamento",()->{
            if(Build.VERSION.SDK_INT<30){status.setText("Requer Android 11+.");return;}
            if(Build.VERSION.SDK_INT>=33 && checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)!=android.content.pm.PackageManager.PERMISSION_GRANTED){
                requestPermissions(new String[]{android.Manifest.permission.POST_NOTIFICATIONS},172);return;
            }
            LocalAdbPairService.prepare(this);
            status.setText("Notificação preparada. Abra a Depuração sem fio. Não envie o código a ninguém.");
        });
        pairPort=field("Porta de pareamento",false); code=field("Código de seis dígitos",true);
        button("Parear com autorização",()->{
            String secret=code.getText().toString();code.setText("");
            try {int port=Integer.parseInt(pairPort.getText().toString());run(()->{session.pair(port,secret);return "Pareado. Agora informe a porta principal da Depuração sem fio.";});}
            catch(NumberFormatException e){status.setText("Porta inválida.");}
        });
        button("Conectar automaticamente e verificar UID",()->run(()->{
            session.connect(LocalAdbDiscovery.findPort(this,false));return "ADB local conectado — UID 2000 verificado.";
        }));
        text("Alternativa manual: informe a porta principal de Depuração sem fio.",16);
        connectPort=field("Porta da conexão",false);
        button("Conectar e verificar UID",()->{
            try {int port=Integer.parseInt(connectPort.getText().toString());run(()->{session.connect(port);return "ADB local conectado — UID 2000 verificado.";});}
            catch(NumberFormatException e){status.setText("Porta inválida.");}
        });
        button("Desconectar ADB local",()->run(()->{session.disconnect();return "Desconectado. Para remover a autorização, esqueça o dispositivo pareado nas configurações Android.";}));
        button("Escolher APK para instalação por ADB",()->{
            if(busy||!session.isReady()){status.setText("Conecte o ADB local primeiro.");return;}
            Intent i=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("application/vnd.android.package-archive").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(i,PICK_APK);
        });
        button("Exportar diagnóstico ADB em TXT",()->{
            Intent intent=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain").putExtra(Intent.EXTRA_TITLE,"DTOMS-ADB-diagnostico.txt");
            startActivityForResult(intent,EXPORT_LOG);
        });
        button("Voltar à administração",this::finish);
        if(Build.VERSION.SDK_INT<30)status.setText("Android 8–10: pareamento local nativo indisponível. Use o instalador Android ou um backend autorizado compatível.");
    }
    @Override protected void onResume() {
        super.onResume();
        if (!busy && status!=null && session!=null && session.isReady()) status.setText("ADB local conectado — UID 2000 verificado.");
    }
    private TextView text(String value,int size){TextView t=new TextView(this);t.setText(value);t.setTextSize(size);t.setTextIsSelectable(true);root.addView(t);return t;}
    private EditText field(String hint,boolean secret){EditText t=new EditText(this);t.setSingleLine();t.setHint(hint);t.setInputType(InputType.TYPE_CLASS_NUMBER|(secret?InputType.TYPE_NUMBER_VARIATION_PASSWORD:0));root.addView(t);return t;}
    private void button(String label,Runnable action){Button b=new Button(this);b.setText(label);b.setAllCaps(false);b.setOnClickListener(v->action.run());root.addView(b);}
    private interface Operation{String run()throws Exception;}
    private void run(Operation op){
        if(busy)return;busy=true;status.setText("Operação em andamento...");
        io.execute(()->{
            String result;
            try{result=op.run();}catch(Exception | LinkageError e){LocalAdbEvents.add(LocalAdbEvents.Event.INTERNAL_ERROR);result="Falha: "+e.getClass().getSimpleName()+" — "+(e.getMessage()==null?"sem detalhe":e.getMessage());}
            final String value=result;
            runOnUiThread(()->{busy=false;if(!isFinishing()&&!isDestroyed())status.setText(value);});
        });
    }
    @Override protected void onActivityResult(int request,int result,Intent data){
        super.onActivityResult(request,result,data);
        if(request==EXPORT_LOG && result==RESULT_OK && data!=null && data.getData()!=null){
            final android.net.Uri uri=data.getData();
            io.execute(()->{
                String message;
                try(OutputStream out=getContentResolver().openOutputStream(uri,"wt")){
                    if(out==null)throw new IOException("Arquivo indisponível.");
                    String report="DTOMS — diagnóstico ADB local\nAndroid: "+Build.VERSION.RELEASE+" / API "+Build.VERSION.SDK_INT
                        +"\nModelo: "+Build.MANUFACTURER+" "+Build.MODEL+"\n"+LocalAdbEvents.snapshot()+"\n=== ÚLTIMA FALHA JAVA ===\n"+DtomsApplication.lastCrash(this);
                    out.write(report.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                    message="Relatório ADB salvo.";
                }catch(Exception e){message="Falha ao salvar relatório ADB.";}
                final String value=message;
                runOnUiThread(()->{if(!isFinishing()&&!isDestroyed())status.setText(value);});
            });
            return;
        }
        if(request!=PICK_APK||result!=RESULT_OK||data==null||data.getData()==null||busy)return;
        busy=true;status.setText("Conferindo o APK...");
        io.execute(()->{
            File file=null;
            try {
                file=File.createTempFile("owner-apk-", ".apk",getCacheDir());
                MessageDigest sha=MessageDigest.getInstance("SHA-256");long total=0;
                try(InputStream in=getContentResolver().openInputStream(data.getData());OutputStream out=new FileOutputStream(file)){
                    if(in==null)throw new IOException("Arquivo inacessível.");
                    byte[] b=new byte[65536];int n;
                    while((n=in.read(b))!=-1){total+=n;if(total>LocalAdbSession.MAX_APK)throw new IOException("Limite de 1 GiB.");sha.update(b,0,n);out.write(b,0,n);}
                }
                PackageInfo info=getPackageManager().getPackageArchiveInfo(file.getAbsolutePath(),0);
                if(info==null||total<=0)throw new IOException("APK único inválido ou incompatível.");
                StringBuilder hash=new StringBuilder();for(byte b:sha.digest())hash.append(String.format(java.util.Locale.ROOT,"%02x",b&255));
                LocalAdbEvents.add(LocalAdbEvents.Event.APK_PREPARED);
                final File apk=file;
                String description=info.packageName+"\nVersão: "+info.versionName+"\nBytes: "+total+"\nSHA-256: "+hash+"\n\nUm APK pode conter código nocivo. O Android ainda pode recusar a instalação por assinatura, política ou compatibilidade. Esta ação pode atualizar um aplicativo existente. Confirme somente se você confia na origem.";
                runOnUiThread(()->{
                    busy=false;
                    if(isFinishing()||isDestroyed()){apk.delete();return;}
                    pending=apk;
                    AlertDialog dialog=new AlertDialog.Builder(this).setTitle("Autorizar instalação por ADB")
                        .setMessage(description).setNegativeButton("Cancelar",(d,w)->{LocalAdbEvents.add(LocalAdbEvents.Event.APK_CANCELLED);deletePending();})
                        .setPositiveButton("Instalar",(d,w)->{
                            pending=null;run(()->{try{return session.install(apk);}finally{apk.delete();}});
                        }).create();
                    dialog.setOnCancelListener(d->{LocalAdbEvents.add(LocalAdbEvents.Event.APK_CANCELLED);deletePending();});dialog.show();
                    status.setText("Confirme o APK selecionado.");
                });
            } catch(Exception e){LocalAdbEvents.add(LocalAdbEvents.Event.APK_PREPARATION_FAILED);if(file!=null)file.delete();String value=e.getMessage();runOnUiThread(()->{busy=false;if(!isFinishing()&&!isDestroyed())status.setText("APK não preparado: "+value);});}
        });
    }
    private void deletePending(){if(pending!=null){pending.delete();pending=null;}}
    @Override protected void onDestroy(){deletePending();io.shutdown();super.onDestroy();}
}
