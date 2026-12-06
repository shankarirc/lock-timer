package com.shanks.locktimer;

import android.app.AlarmManager;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;

/** Saves the end time and schedules / cancels the alarms. */
final class TimerStore {
    static final String ACTION_WARN = "com.shanks.locktimer.WARN";
    static final String ACTION_LOCK = "com.shanks.locktimer.LOCK";
    static final long WARN_BEFORE_MS = 60_000L;

    private static final String PREFS = "timer";
    private static final String KEY_END = "end";

    private TimerStore() {}

    static long getEnd(Context ctx) {
        return prefs(ctx).getLong(KEY_END, 0L);
    }

    static void schedule(Context ctx, long endMs) {
        prefs(ctx).edit().putLong(KEY_END, endMs).apply();
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        setAlarm(am, endMs, pending(ctx, ACTION_LOCK, 1));
        long warnAt = endMs - WARN_BEFORE_MS;
        if (warnAt > System.currentTimeMillis()) {
            setAlarm(am, warnAt, pending(ctx, ACTION_WARN, 2));
        }
    }

    static void cancel(Context ctx) {
        AlarmManager am = ctx.getSystemService(AlarmManager.class);
        am.cancel(pending(ctx, ACTION_LOCK, 1));
        am.cancel(pending(ctx, ACTION_WARN, 2));
        clear(ctx);
        ctx.getSystemService(NotificationManager.class).cancel(LockReceiver.NOTIF_ID);
    }

    static void clear(Context ctx) {
        prefs(ctx).edit().remove(KEY_END).apply();
    }

    private static void setAlarm(AlarmManager am, long at, PendingIntent pi) {
        if (am.canScheduleExactAlarms()) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        } else {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pi);
        }
    }

    private static PendingIntent pending(Context ctx, String action, int code) {
        Intent i = new Intent(ctx, LockReceiver.class).setAction(action);
        return PendingIntent.getBroadcast(ctx, code, i,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);
    }

    private static SharedPreferences prefs(Context ctx) {
        return ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
