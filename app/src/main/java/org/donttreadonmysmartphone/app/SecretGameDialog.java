package org.donttreadonmysmartphone.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;
import java.util.Random;

// Original design and game concept by Bobby Dias. Android View adaptation.
final class SecretGameDialog {
    private static final int YELLOW=0xFFFFD21C, DARK=0xFF171717, CELL=0xFF303030, WHITE=0xFFF7F7F7;
    private final Activity activity;
    private final Handler handler=new Handler(Looper.getMainLooper());
    private AlertDialog dialog;
    private Toast hint;
    private int taps;
    private long lastTap;
    private SecretGame game;
    private final Button[] cells=new Button[9];
    private TextView score,status;
    SecretGameDialog(Activity activity){this.activity=activity;}
    private int dp(float value){return Math.round(value*activity.getResources().getDisplayMetrics().density);}
    void attach(View footer){
        footer.setClickable(true);footer.setFocusable(true);
        footer.setOnClickListener(v->{
            if(activity.isFinishing()||activity.isDestroyed()||dialog!=null)return;
            long now=SystemClock.elapsedRealtime();
            if(now-lastTap>2500)taps=0;
            lastTap=now;taps++;
            if(taps==10){taps=0;cancelHint();open();}
            else if(taps>=7){cancelHint();hint=Toast.makeText(activity,"Faltam "+(10-taps)+" toques…",Toast.LENGTH_SHORT);hint.show();}
        });
    }
    private void cancelHint(){if(hint!=null){hint.cancel();hint=null;}}
    void close(){handler.removeCallbacksAndMessages(null);cancelHint();if(dialog!=null)dialog.dismiss();dialog=null;}
    private GradientDrawable shape(int fill,int stroke){
        GradientDrawable d=new GradientDrawable();d.setColor(fill);d.setCornerRadius(dp(10));d.setStroke(dp(2),stroke);return d;
    }
    private TextView label(String value,int sp,int color){
        TextView t=new TextView(activity);t.setText(value);t.setTextColor(color);t.setTextSize(sp);t.setGravity(Gravity.CENTER);t.setPadding(dp(4),dp(5),dp(4),dp(5));return t;
    }
    private Button action(String title,Runnable task){
        Button b=new Button(activity);b.setText(title);b.setAllCaps(false);b.setTextColor(DARK);b.setTextSize(17);b.setMinHeight(dp(48));b.setBackground(shape(YELLOW,YELLOW));b.setOnClickListener(v->task.run());return b;
    }
    private void open(){
        game=new SecretGame(new Random());
        ScrollView scroll=new ScrollView(activity);scroll.setFillViewport(true);
        LinearLayout content=new LinearLayout(activity);content.setOrientation(LinearLayout.VERTICAL);content.setGravity(Gravity.CENTER_HORIZONTAL);content.setPadding(dp(12),dp(12),dp(12),dp(12));content.setBackgroundColor(DARK);scroll.addView(content);
        TextView title=label("Jogo da velha secreto",22,YELLOW);title.setTypeface(Typeface.DEFAULT_BOLD);content.addView(title);
        content.addView(label("Dificuldade média • Você: X",17,WHITE));
        score=label("",17,WHITE);content.addView(score);
        status=label("",18,YELLOW);status.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);content.addView(status);
        int width=activity.getResources().getConfiguration().screenWidthDp;
        int height=activity.getResources().getConfiguration().screenHeightDp;
        int cellSize=Math.max(48,Math.min(88,Math.min((width-96)/3,(height-210)/3)));
        for(int row=0;row<3;row++){
            LinearLayout line=new LinearLayout(activity);line.setGravity(Gravity.CENTER);content.addView(line);
            for(int col=0;col<3;col++){
                final int index=row*3+col;
                Button b=new Button(activity);b.setMinWidth(0);b.setMinimumWidth(0);b.setMinHeight(0);b.setMinimumHeight(0);b.setPadding(0,0,0,0);
                b.setTextSize(29);b.setTypeface(Typeface.DEFAULT_BOLD);b.setAllCaps(false);
                LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(dp(cellSize),dp(cellSize));lp.setMargins(dp(3),dp(3),dp(3),dp(3));line.addView(b,lp);cells[index]=b;
                b.setOnClickListener(v->{if(game.play(index,SecretGame.X)){render();if(!game.finished())handler.postDelayed(()->{if(dialog!=null&&game.robotMove()>=0)render();},450);}});
            }
        }
        Button reset=action("Jogar de novo",()->{handler.removeCallbacksAndMessages(null);game.reset();render();});
        LinearLayout.LayoutParams rp=new LinearLayout.LayoutParams(-1,-2);rp.topMargin=dp(12);content.addView(reset,rp);
        Button dismiss=action("Fechar",this::close);LinearLayout.LayoutParams cp=new LinearLayout.LayoutParams(-1,-2);cp.topMargin=dp(6);content.addView(dismiss,cp);
        dialog=new AlertDialog.Builder(activity).setView(scroll).create();
        dialog.setOnDismissListener(v->{handler.removeCallbacksAndMessages(null);dialog=null;});
        render();dialog.show();
    }
    private void render(){
        score.setText("Você: "+game.playerWins()+" | Robô: "+game.robotWins()+" | Empates: "+game.draws());
        int[] win=game.winning();
        for(int i=0;i<9;i++){
            char mark=game.at(i);boolean highlight=false;for(int index:win)if(index==i)highlight=true;
            Button b=cells[i];b.setText(mark==SecretGame.EMPTY?"":String.valueOf(mark));
            b.setTextColor(highlight?DARK:mark==SecretGame.X?YELLOW:WHITE);
            b.setBackground(shape(highlight?YELLOW:CELL,YELLOW));
            b.setEnabled(!game.finished()&&game.turn()==SecretGame.X&&mark==SecretGame.EMPTY);
            b.setContentDescription("Linha "+(i/3+1)+", coluna "+(i%3+1)+": "+(mark==SecretGame.EMPTY?"vazia":String.valueOf(mark)));
        }
        status.setText(game.winner()==SecretGame.X?"Você venceu!":game.winner()==SecretGame.O?"O robô venceu. Tente novamente!":game.full()?"Deu velha! Empate.":game.turn()==SecretGame.X?"Sua vez!":"Robô pensando…");
    }
}
