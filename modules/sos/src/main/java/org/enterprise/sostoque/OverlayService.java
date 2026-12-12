package org.enterprise.sostoque;

import android.Manifest;
import android.app.KeyguardManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.PixelFormat;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;

public final class OverlayService extends Service implements SensorEventListener {
    static final String OFF="off", TRAIN="train", ARMED="armed", TOUCH="touch", KNOCK_TRAIN="knock_train", KNOCK_PROBE="knock_probe";
    static OverlayService instance;
    private String mode=OFF;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private final ProximitySequence gesture=new ProximitySequence();
    private SensorManager sensors;
    private Sensor proximity;
    private FiveKnockDetector knocks;
    private MotionMagnitude motion;
    private long lastMotionAt, lockedSince;
    private int knockProgress;
    private boolean motionLocked;
    static final KnockTestTicket knockTicket=new KnockTestTicket();
    private String knockId;
    private boolean knockTraining,knockHandoff;
    private long knockSamples,knockRejected,knockEvents,knockOn,knockDarkUnlocked,knockDarkLocked,knockGate;
    private long stateOnTicks,stateDarkUnlockedTicks,stateDarkLockedTicks;
    private boolean screenOnProbe;
    private String activityPermissionAtStart="não avaliada";
    private String activityPermissionState(){if(Build.VERSION.SDK_INT<29)return "não aplicável (API anterior a 29)";return checkSelfPermission(Manifest.permission.ACTIVITY_RECOGNITION)==PackageManager.PERMISSION_GRANTED?"autorizada":"não autorizada";}
    private int knockPeaks,knockThreshold;
    private long aboveThreshold;
    private double maximumMagnitude;
    private long diagnosticStart;
    static boolean motionTrainingActive(){return instance!=null&&instance.knockTraining;}
    static String liveMotionStatus(){
        OverlayService i=instance;
        if(i==null||!i.knockTraining)return "";
        return "\nEventos recebidos: "+i.knockEvents+" | Picos aceitos: "+i.knockPeaks+" | Sequência: "+i.knockProgress+"/5";
    }
    static void snapshotMotionForExport(){if(motionTrainingActive())instance.saveKnockSnapshot();}
    private String knockSensorType="indisponível";
    static boolean motionMode(String value){return KNOCK_TRAIN.equals(value)||KNOCK_PROBE.equals(value);}
    static int knockProgress() { return instance==null?0:instance.knockProgress; }
    private PowerManager power;
    private PowerManager.WakeLock cpu;
    private KeyguardManager keyguard;
    private WindowManager windows;
    private Button floating;
    private TapPad pad;
    private long lastTrigger,started;
    private int previousCount;
    private boolean registered;
    private Boolean previousCovered;
    private boolean eligibleBefore;
    static String mode() { return instance==null?OFF:instance.mode; }
    static boolean running() { return instance!=null && !OFF.equals(instance.mode); }
    static Sensor sensor(Context c) {
        SensorManager sm=(SensorManager)c.getSystemService(SENSOR_SERVICE);
        if(sm==null)return null;
        Sensor s=sm.getDefaultSensor(Sensor.TYPE_PROXIMITY,true);
        return s==null?sm.getDefaultSensor(Sensor.TYPE_PROXIMITY):s;
    }
    static java.util.List<Sensor> motionCandidates(Context c) {
        SensorManager sm=(SensorManager)c.getSystemService(SENSOR_SERVICE);
        java.util.List<Sensor> result=new java.util.ArrayList<>();
        if(sm==null)return result;
        // Prefer wake-up sensors across both types before using a CPU wake lock.
        for(boolean wake:new boolean[]{true,false}){
            for(int type:new int[]{Sensor.TYPE_LINEAR_ACCELERATION,Sensor.TYPE_ACCELEROMETER}){
                Sensor candidate=wake?sm.getDefaultSensor(type,true):sm.getDefaultSensor(type);
                if(candidate!=null&&!result.contains(candidate))result.add(candidate);
            }
        }
        return result;
    }
    static Sensor motionSensor(Context c) {
        java.util.List<Sensor> candidates=motionCandidates(c);
        return candidates.isEmpty()?null:candidates.get(0);
    }
    private static boolean trainingMode(String mode){return TRAIN.equals(mode)||motionMode(mode);}
    static boolean batteryReady(Context c) {
        PowerManager p=(PowerManager)c.getSystemService(POWER_SERVICE);
        return p!=null && p.isIgnoringBatteryOptimizations(c.getPackageName());
    }
    static void start(Context c,String mode) { c.startForegroundService(new Intent(c,OverlayService.class).putExtra("mode",mode)); }
    static void refreshVisibility() {
        if(instance!=null && instance.floating!=null) {
            boolean show=SosApp.visibleActivities==0 && !trainingMode(instance.mode);
            instance.floating.setVisibility(show?View.VISIBLE:View.GONE);
            if(!show && instance.pad!=null)instance.pad.reset();
        }
    }
    @Override public void onCreate() {
        super.onCreate();instance=this;
        power=(PowerManager)getSystemService(POWER_SERVICE);
        keyguard=(KeyguardManager)getSystemService(KEYGUARD_SERVICE);
        sensors=(SensorManager)getSystemService(SENSOR_SERVICE);
        windows=(WindowManager)getSystemService(WINDOW_SERVICE);
        NotificationManager n=(NotificationManager)getSystemService(NOTIFICATION_SERVICE);
        NotificationChannel ch=new NotificationChannel("sos_active","SOS em funcionamento",NotificationManager.IMPORTANCE_LOW);
        ch.setDescription("Mostra quando o gesto de ajuda está ativo e permite desativar."); n.createNotificationChannel(ch);
    }
    @Override public int onStartCommand(Intent intent,int flags,int startId) {
        if(intent!=null && "stop".equals(intent.getAction())) { finishKnock("Treino cancelado."); knockTicket.cancel(); Prefs.get(this).edit().putString("service_mode",OFF).apply();stopSelf();return START_NOT_STICKY; }
        String requested=intent==null?Prefs.get(this).getString("service_mode",OFF):intent.getStringExtra("mode");
        if(!ARMED.equals(requested)&&!TRAIN.equals(requested)&&!TOUCH.equals(requested)&&!motionMode(requested))requested=OFF;
        finishKnock("Treino anterior interrompido.");
        knockTicket.cancel();
        mode=requested;screenOnProbe=KNOCK_PROBE.equals(mode);
        // Foreground immediately; prerequisites are checked again before registering anything.
        startForeground(1701,notification());
        releaseSensors();removeFloating();
        if(OFF.equals(mode) || (!screenOnProbe&&!Settings.canDrawOverlays(this)))return fail("Permissão para aparecer sobre outros apps ausente.");
        if(!trainingMode(mode) && (!Prefs.valid(this) || checkSelfPermission(Manifest.permission.CALL_PHONE)!=PackageManager.PERMISSION_GRANTED))
            return fail("Contato ou permissão de chamadas ausente.");
        if(ARMED.equals(mode) && (!Prefs.get(this).getBoolean("screen_off_verified",false) || !batteryReady(this)))
            return fail("Faça o teste com tela apagada e libere a bateria antes de ativar.");
        if(motionMode(mode)){
            if(KnockVibrationCheck.knownEnabled(this))return fail("Desative o modo vibratório e o retorno tátil antes do teste.");
            if(KnockVibrationCheck.hasMotor(this)&&!Prefs.get(this).getBoolean("knock_vibration_confirmed",false))
                return fail("Confirme a desativação manual da vibração.");
            activityPermissionAtStart=activityPermissionState();
            knockTraining=true;knockHandoff=false;knockSamples=knockRejected=knockEvents=knockOn=knockDarkUnlocked=knockDarkLocked=knockGate=0;stateOnTicks=stateDarkUnlockedTicks=stateDarkLockedTicks=0;knockPeaks=0;knockSensorType="indisponível";
            diagnosticStart=SystemClock.elapsedRealtime();maximumMagnitude=0;aboveThreshold=0;knockThreshold=Prefs.get(this).getInt("knock_threshold",14);
            if(knockThreshold!=10&&knockThreshold!=14&&knockThreshold!=18)knockThreshold=14;
            knockId=java.util.UUID.randomUUID().toString();
            knockTicket.begin(knockId);
            Prefs.get(this).edit().putBoolean("knock_screen_off_verified",false).putString("knock_result","Aguardando cinco batidas. Se o processo for encerrado, o teste não foi concluído.").remove("knock_diag").apply();
            if(!screenOnProbe&&!batteryReady(this))return fail("Libere o funcionamento sem otimização de bateria.");
            java.util.List<Sensor> candidates=motionCandidates(this);
            if(candidates.isEmpty())return fail("Nenhum sensor de movimento disponibilizado pelo Android.");
            if(Prefs.get(this).getBoolean("knock_raw_preferred",false))candidates.sort((a,b)->Boolean.compare(b.getType()==Sensor.TYPE_ACCELEROMETER,a.getType()==Sensor.TYPE_ACCELEROMETER));
            for(Sensor candidate:candidates){
                try{
                    if(sensors.registerListener(this,candidate,SensorManager.SENSOR_DELAY_GAME,0,handler)){
                        proximity=candidate;registered=true;break;
                    }
                }catch(RuntimeException ignored){}
            }
            if(!registered)return fail("O Android recusou iniciar os sensores de movimento.");
            knockSensorType=(proximity.getType()==Sensor.TYPE_LINEAR_ACCELERATION?"aceleração linear":"acelerômetro")+
                (proximity.isWakeUpSensor()?" / wake-up":" / wake lock");
            if(!proximity.isWakeUpSensor()){
                cpu=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"sostoque:knock-training");
                cpu.setReferenceCounted(false);cpu.acquire(screenOnProbe?35000L:185000L);
            }
            knocks=new FiveKnockDetector(knockThreshold,140,0);
            motion=new MotionMagnitude(proximity.getType()==Sensor.TYPE_LINEAR_ACCELERATION);
            started=SystemClock.elapsedRealtime();lastMotionAt=started;lockedSince=0;motionLocked=false;knockProgress=0;
            saveKnockSnapshot();
            handler.postDelayed(motionWatchdog,1000);
        } else if(!TOUCH.equals(mode)) {
            proximity=sensor(this);
            if(proximity==null)return fail("Sensor de aproximação não encontrado.");
            if(!batteryReady(this))return fail("Libere o funcionamento sem otimização de bateria.");
            if(!proximity.isWakeUpSensor()) {
                cpu=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"sostoque:proximity");cpu.setReferenceCounted(false);cpu.acquire();
            }
            registered=sensors.registerListener(this,proximity,SensorManager.SENSOR_DELAY_NORMAL,0,handler);
            if(!registered)return fail("O Android não permitiu iniciar o sensor.");
            started=SystemClock.elapsedRealtime();gesture.reset();previousCount=0;
        }
        if(!trainingMode(mode)) {
            try { addFloating(); } catch(RuntimeException e) { return fail("Não foi possível mostrar o botão SOS."); }
        }
        Prefs.get(this).edit().putString("service_mode",trainingMode(mode)?OFF:mode).remove("service_error").apply();
        if(trainingMode(mode))handler.postDelayed(()->{
            if(trainingMode(mode)) { String reason=screenOnProbe?"Diagnóstico de movimento de 30 segundos encerrado.":"Treino de 3 minutos encerrado sem confirmação.";finishKnock(reason); Prefs.get(this).edit().putString("service_error",reason).apply();stopSelf(); }
        },screenOnProbe?30000L:180000L);
        return trainingMode(mode)?START_NOT_STICKY:START_STICKY;
    }
    private int fail(String message) {
        finishKnock(message);knockTicket.cancel();
        Prefs.get(this).edit().putString("service_error",message).putString("service_mode",OFF).apply();
        mode=OFF;stopSelf();return START_NOT_STICKY;
    }
    private Notification notification() {
        Intent main=new Intent(this,MainActivity.class);
        PendingIntent open=PendingIntent.getActivity(this,0,main,PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        PendingIntent stop=PendingIntent.getService(this,1,new Intent(this,OverlayService.class).setAction("stop"),PendingIntent.FLAG_UPDATE_CURRENT|PendingIntent.FLAG_IMMUTABLE);
        String text=KNOCK_PROBE.equals(mode)?"DIAGNÓSTICO de movimento: mantenha a tela acesa. Nenhuma ligação.":KNOCK_TRAIN.equals(mode)?"TESTE de cinco batidas: bloqueie a tela. Nenhuma ligação.":TRAIN.equals(mode)?"TESTE sem ligação. Apague a tela e faça os cinco gestos.":ARMED.equals(mode)?"Sensor ativo: cubra e descubra o topo cinco vezes.":"Botão SOS ativo com a tela acesa.";
        return new Notification.Builder(this,"sos_active").setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(trainingMode(mode)?"SOS: teste sem ligação":"SOS Toque ativo")
            .setContentText(text).setStyle(new Notification.BigTextStyle().bigText(text)).setOngoing(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC).setContentIntent(open)
            .addAction(new Notification.Action.Builder(null,"Desativar",stop).build()).build();
    }
    private void addFloating() {
        floating=new Button(this);floating.setAllCaps(false);floating.setTextSize(23);floating.setTextColor(android.graphics.Color.WHITE);
        floating.setPadding(Ui.dp(this,5),0,Ui.dp(this,5),0);floating.setBackground(Ui.shape(Ui.RED,22,this));
        WindowManager.LayoutParams p=new WindowManager.LayoutParams(Ui.dp(this,112),Ui.dp(this,120),WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE|WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,PixelFormat.TRANSLUCENT);
        p.gravity=(Prefs.get(this).getBoolean("left",false)?Gravity.LEFT:Gravity.RIGHT)|Gravity.CENTER_VERTICAL;p.x=Ui.dp(this,8);
        pad=new TapPad(floating,Prefs.taps(this),false,true,()->{
            try { TriggerActivity.open(this,Prefs.primary(this),false,false); }
            catch(RuntimeException e) { Prefs.get(this).edit().putString("service_error","O Android impediu abrir a chamada. Abra o SOS.").apply(); }
            pad.reset();
        });
        windows.addView(floating,p);refreshVisibility();
    }
    @Override public void onSensorChanged(SensorEvent e) {
        if(!registered)return;
        if(motionMode(mode)){onMotion(e);return;}
        if(!(TRAIN.equals(mode)||ARMED.equals(mode)))return;
        long now=SystemClock.elapsedRealtime();
        boolean dark=!power.isInteractive();
        // Qualification is specifically for screen OFF AND locked, not just an open activity.
        boolean locked=keyguard!=null && keyguard.isKeyguardLocked();
        boolean covered=e.values[0]<Math.min(proximity.getMaximumRange(),5f);
        Boolean oldCovered=previousCovered;previousCovered=covered;
        if(!dark || !locked || now-started<1500 || (lastTrigger>0 && now-lastTrigger<30000) || TriggerActivity.active || now-e.timestamp/1000000L>1500) {
            gesture.reset();previousCount=0;eligibleBefore=false;return;
        }
        // On-change sensors do not emit a fresh FAR event just because the screen went off.
        // Use the last observed FAR state so the user's first complete cover counts.
        if(!eligibleBefore && Boolean.FALSE.equals(oldCovered))gesture.update(false,e.timestamp/1000000L-1);
        eligibleBefore=true;
        int count=gesture.update(covered,e.timestamp/1000000L);
        if(count>previousCount)Ui.vibrate(this,45);
        previousCount=count;
        if(count<5)return;
        gesture.reset();previousCount=0;lastTrigger=now;Ui.vibrate(this,250);
        boolean training=TRAIN.equals(mode);
        try {
            // A temporary CPU lock protects the handoff from a wake-up sensor to the activity.
            PowerManager.WakeLock handoff=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"sostoque:handoff");handoff.acquire(12000);
            TriggerActivity.open(this,Prefs.primary(this),training,training);
        } catch(RuntimeException ex) {
            Prefs.get(this).edit().putString("service_error","Sensor detectado, mas o Android impediu abrir o aviso. Ainda não está validado.").apply();
        }
        if(training)stopSelf();
    }
    private final Runnable motionWatchdog=new Runnable(){public void run(){
        if(!motionMode(mode)||!knockTraining)return;
        if(KnockVibrationCheck.knownEnabled(OverlayService.this)){knockTicket.cancel();fail("Vibração conhecida reativada; teste interrompido.");return;}
        long now=SystemClock.elapsedRealtime();
        boolean interactive=power.isInteractive();
        boolean locked=!interactive&&keyguard!=null&&keyguard.isKeyguardLocked();
        if(interactive)stateOnTicks++;else if(locked)stateDarkLockedTicks++;else stateDarkUnlockedTicks++;
        if(locked&&!screenOnProbe){
            if(lockedSince==0)lockedSince=now;
            if(now-lockedSince>8000&&now-lastMotionAt>8000){
                fail("O sensor de movimento deixou de entregar eventos com a tela apagada. Teste não aprovado.");
                return;
            }
        }else lockedSince=0;
        if(now-diagnosticStart>=(screenOnProbe?30000L:180000L)){
            String reason=screenOnProbe?"Diagnóstico de movimento de 30 segundos encerrado.":"Treino de 3 minutos encerrado sem confirmação.";
            finishKnock(reason);stopSelf();return;
        }
        saveKnockSnapshot();
        handler.postDelayed(this,1000);
    }};
    private void onMotion(SensorEvent e){
        if(e.sensor!=proximity||knocks==null||motion==null||knockHandoff)return;
        knockEvents++;
        boolean interactive=power.isInteractive();
        boolean keyguardLocked=keyguard!=null&&keyguard.isKeyguardLocked();
        if(interactive)knockOn++;else if(keyguardLocked)knockDarkLocked++;else knockDarkUnlocked++;
        if(e.values.length<3){knockRejected++;knocks.reset();motion.reset();knockProgress=0;return;}
        long now=SystemClock.elapsedRealtime(), time=e.timestamp/1000000L;
        if(time>now+100||now-time>500){knockRejected++;knocks.reset();motion.reset();knockProgress=0;return;}
        lastMotionAt=now;
        boolean eligible=screenOnProbe?interactive:!interactive&&keyguardLocked;
        if(!eligible||now-started<1500||TriggerActivity.active){
            knockGate++;
            motionLocked=false;knocks.reset();motion.reset();knockProgress=0;return;
        }
        if(!motionLocked){motionLocked=true;knocks.reset();motion.reset();}
        double magnitude=motion.sample(e.values[0],e.values[1],e.values[2],time);
        knockSamples++;
        if(!Double.isFinite(magnitude))knockRejected++;
        else {maximumMagnitude=Math.max(maximumMagnitude,magnitude);if(magnitude>=knockThreshold)aboveThreshold++;}
        int count=knocks.update(magnitude,time);
        knockProgress=knocks.progress();
        if(count==0)return;
        knockPeaks++;
        knockProgress=count;
        // No vibration during the sequence: the motor can cause a false impact.
        if(count!=5)return;
        if(screenOnProbe){finishKnock("Cinco impactos reconhecidos com tela acesa. Não qualifica tela bloqueada.");stopSelf();return;}
        try{
            PowerManager.WakeLock handoff=power.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK,"sostoque:knock-handoff");
            handoff.acquire(12000L);
            if(!knockTicket.detect(knockId,now))throw new IllegalStateException("Invalid test ticket");
            knockHandoff=true;
            finishKnock("Cinco batidas detectadas; abertura do aviso ainda não confirmada.");
            TriggerActivity.openKnockTest(this,knockId);
        }catch(RuntimeException ex){
            knockTicket.cancel();
            Prefs.get(this).edit().putString("knock_result","Cinco batidas detectadas; Android não abriu a tela de teste.").putString("service_error","Cinco batidas detectadas; Android não abriu a tela de teste.").apply();
        }
        stopSelf();
    }
    private void saveKnockSnapshot(){
        if(!knockTraining)return;
        Prefs.get(this).edit().putString("knock_diag",knockDiagnostic(false)).apply();
    }
    private String knockDiagnostic(boolean terminal){
        return "Estado do relatório: "+(terminal?"final do serviço (não comprova validação)":"parcial — última amostra de diagnóstico; não comprova conclusão")+
            "\nDuração observada (ms): "+Math.max(0,SystemClock.elapsedRealtime()-diagnosticStart)+
            "\nLimiar (m/s²): "+knockThreshold+"\nMagnitude máxima elegível (m/s²): "+String.format(java.util.Locale.ROOT,"%.2f",maximumMagnitude)+
            "\nAmostras no limiar ou acima: "+aboveThreshold+"\nSequência atual: "+knockProgress+"/5\n"+"Atividade física no início: "+activityPermissionAtStart+"\nAtividade física no fim: "+activityPermissionState()+"\nModo: "+(screenOnProbe?"diagnóstico tela acesa":"treino tela apagada e bloqueada")+"\nSensor: "+knockSensorType+
            "\nEventos recebidos: "+knockEvents+"\nEventos com tela interativa: "+knockOn+"\nEventos com tela apagada sem bloqueio: "+knockDarkUnlocked+"\nEventos com tela apagada e bloqueada: "+knockDarkLocked+
            "\nObservações do estado (intervalo ~1s) interativa/apagada sem bloqueio/apagada bloqueada: "+stateOnTicks+"/"+stateDarkUnlockedTicks+"/"+stateDarkLockedTicks+
            "\nEventos fora das condições de treino: "+knockGate+"\nAmostras elegíveis: "+knockSamples+
            "\nAmostras rejeitadas/indisponíveis: "+knockRejected+"\nPicos aceitos: "+knockPeaks+"\nChamadas: nenhuma";
    }
    private void finishKnock(String result){
        if(!knockTraining)return;
        String diagnostic=knockDiagnostic(true);
        knockTraining=false;
        Prefs.get(this).edit().putString("knock_result",result).putString("knock_diag",diagnostic).apply();
        if(!knockHandoff)knockTicket.cancel();
    }
    @Override public void onAccuracyChanged(Sensor s,int accuracy) {}
    private void releaseSensors() {
        handler.removeCallbacksAndMessages(null);
        if(sensors!=null)sensors.unregisterListener(this);registered=false;gesture.reset();previousCovered=null;eligibleBefore=false;
        knocks=null;motion=null;motionLocked=false;knockProgress=0;lockedSince=0;
        if(cpu!=null && cpu.isHeld())cpu.release();cpu=null;
    }
    private void removeFloating() {
        if(pad!=null)pad.close();pad=null;
        if(floating!=null){try{windows.removeView(floating);}catch(RuntimeException ignored){}floating=null;}
    }
    @Override public void onDestroy() { finishKnock("Treino interrompido sem confirmação."); releaseSensors();removeFloating();mode=OFF;if(instance==this)instance=null;stopForeground(STOP_FOREGROUND_REMOVE);super.onDestroy(); }
    @Override public IBinder onBind(Intent i) { return null; }
}
