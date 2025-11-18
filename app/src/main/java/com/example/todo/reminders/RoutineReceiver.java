package com.example.todo.reminders;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import androidx.core.app.NotificationCompat;

import com.example.todo.ToDoActivity;

public class RoutineReceiver extends BroadcastReceiver {
    private static final String CHANNEL_ID = "todo_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        ensureChannel(context);

        String id = intent.getStringExtra("id");
        String title = intent.getStringExtra("title");
        int daysMask = intent.getIntExtra("daysMask", 0);
        int timeMinutes = intent.getIntExtra("timeMinutes", 9 * 60);

        Intent open = new Intent(context, ToDoActivity.class);
        PendingIntent content = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder nb = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("Routine")
                .setContentText(title != null ? title : "Routine reminder")
                .setAutoCancel(true)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setContentIntent(content);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        nm.notify((id != null ? (id.hashCode() & 0x7fffffff) : (int) System.currentTimeMillis()), nb.build());

        // Reschedule next with same id (stable request code)
        long next = RoutineScheduler.nextOccurrenceMillis(daysMask, timeMinutes);
        Intent i = new Intent(context, RoutineReceiver.class);
        i.putExtra("id", id);
        i.putExtra("title", title);
        i.putExtra("daysMask", daysMask);
        i.putExtra("timeMinutes", timeMinutes);
        PendingIntent pi = PendingIntent.getBroadcast(context,
                id != null ? (id.hashCode() & 0x7fffffff) : 0,
                i, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            android.app.AlarmManager am = (android.app.AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
            if (am != null) {
                if (android.os.Build.VERSION.SDK_INT >= 23)
                    am.setExactAndAllowWhileIdle(android.app.AlarmManager.RTC_WAKEUP, next, pi);
                else am.setExact(android.app.AlarmManager.RTC_WAKEUP, next, pi);
            }
        } catch (Throwable ignore) {}
    }

    private void ensureChannel(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (android.os.Build.VERSION.SDK_INT < 26) return;
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Todo Reminders", NotificationManager.IMPORTANCE_HIGH);
        nm.createNotificationChannel(ch);
    }
}