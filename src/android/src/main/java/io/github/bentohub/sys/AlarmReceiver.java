package io.github.bentohub.sys;

import android.app.Notification;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;

import io.github.bentohub.R;
import io.github.bentohub.ui.MainActivity;
import io.github.bentohub.util.Compat;
import io.github.bentohub.util.Lang;

/** Okidanje budilnika (pali ekran i aplikaciju) i ponovno zakazivanje posle restarta uređaja. */
public class AlarmReceiver extends BroadcastReceiver {
    private static final int NOTICE_ID = 77;

    @Override
    public void onReceive(Context c, Intent i) {
        String a = i.getAction();
        Lang.apply(c); // notification text in the app language (the activity may not be running)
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
            Intent open = new Intent(c, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    .putExtra("alarm", true);
            // Android 10+ ne dozvoljava pokretanje aktivnosti iz pozadine (osim kad je aplikacija vidljiva):
            // obaveštenje sa full-screen intentom otvara ekran budilnika i tada.
            if (Build.VERSION.SDK_INT >= Compat.Q) postNotice(c, open);
            c.startActivity(open);
        }
        AlarmClock.schedule(c); // sledeće buđenje (i posle BOOT_COMPLETED)
    }

    private static void postNotice(Context c, Intent open) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;
        PendingIntent pi = PendingIntent.getActivity(c, 10, open, PendingIntent.FLAG_UPDATE_CURRENT);
        Notification n = new Notification.Builder(c)
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentTitle(c.getString(R.string.alarm))
                .setContentText(c.getString(R.string.app_name))
                .setPriority(Notification.PRIORITY_MAX)
                .setContentIntent(pi)
                .setFullScreenIntent(pi, true)
                .setAutoCancel(true)
                .build();
        try {
            nm.notify(NOTICE_ID, n);
        } catch (RuntimeException e) {
            Log.w("BentoHub", "budilnik obaveštenje: " + e);
        }
    }

    /** Ekran budilnika je prikazan: obaveštenje više nije potrebno. */
    public static void cancelNotice(Context c) {
        NotificationManager nm = (NotificationManager) c.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm != null) nm.cancel(NOTICE_ID);
    }
}
