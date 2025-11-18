package com.example.todo.db;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

public class TodoDbHelper extends SQLiteOpenHelper {

    public static final String DB_NAME = "todo.db";
    public static final int DB_VERSION = 3; // bumped to 3 for custom_reminders

    public TodoDbHelper(Context ctx) { super(ctx, DB_NAME, null, DB_VERSION); }

    @Override public void onConfigure(SQLiteDatabase db) {
        super.onConfigure(db);
        db.setForeignKeyConstraintsEnabled(true);
    }

    @Override public void onCreate(SQLiteDatabase db) {
        // tasks (global)
        db.execSQL("CREATE TABLE tasks (" +
                "id TEXT PRIMARY KEY," +
                "title TEXT NOT NULL," +
                "category TEXT," +
                "done INTEGER NOT NULL DEFAULT 0," +
                "createdAt INTEGER NOT NULL," +
                "dueAt INTEGER NOT NULL," +
                "remindAt INTEGER," +
                "repeat TEXT NOT NULL DEFAULT 'none'," +
                "sortOrder INTEGER NOT NULL," +
                "completedAt INTEGER)");
        db.execSQL("CREATE INDEX idx_tasks_dueAt ON tasks(dueAt)");
        db.execSQL("CREATE INDEX idx_tasks_remindAt ON tasks(remindAt)");
        db.execSQL("CREATE INDEX idx_tasks_done ON tasks(done)");

        // routines
        db.execSQL("CREATE TABLE routines (" +
                "id TEXT PRIMARY KEY," +
                "title TEXT NOT NULL," +
                "category TEXT," +
                "timeMinutes INTEGER NOT NULL," +
                "remind INTEGER NOT NULL DEFAULT 0," +
                "daysMask INTEGER NOT NULL," +
                "createdAt INTEGER NOT NULL," +
                "lastDoneEpoch INTEGER)");
        db.execSQL("CREATE INDEX idx_routines_time ON routines(timeMinutes)");

        // custom reminders (new)
        db.execSQL("CREATE TABLE custom_reminders (" +
                "id TEXT PRIMARY KEY," +
                "taskId TEXT NOT NULL," +
                "runAt INTEGER NOT NULL," +
                "consumed INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX idx_custom_task ON custom_reminders(taskId)");
        db.execSQL("CREATE INDEX idx_custom_runAt ON custom_reminders(runAt)");
    }

    @Override public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        if (oldVersion < 2) {
            // If you were on v1 with listId, migrate to global tasks (safe no-op if fresh)
            try { db.execSQL("ALTER TABLE tasks RENAME TO tasks_old"); } catch (Exception ignore) {}
            db.execSQL("CREATE TABLE IF NOT EXISTS tasks (" +
                    "id TEXT PRIMARY KEY," +
                    "title TEXT NOT NULL," +
                    "category TEXT," +
                    "done INTEGER NOT NULL DEFAULT 0," +
                    "createdAt INTEGER NOT NULL," +
                    "dueAt INTEGER NOT NULL," +
                    "remindAt INTEGER," +
                    "repeat TEXT NOT NULL DEFAULT 'none'," +
                    "sortOrder INTEGER NOT NULL," +
                    "completedAt INTEGER)");
            try {
                db.execSQL("INSERT INTO tasks (id, title, category, done, createdAt, dueAt, remindAt, repeat, sortOrder, completedAt) " +
                        "SELECT id, title, category, done, createdAt, dueAt, remindAt, repeat, sortOrder, completedAt FROM tasks_old");
                db.execSQL("DROP TABLE tasks_old");
            } catch (Exception ignore) {}
            try { db.execSQL("DROP TABLE IF EXISTS lists"); } catch (Exception ignore) {}

            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_dueAt ON tasks(dueAt)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_remindAt ON tasks(remindAt)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_tasks_done ON tasks(done)");
        }
        if (oldVersion < 3) {
            db.execSQL("CREATE TABLE IF NOT EXISTS custom_reminders (" +
                    "id TEXT PRIMARY KEY," +
                    "taskId TEXT NOT NULL," +
                    "runAt INTEGER NOT NULL," +
                    "consumed INTEGER NOT NULL DEFAULT 0)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_custom_task ON custom_reminders(taskId)");
            db.execSQL("CREATE INDEX IF NOT EXISTS idx_custom_runAt ON custom_reminders(runAt)");
        }
    }
}