package com.example.todo.db;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import com.example.todo.models.Routine;
import com.example.todo.models.Task;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;

public class Db {
    private static Db INSTANCE;
    private final TodoDbHelper helper;
    private final Executor io = Executors.newSingleThreadExecutor();

    public interface Callback<T> { void onResult(T result); }

    private Db(Context ctx) { helper = new TodoDbHelper(ctx.getApplicationContext()); }
    public static synchronized Db get(Context ctx) {
        if (INSTANCE == null) INSTANCE = new Db(ctx);
        return INSTANCE;
    }

    // ===== Tasks (global) =====
    public void getTasksAllAsync(Callback<List<Task>> cb) { io.execute(() -> cb.onResult(getTasksAll())); }
    public List<Task> getTasksAll() { return queryTasks(null, null, "sortOrder ASC"); }

    // Uncompleted tasks (not done), sorted by dueAt ASC (then createdAt DESC)
    public void getUncompletedAsync(Callback<List<Task>> cb) {
        io.execute(() -> cb.onResult(getUncompleted()));
    }
    public List<Task> getUncompleted() {
        // Show earliest due first; if dueAt equals, newer created first
        return queryTasks("done=0", null, "dueAt ASC, createdAt DESC");
    }



    public void getTasksByDueRangeAsync(long start, long end, Callback<List<Task>> cb) {
        io.execute(() -> cb.onResult(getTasksByDueRange(start, end)));
    }
    public List<Task> getTasksByDueRange(long start, long end) {
        return queryTasks("dueAt>=? AND dueAt<?", new String[]{String.valueOf(start), String.valueOf(end)}, "dueAt ASC");
    }

    public void getCompletedAsync(Callback<List<Task>> cb) { io.execute(() -> cb.onResult(getCompleted())); }
    public List<Task> getCompleted() { return queryTasks("done=1", null, "completedAt DESC"); }

    public void getUpcomingRemindersAsync(long now, Callback<List<Task>> cb) {
        io.execute(() -> cb.onResult(getUpcomingReminders(now)));
    }
    public List<Task> getUpcomingReminders(long now) {
        return queryTasks("done=0 AND remindAt IS NOT NULL AND remindAt>?", new String[]{String.valueOf(now)}, "remindAt ASC");
    }

