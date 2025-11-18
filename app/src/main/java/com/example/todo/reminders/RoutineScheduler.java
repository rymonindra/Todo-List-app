package com.example.todo.reminders;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.example.todo.models.Routine;

import java.util.Calendar;

public class RoutineScheduler {
    public static void schedule(Context ctx, Routine r) {
        if (r == null || !r.remind) return;
        long when = nextOccurrenceMillis(r.daysMask, r.timeMinutes);
        if (when <= System.currentTimeMillis()) when += 60_000;
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(ctx, r, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, when, pi);
        } catch (Throwable t) { am.set(AlarmManager.RTC_WAKEUP, when, pi); }
    }

    public static void cancel(Context ctx, Routine r) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(ctx, r, PendingIntent.FLAG_NO_CREATE);
        if (pi != null) am.cancel(pi);
    }

    private static PendingIntent pending(Context ctx, Routine r, int flags) {
        Intent i = new Intent(ctx, RoutineReceiver.class);
        i.putExtra("id", r.id);
        i.putExtra("title", r.title);
        i.putExtra("daysMask", r.daysMask);
        i.putExtra("timeMinutes", r.timeMinutes);
        int req = (r.id != null ? (r.id.hashCode() & 0x7fffffff) : (int) System.currentTimeMillis());
        return PendingIntent.getBroadcast(ctx, req, i, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    public static long nextOccurrenceMillis(int daysMask, int timeMinutes) {
        long now = System.currentTimeMillis();
        Calendar c = Calendar.getInstance();
        for (int i = 0; i < 8; i++) {
            int dow = c.get(Calendar.DAY_OF_WEEK);
            if (runsOn(daysMask, dow)) {
                Calendar t = (Calendar) c.clone();
                t.set(Calendar.HOUR_OF_DAY, timeMinutes / 60);
                t.set(Calendar.MINUTE, timeMinutes % 60);
                t.set(Calendar.SECOND, 0); t.set(Calendar.MILLISECOND, 0);
                if (t.getTimeInMillis() > now) return t.getTimeInMillis();
            }
            c.add(Calendar.DAY_OF_YEAR, 1);
        }
        Calendar t = Calendar.getInstance();
        t.add(Calendar.DAY_OF_YEAR, 1);
        t.set(Calendar.HOUR_OF_DAY, timeMinutes / 60);
        t.set(Calendar.MINUTE, timeMinutes % 60);
        t.set(Calendar.SECOND, 0); t.set(Calendar.MILLISECOND, 0);
        return t.getTimeInMillis();
    }

    private static boolean runsOn(int mask, int calendarDow) {
        int bit = (calendarDow + 6) % 7; // Sun->0..Sat->6
        return (mask & (1 << bit)) != 0;
    }
}