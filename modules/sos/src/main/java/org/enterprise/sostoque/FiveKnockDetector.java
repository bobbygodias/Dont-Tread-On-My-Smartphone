package org.enterprise.sostoque;

/** Pure detector. Experimental thresholds, not a validated medical/emergency classifier.
 * Counts rising crossings after a quiet interval, never repeated high samples.
 * Window 0 permits deliberately slow sequences in training only.
 * Timestamps are monotonic sensor-event milliseconds, not callback arrival times.
 */
final class FiveKnockDetector {
    private final double threshold, release;
    private final long window, debounce;
    private long lastSample=-1, quietSince=-1, first=-1, last=-1;
    private int count;
    private boolean armed;
    FiveKnockDetector(double threshold,long debounce,long window) {
        if (!Double.isFinite(threshold)||threshold<=0||debounce<100||(window!=0&&(window<1000||window>10000)))
            throw new IllegalArgumentException("Invalid detector settings");
        this.threshold=threshold;release=threshold*0.45;this.debounce=debounce;this.window=window;
    }
    void reset() {lastSample=quietSince=first=last=-1;count=0;armed=false;}
    int progress(){return count;}
    int update(double magnitude,long time) {
        if(!Double.isFinite(magnitude)||magnitude<0||time<0){reset();return 0;}
        if(lastSample>=0&&(time<=lastSample||time-lastSample>500)){reset();}
        lastSample=time;
        if(window>0&&first>=0&&time-first>window){count=0;first=last=-1;}
        if(magnitude<=release){
            if(quietSince<0)quietSince=time;
            if(time-quietSince>=60)armed=true;
            return 0;
        }
        quietSince=-1;
        if(magnitude<threshold)return 0;
        boolean wasArmed=armed;
        armed=false;
        if(!wasArmed||(last>=0&&time-last<debounce))return 0;
        if(count==0)first=time;
        last=time;count++;
        int result=count;
        if(count==5){reset();}
        return result;
    }
}
