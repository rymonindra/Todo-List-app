package com.example.todo.reminders;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;

import com.example.todo.models.Task;

public class ReminderScheduler {
    public static void schedule(Context ctx, Task task) {
        if (task == null || task.remindAt == null || task.done) return;
        long when = task.remindAt;
        long now = System.currentTimeMillis();
        if (when < now) {
            when = nextTime(task.repeat, when);
            if (when <= now) when = now + 60_000;
        }
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(ctx, task, PendingIntent.FLAG_UPDATE_CURRENT);
        try {
            if (android.os.Build.VERSION.SDK_INT >= 23) am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, when, pi);
            else am.setExact(AlarmManager.RTC_WAKEUP, when, pi);
        } catch (Throwable t) {
            am.set(AlarmManager.RTC_WAKEUP, when, pi);
        }
    }

    public static void cancel(Context ctx, Task task) {
        AlarmManager am = (AlarmManager) ctx.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pending(ctx, task, PendingIntent.FLAG_NO_CREATE);
        if (pi != null) am.cancel(pi);
    }

    private static PendingIntent pending(Context ctx, Task task, int flags) {
        Intent i = new Intent(ctx, ReminderReceiver.class);
        i.putExtra("id", task.id);
        i.putExtra("title", task.title);
        i.putExtra("repeat", task.repeat);
        i.putExtra("dueAt", task.dueAt);
        i.putExtra("remindAt", task.remindAt != null ? task.remindAt : 0L);
        int req = (task.id != null ? (task.id.hashCode() & 0x7fffffff) : (int) System.currentTimeMillis());
        return PendingIntent.getBroadcast(ctx, req, i, flags | PendingIntent.FLAG_IMMUTABLE);
    }

    public static long nextTime(String repeat, long from) {
        if (repeat == null) repeat = "none";
        long day = 24L * 60 * 60 * 1000;
        switch (repeat) {
            case "daily":  return from + day;
            case "weekly": return from + 7 * day;
            case "monthly":
                java.util.Calendar c = java.util.Calendar.getInstance();
                c.setTimeInMillis(from);
                c.add(java.util.Calendar.MONTH, 1);
                return c.getTimeInMillis();
            default: return from;
        }
    }
}