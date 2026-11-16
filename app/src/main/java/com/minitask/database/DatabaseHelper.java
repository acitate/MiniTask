package com.minitask.database;

import android.content.Context;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;

import androidx.annotation.NonNull;

/**
 * SQLite database helper for MiniTask application.
 * Manages database creation, versioning, and schema migrations.
 */
public class DatabaseHelper extends SQLiteOpenHelper {
    
    private static final String DATABASE_NAME = "minitask.db";
    private static final int DATABASE_VERSION = 1;

    // Table names
    public static final String TABLE_TASKS = "tasks";
    public static final String TABLE_DAILY_PLAN_ITEMS = "daily_plan_items";

    // Task table columns
    public static final String COLUMN_TASK_ID = "id";
    public static final String COLUMN_PARENT_ID = "parent_id";
    public static final String COLUMN_TITLE = "title";
    public static final String COLUMN_NOTES = "notes";
    public static final String COLUMN_IS_LONG_TERM = "is_long_term";
    public static final String COLUMN_DUE_DATE = "due_date";
    public static final String COLUMN_IS_COMPLETED = "is_completed";
    public static final String COLUMN_CREATED_AT = "created_at";
    public static final String COLUMN_UPDATED_AT = "updated_at";

    // Daily plan item table columns
    public static final String COLUMN_ITEM_ID = "id";
    public static final String COLUMN_DAILY_TASK_ID = "task_id";
    public static final String COLUMN_PLAN_DATE = "plan_date";
    public static final String COLUMN_POSITION = "position";

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(@NonNull SQLiteDatabase db) {
        createTables(db);
    }

    @Override
    public void onUpgrade(@NonNull SQLiteDatabase db, int oldVersion, int newVersion) {
        // For future migrations
        if (oldVersion < 1) {
            createTables(db);
        }
    }

    private void createTables(@NonNull SQLiteDatabase db) {
        // Create tasks table
        db.execSQL("CREATE TABLE " + TABLE_TASKS + " (" +
                COLUMN_TASK_ID + " INTEGER PRIMARY KEY," +
                COLUMN_PARENT_ID + " INTEGER NULL REFERENCES " + TABLE_TASKS + "(" + COLUMN_TASK_ID + ") ON DELETE CASCADE," +
                COLUMN_TITLE + " TEXT NOT NULL CHECK (length(trim(" + COLUMN_TITLE + ")) > 0)," +
                COLUMN_NOTES + " TEXT NULL," +
                COLUMN_IS_LONG_TERM + " INTEGER NOT NULL DEFAULT 1 CHECK (" + COLUMN_IS_LONG_TERM + " IN (0, 1))," +
                COLUMN_DUE_DATE + " TEXT NULL CHECK (" +
                "    " + COLUMN_DUE_DATE + " IS NULL OR (" +
                "        length(" + COLUMN_DUE_DATE + ") = 10" +
                "        AND " + COLUMN_DUE_DATE + " GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'" +
                "    )" +
                ")," +
                COLUMN_IS_COMPLETED + " INTEGER NOT NULL DEFAULT 0 CHECK (" + COLUMN_IS_COMPLETED + " IN (0, 1))," +
                COLUMN_CREATED_AT + " TEXT NOT NULL," +
                COLUMN_UPDATED_AT + " TEXT NOT NULL," +
                "CHECK (" + COLUMN_PARENT_ID + " IS NULL OR " + COLUMN_PARENT_ID + " != " + COLUMN_TASK_ID + ")" +
                ");");

        // Create indexes for tasks table
        db.execSQL("CREATE INDEX tasks_parent_id_idx ON " + TABLE_TASKS + "(" + COLUMN_PARENT_ID + ");");
        db.execSQL("CREATE INDEX tasks_long_term_idx ON " + TABLE_TASKS + "(" + COLUMN_IS_LONG_TERM + ");");

        // Create daily_plan_items table
        db.execSQL("CREATE TABLE " + TABLE_DAILY_PLAN_ITEMS + " (" +
                COLUMN_ITEM_ID + " INTEGER PRIMARY KEY," +
                COLUMN_DAILY_TASK_ID + " INTEGER NOT NULL REFERENCES " + TABLE_TASKS + "(" + COLUMN_TASK_ID + ") ON DELETE CASCADE," +
                COLUMN_PLAN_DATE + " TEXT NOT NULL CHECK (" +
                "    length(" + COLUMN_PLAN_DATE + ") = 10" +
                "    AND " + COLUMN_PLAN_DATE + " GLOB '[0-9][0-9][0-9][0-9]-[0-9][0-9]-[0-9][0-9]'" +
                ")," +
                COLUMN_POSITION + " INTEGER NOT NULL CHECK (" + COLUMN_POSITION + " >= 0)," +
                "UNIQUE (" + COLUMN_DAILY_TASK_ID + ", " + COLUMN_PLAN_DATE + ")" +
                ");");

        // Create index for daily_plan_items table
        db.execSQL("CREATE INDEX daily_plan_date_position_idx ON " + 
                  TABLE_DAILY_PLAN_ITEMS + "(" + COLUMN_PLAN_DATE + ", " + COLUMN_POSITION + ", " + COLUMN_ITEM_ID + ");");
    }

    @Override
    public void onConfigure(@NonNull SQLiteDatabase db) {
        super.onConfigure(db);
        // Enable foreign key constraints
        db.setForeignKeyConstraintsEnabled(true);
    }
}
