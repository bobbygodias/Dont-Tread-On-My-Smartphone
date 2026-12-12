package org.enterprise.sostoque;
import android.content.Context;
import android.media.AudioManager;
import android.os.Vibrator;
import android.provider.Settings;
/** Reports only observable settings; never claims all global vibration is disabled. */
final class KnockVibrationCheck {
    static boolean hasMotor(Context c){
        Vibrator v=(Vibrator)c.getSystemService(Context.VIBRATOR_SERVICE);
        return v!=null&&v.hasVibrator();
    }
    static boolean knownEnabled(Context c){
        if(!hasMotor(c))return false;
        AudioManager a=(AudioManager)c.getSystemService(Context.AUDIO_SERVICE);
        return (a!=null&&a.getRingerMode()==AudioManager.RINGER_MODE_VIBRATE)
            ||Settings.System.getInt(c.getContentResolver(),Settings.System.HAPTIC_FEEDBACK_ENABLED,-1)==1;
    }
}