    private List<Task> queryTasks(String sel, String[] args, String orderBy) {
        List<Task> out = new ArrayList<>();
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor c = db.query("tasks", null, sel, args, null, null, orderBy)) {
            while (c.moveToNext()) out.add(fromCursorTask(c));
        }
        return out;
    }

    private Task fromCursorTask(Cursor c) {
        Task t = new Task();
        t.id = c.getString(c.getColumnIndexOrThrow("id"));
        t.title = c.getString(c.getColumnIndexOrThrow("title"));
        t.category = c.getString(c.getColumnIndexOrThrow("category"));
        t.done = c.getInt(c.getColumnIndexOrThrow("done")) == 1;
        t.createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt"));
        t.dueAt = c.getLong(c.getColumnIndexOrThrow("dueAt"));
        if (!c.isNull(c.getColumnIndexOrThrow("remindAt"))) t.remindAt = c.getLong(c.getColumnIndexOrThrow("remindAt"));
        t.repeat = c.getString(c.getColumnIndexOrThrow("repeat"));
        if (!c.isNull(c.getColumnIndexOrThrow("sortOrder"))) t.order = c.getLong(c.getColumnIndexOrThrow("sortOrder"));
        if (!c.isNull(c.getColumnIndexOrThrow("completedAt"))) t.completedAt = c.getLong(c.getColumnIndexOrThrow("completedAt"));
        return t;
    }

    public void insertTaskAsync(Task t, Runnable done) { io.execute(() -> { insertTask(t); if (done != null) done.run(); }); }
    public void insertTask(Task t) {
        if (t.id == null) t.id = UUID.randomUUID().toString();
        if (t.order == null) t.order = System.currentTimeMillis();
        if (t.repeat == null) t.repeat = "none";
        ContentValues v = new ContentValues();
        v.put("id", t.id); v.put("title", t.title); v.put("category", t.category);
        v.put("done", t.done ? 1 : 0); v.put("createdAt", t.createdAt);
        v.put("dueAt", t.dueAt);
        if (t.remindAt != null) v.put("remindAt", t.remindAt); else v.putNull("remindAt");
        v.put("repeat", t.repeat); v.put("sortOrder", t.order);
        if (t.completedAt != null) v.put("completedAt", t.completedAt); else v.putNull("completedAt");
        try (SQLiteDatabase db = helper.getWritableDatabase()) { db.insertOrThrow("tasks", null, v); }
    }

    public void updateTaskCoreAsync(Task t, Runnable done) { io.execute(() -> { updateTaskCore(t); if (done != null) done.run(); }); }
    public void updateTaskCore(Task t) {
        ContentValues v = new ContentValues();
        v.put("title", t.title);
        v.put("category", t.category);
        v.put("dueAt", t.dueAt);
        if (t.remindAt != null) v.put("remindAt", t.remindAt); else v.putNull("remindAt");
        v.put("repeat", t.repeat != null ? t.repeat : "none");
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.update("tasks", v, "id=?", new String[]{t.id});
        }
    }

    public void updateTaskDoneAsync(String id, boolean done, Long completedAt, Runnable cb) {
        io.execute(() -> { updateTaskDone(id, done, completedAt); if (cb != null) cb.run(); });
    }
    public void updateTaskDone(String id, boolean done, Long completedAt) {
        ContentValues v = new ContentValues();
        v.put("done", done ? 1 : 0);
        if (completedAt != null) v.put("completedAt", completedAt); else v.putNull("completedAt");
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.update("tasks", v, "id=?", new String[]{id});
        }
    }

    public void deleteTaskAsync(String id, Runnable cb) { io.execute(() -> { deleteTask(id); if (cb != null) cb.run(); }); }
    public void deleteTask(String id) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.delete("tasks", "id=?", new String[]{id});
            db.delete("custom_reminders", "taskId=?", new String[]{id}); // cleanup custom entries
        }
    }

    public void updateOrdersBatchAsync(List<Task> ordered) { io.execute(() -> updateOrdersBatch(ordered)); }
    public void updateOrdersBatch(List<Task> ordered) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.beginTransaction();
            try {
                for (int i = 0; i < ordered.size(); i++) {
                    Task t = ordered.get(i);
                    ContentValues v = new ContentValues();
                    v.put("sortOrder", (long) (i * 10));
                    db.update("tasks", v, "id=?", new String[]{t.id});
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    // Get one task by id
    public Task getTaskById(String id) {
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor c = db.query("tasks", null, "id=?", new String[]{id}, null, null, null)) {
            if (c.moveToFirst()) return fromCursorTask(c);
        }
        return null;
    }

    // ===== Custom reminders =====
    public void insertCustomRemindersAsync(String taskId, List<Long> runAts, Runnable done) {
        io.execute(() -> { insertCustomReminders(taskId, runAts); if (done != null) done.run(); });
    }
    public void insertCustomReminders(String taskId, List<Long> runAts) {
        if (runAts == null || runAts.isEmpty()) return;
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.beginTransaction();
            try {
                for (Long at : runAts) {
                    ContentValues v = new ContentValues();
                    v.put("id", UUID.randomUUID().toString());
                    v.put("taskId", taskId);
                    v.put("runAt", at);
                    v.put("consumed", 0);
                    db.insertOrThrow("custom_reminders", null, v);
                }
                db.setTransactionSuccessful();
            } finally {
                db.endTransaction();
            }
        }
    }

    public void deleteCustomForTask(String taskId) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.delete("custom_reminders", "taskId=?", new String[]{taskId});
        }
    }

    public void markCustomReminderConsumed(String taskId, long runAt) {
        ContentValues v = new ContentValues();
        v.put("consumed", 1);
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.update("custom_reminders", v, "taskId=? AND runAt=?", new String[]{taskId, String.valueOf(runAt)});
        }
    }

    public Long getNextCustomReminder(String taskId, long now) {
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor c = db.query("custom_reminders", new String[]{"runAt"},
                     "taskId=? AND consumed=0 AND runAt>?",
                     new String[]{taskId, String.valueOf(now)},
                     null, null, "runAt ASC", "1")) {
            if (c.moveToFirst()) return c.getLong(0);
        }
        return null;
    }

    public Map<String, Long> getNextCustomForAll(long now) {
        Map<String, Long> map = new HashMap<>();
        String sql = "SELECT taskId, MIN(runAt) AS nextAt FROM custom_reminders WHERE consumed=0 AND runAt>? GROUP BY taskId";
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor c = db.rawQuery(sql, new String[]{String.valueOf(now)})) {
            while (c.moveToNext()) {
                map.put(c.getString(0), c.getLong(1));
            }
        }
        return map;
    }

    // ===== Routines (unchanged) =====
    public void getRoutinesAsync(Callback<List<Routine>> cb) { io.execute(() -> cb.onResult(getRoutines())); }
    public List<Routine> getRoutines() {
        List<Routine> out = new ArrayList<>();
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor c = db.query("routines", null, null, null, null, null, "timeMinutes ASC")) {
            while (c.moveToNext()) {
                Routine r = new Routine();
                r.id = c.getString(c.getColumnIndexOrThrow("id"));
                r.title = c.getString(c.getColumnIndexOrThrow("title"));
                r.category = c.getString(c.getColumnIndexOrThrow("category"));
                r.timeMinutes = c.getInt(c.getColumnIndexOrThrow("timeMinutes"));
                r.remind = c.getInt(c.getColumnIndexOrThrow("remind")) == 1;
                r.daysMask = c.getInt(c.getColumnIndexOrThrow("daysMask"));
                r.createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt"));
                if (!c.isNull(c.getColumnIndexOrThrow("lastDoneEpoch")))
                    r.lastDoneEpoch = c.getInt(c.getColumnIndexOrThrow("lastDoneEpoch"));
                out.add(r);
            }
        }
        return out;
    }

    public List<Routine> getRoutinesRemindable() {
        List<Routine> out = new ArrayList<>();
        try (SQLiteDatabase db = helper.getReadableDatabase();
             Cursor c = db.query("routines", null, "remind=1", null, null, null, "timeMinutes ASC")) {
            while (c.moveToNext()) {
                Routine r = new Routine();
                r.id = c.getString(c.getColumnIndexOrThrow("id"));
                r.title = c.getString(c.getColumnIndexOrThrow("title"));
                r.category = c.getString(c.getColumnIndexOrThrow("category"));
                r.timeMinutes = c.getInt(c.getColumnIndexOrThrow("timeMinutes"));
                r.remind = c.getInt(c.getColumnIndexOrThrow("remind")) == 1;
                r.daysMask = c.getInt(c.getColumnIndexOrThrow("daysMask"));
                r.createdAt = c.getLong(c.getColumnIndexOrThrow("createdAt"));
                if (!c.isNull(c.getColumnIndexOrThrow("lastDoneEpoch")))
                    r.lastDoneEpoch = c.getInt(c.getColumnIndexOrThrow("lastDoneEpoch"));
                out.add(r);
            }
        }
        return out;
    }

    public void insertRoutineAsync(Routine r, Runnable done) { io.execute(() -> { insertRoutine(r); if (done != null) done.run(); }); }
    public void insertRoutine(Routine r) {
        if (r.id == null) r.id = UUID.randomUUID().toString();
        ContentValues v = new ContentValues();
        v.put("id", r.id); v.put("title", r.title); v.put("category", r.category);
        v.put("timeMinutes", r.timeMinutes); v.put("remind", r.remind ? 1 : 0);
        v.put("daysMask", r.daysMask); v.put("createdAt", r.createdAt);
        if (r.lastDoneEpoch != null) v.put("lastDoneEpoch", r.lastDoneEpoch); else v.putNull("lastDoneEpoch");
        try (SQLiteDatabase db = helper.getWritableDatabase()) { db.insertOrThrow("routines", null, v); }
    }

    public void updateRoutineAsync(Routine r, Runnable done) { io.execute(() -> { updateRoutine(r); if (done != null) done.run(); }); }
    public void updateRoutine(Routine r) {
        ContentValues v = new ContentValues();
        v.put("title", r.title); v.put("category", r.category);
        v.put("timeMinutes", r.timeMinutes); v.put("remind", r.remind ? 1 : 0);
        v.put("daysMask", r.daysMask);
        if (r.lastDoneEpoch != null) v.put("lastDoneEpoch", r.lastDoneEpoch); else v.putNull("lastDoneEpoch");
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.update("routines", v, "id=?", new String[]{r.id});
        }
    }

    public void deleteRoutineAsync(String id, Runnable done) { io.execute(() -> { deleteRoutine(id); if (done != null) done.run(); }); }
    public void deleteRoutine(String id) {
        try (SQLiteDatabase db = helper.getWritableDatabase()) {
            db.delete("routines", "id=?", new String[]{id});
        }
    }
}