package io.github.bentohub.sys;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.PowerManager;
import android.util.Log;

import io.github.bentohub.ui.MainActivity;

/** Okidanje budilnika (pali ekran i aplikaciju) i ponovno zakazivanje posle restarta tableta. */
public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        if (AlarmClock.ACTION.equals(a)) {
            PowerManager pm = (PowerManager) c.getSystemService(Context.POWER_SERVICE);
            if (pm != null) {
                // Kratko budi CPU i ekran dok se aktivnost ne pokrene (aktivnost dalje drži ekran sama).
                @SuppressWarnings("deprecation")
                PowerManager.WakeLock wl = pm.newWakeLock(PowerManager.FULL_WAKE_LOCK
                        | PowerManager.ACQUIRE_CAUSES_WAKEUP, "bento:alarm");
                wl.acquire(10000);
            }
            Log.i("BentoHub", "budilnik: buđenje");
            c.startActivity(new Intent(c, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("alarm", true));
        }
        AlarmClock.schedule(c); // sledeće buđenje (i posle BOOT_COMPLETED)
    }
}
