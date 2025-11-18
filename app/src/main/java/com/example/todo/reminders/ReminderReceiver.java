package com.example.todo.reminders;

import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;

import androidx.core.app.NotificationCompat;

import com.example.todo.R;
import com.example.todo.ToDoActivity;
import com.example.todo.models.Task;

public class ReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "todo_reminders";

    @Override
    public void onReceive(Context context, Intent intent) {
        ensureChannel(context);

        String title = intent.getStringExtra("title");
        String repeat = intent.getStringExtra("repeat");
        long dueAt = intent.getLongExtra("dueAt", 0L);
        long remindAt = intent.getLongExtra("remindAt", 0L);
        String id = intent.getStringExtra("id");

        Intent open = new Intent(context, ToDoActivity.class);
        PendingIntent content = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_IMMUTABLE | PendingIntent.FLAG_UPDATE_CURRENT);

        NotificationCompat.Builder nb = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_notification)
                .setContentTitle("Task reminder")
                .setContentText(title != null ? title : "Task")
                .setAutoCancel(true)
                .setContentIntent(content)
                .setPriority(NotificationCompat.PRIORITY_HIGH);

        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        int nid = (id != null ? (id.hashCode() & 0x7fffffff) : (int) System.currentTimeMillis());
        nm.notify(nid, nb.build());

        if (repeat != null && !"none".equalsIgnoreCase(repeat)) {
            long next = ReminderScheduler.nextTime(repeat, remindAt > 0 ? remindAt : dueAt);
            Task t = new Task();
            t.id = id; t.title = title; t.dueAt = dueAt; t.remindAt = next; t.repeat = repeat; t.done = false;
            ReminderScheduler.schedule(context, t);
        }
    }

    private void ensureChannel(Context ctx) {
        NotificationManager nm = (NotificationManager) ctx.getSystemService(Context.NOTIFICATION_SERVICE);
        if (android.os.Build.VERSION.SDK_INT < 26) return;
        if (nm.getNotificationChannel(CHANNEL_ID) != null) return;
        NotificationChannel ch = new NotificationChannel(CHANNEL_ID, "Todo Reminders", NotificationManager.IMPORTANCE_HIGH);
        ch.setDescription("Task & Routine reminders");
        ch.enableLights(true);
        ch.setLightColor(Color.MAGENTA);
        nm.createNotificationChannel(ch);
    }
}