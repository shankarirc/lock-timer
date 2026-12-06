package com.shanks.locktimer;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.admin.DevicePolicyManager;
import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;

/** Shows the 1-minute warning, then locks the phone when time is up. */
public class LockReceiver extends BroadcastReceiver {
    static final int NOTIF_ID = 1;
    private static final String CHANNEL = "warn";

    @Override
    public void onReceive(Context ctx, Intent intent) {
        String action = intent.getAction();
        NotificationManager nm = ctx.getSystemService(NotificationManager.class);

        if (TimerStore.ACTION_WARN.equals(action)) {
            if (!nm.areNotificationsEnabled()) return;
            nm.createNotificationChannel(new NotificationChannel(
                    CHANNEL, "1-minute warning", NotificationManager.IMPORTANCE_HIGH));
            Notification n = new Notification.Builder(ctx, CHANNEL)
                    .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                    .setContentTitle("1 minute left")
                    .setContentText("Phone time is almost over.")
                    .setAutoCancel(true)
                    .build();
            nm.notify(NOTIF_ID, n);

        } else if (TimerStore.ACTION_LOCK.equals(action)) {
            TimerStore.clear(ctx);
            nm.cancel(NOTIF_ID);
            DevicePolicyManager dpm = ctx.getSystemService(DevicePolicyManager.class);
            ComponentName admin = new ComponentName(ctx, AdminReceiver.class);
            if (dpm.isAdminActive(admin)) {
                dpm.lockNow();
            }
        }
    }
}
