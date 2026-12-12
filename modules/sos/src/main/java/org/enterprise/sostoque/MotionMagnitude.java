package org.enterprise.sostoque;

/** First-order low-pass gravity estimate for raw accelerometer fallback.
 * Initial sample and large timing gaps reset the filter, not a knock.
 */
final class MotionMagnitude {
    private final boolean linear;
    private long last=-1;
    private double gx,gy,gz;
    MotionMagnitude(boolean linear){this.linear=linear;}
    void reset(){last=-1;}
    double sample(double x,double y,double z,long time){
        if(!Double.isFinite(x)||!Double.isFinite(y)||!Double.isFinite(z)||time<0){reset();return Double.NaN;}
        if(linear)return Math.sqrt(x*x+y*y+z*z);
        if(last<0||time<=last||time-last>500){last=time;gx=x;gy=y;gz=z;return Double.NaN;}
        double dt=(time-last)/1000.0;last=time;
        double alpha=0.4/(0.4+dt);
        gx=alpha*gx+(1-alpha)*x;gy=alpha*gy+(1-alpha)*y;gz=alpha*gz+(1-alpha)*z;
        x-=gx;y-=gy;z-=gz;
        return Math.sqrt(x*x+y*y+z*z);
    }
}
