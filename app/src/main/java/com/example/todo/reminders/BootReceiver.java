package com.example.todo.reminders;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.example.todo.db.Db;
import com.example.todo.models.Routine;
import com.example.todo.models.Task;

import java.util.List;

public class BootReceiver extends BroadcastReceiver {
    @Override public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;

        new Thread(() -> {
            Db db = Db.get(context);
            long now = System.currentTimeMillis();
            List<Task> tasks = db.getUpcomingReminders(now);
            for (Task t : tasks) ReminderScheduler.schedule(context, t);

            List<Routine> routines = db.getRoutinesRemindable();
            for (Routine r : routines) RoutineScheduler.schedule(context, r);
        }).start();
    }
}