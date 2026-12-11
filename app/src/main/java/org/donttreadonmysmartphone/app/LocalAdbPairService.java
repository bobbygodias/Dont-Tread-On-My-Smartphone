package org.donttreadonmysmartphone.app;

import android.app.*;
import android.content.*;
import android.os.*;
import java.util.UUID;
import java.util.concurrent.*;

/** One-use pairing notification; only a local system port and a six-digit code are accepted. */
public final class LocalAdbPairService extends Service {
    private static final String CHANNEL="dtoms_local_pair", INPUT="pair_reply", TOKEN="pair_token";
    private static final int ID=1703;
    private static String token;
    private static long expiry;
    private final ExecutorService io=Executors.newSingleThreadExecutor();
    private static NotificationManager notifications(Context c){return c.getSystemService(NotificationManager.class);}
    private static Notification.Builder builder(Context c){
        NotificationManager nm=notifications(c);
        nm.createNotificationChannel(new NotificationChannel(CHANNEL,"Pareamento ADB local",NotificationManager.IMPORTANCE_DEFAULT));
        Intent open=new Intent(c,LocalAdbActivity.class);
        return new Notification.Builder(c,CHANNEL).setSmallIcon(android.R.drawable.stat_sys_data_bluetooth)
            .setContentTitle("Don't Tread — ADB local").setVisibility(Notification.VISIBILITY_PRIVATE)
            .setContentIntent(PendingIntent.getActivity(c,1703,open,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE));
    }
    static synchronized void prepare(Context c){
        token=UUID.randomUUID().toString();
        expiry=SystemClock.elapsedRealtime()+300000L;
        Intent reply=new Intent(c,LocalAdbPairService.class).setAction("org.donttreadonmysmartphone.PAIR_ONCE").putExtra(TOKEN,token);
        int flags=PendingIntent.FLAG_ONE_SHOT|PendingIntent.FLAG_UPDATE_CURRENT;
        if(Build.VERSION.SDK_INT>=31)flags|=PendingIntent.FLAG_MUTABLE;
        PendingIntent pending=PendingIntent.getForegroundService(c,1704,reply,flags);
        RemoteInput input=new RemoteInput.Builder(INPUT).setLabel("Porta e código (separados por espaço)").build();
        Notification.Action action=new Notification.Action.Builder(null,"Parear",pending).addRemoteInput(input).build();
        notifications(c).notify(ID,builder(c).setContentText("Abra o pareamento na Depuração sem fio e responda aqui. Expira em cinco minutos.")
            .setStyle(new Notification.BigTextStyle().bigText("Abra o pareamento na Depuração sem fio e responda com a porta de pareamento e os seis dígitos separados por espaço."))
            .setTimeoutAfter(300000L).addAction(action).setAutoCancel(false).build());
    }
    private static synchronized boolean consume(Intent intent){
        if(intent==null||token==null||SystemClock.elapsedRealtime()>expiry||!token.equals(intent.getStringExtra(TOKEN)))return false;
        token=null;expiry=0;return true;
    }
    @Override public int onStartCommand(Intent intent,int flags,int id){
        startForeground(ID,builder(this).setOngoing(true).setContentText("Conferindo autorização de pareamento local.").build());
        if(!consume(intent)||Build.VERSION.SDK_INT<30){LocalAdbEvents.add(LocalAdbEvents.Event.PAIR_REQUEST_INVALID);finishPair("Pareamento expirado ou indisponível.");return START_NOT_STICKY;}
        Bundle results=RemoteInput.getResultsFromIntent(intent);
        CharSequence input=results==null?null:results.getCharSequence(INPUT);
        String[] fields=input==null?new String[0]:input.toString().trim().split("\\s+");
        if(fields.length!=2||!fields[0].matches("[0-9]{1,5}")||!fields[1].matches("[0-9]{6}")){
            LocalAdbEvents.add(LocalAdbEvents.Event.PAIR_REQUEST_INVALID);
            finishPair("Formato inválido. Prepare outra notificação.");return START_NOT_STICKY;
        }
        final int port=Integer.parseInt(fields[0]); final String code=fields[1];
        io.execute(()->{
            try{LocalAdbSession.get(this).pair(port,code);finishPair("Pareamento concluído. Abra o motor ADB e conecte à porta principal.");}
            catch(Exception e){finishPair("Pareamento não confirmado. Confira a porta e prepare nova notificação.");}
        });
        return START_NOT_STICKY;
    }
    private void finishPair(String message){
        stopForeground(STOP_FOREGROUND_REMOVE);
        notifications(this).notify(ID,builder(this).setContentText(message).setStyle(new Notification.BigTextStyle().bigText(message)).setAutoCancel(true).build());
        stopSelf();
    }
    @Override public IBinder onBind(Intent i){return null;}
    @Override public void onDestroy(){io.shutdown();super.onDestroy();}
}
