package com.minitask.database;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.models.Task;
import com.minitask.models.TaskStateChange;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Repository for task persistence operations.
 * Handles all database operations related to tasks.
 */
public class TaskRepository {
    
    private final DatabaseHelper dbHelper;
    private final SimpleDateFormat dateFormat;

    public TaskRepository(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
        this.dateFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US);
        this.dateFormat.setTimeZone(java.util.TimeZone.getTimeZone("UTC"));
    }

    /**
     * Creates a new task in the database.
     * 
     * @param title Task title (required)
     * @param parentId Parent task ID (optional)
     * @param notes Task notes (optional)
     * @param dueDate Due date in ISO 8601 format (optional)
     * @param isLongTerm Whether this is a long-term task
     * @param isCompleted Completion status
     * @return The created task with generated ID
     */
    public Task createTask(String title, @Nullable Integer parentId, @Nullable String notes,
                          @Nullable String dueDate, boolean isLongTerm, boolean isCompleted) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            ContentValues values = new ContentValues();
            if (parentId != null) {
                values.put(DatabaseHelper.COLUMN_PARENT_ID, parentId);
            }
            values.put(DatabaseHelper.COLUMN_TITLE, title);
            if (notes != null) {
                values.put(DatabaseHelper.COLUMN_NOTES, notes);
            }
            values.put(DatabaseHelper.COLUMN_IS_LONG_TERM, isLongTerm ? 1 : 0);
            if (dueDate != null) {
                values.put(DatabaseHelper.COLUMN_DUE_DATE, dueDate);
            }
            values.put(DatabaseHelper.COLUMN_IS_COMPLETED, isCompleted ? 1 : 0);
            
            String now = dateFormat.format(new Date());
            values.put(DatabaseHelper.COLUMN_CREATED_AT, now);
            values.put(DatabaseHelper.COLUMN_UPDATED_AT, now);
            values.put(DatabaseHelper.COLUMN_ADDED_AT, now);
            if (isCompleted) values.put(DatabaseHelper.COLUMN_COMPLETED_AT, now);

            long taskId = db.insert(DatabaseHelper.TABLE_TASKS, null, values);
            if (taskId == -1) {
                throw new RuntimeException("Failed to create task");
            }
            ContentValues history = new ContentValues();
            history.put(DatabaseHelper.COLUMN_HISTORY_TASK_ID, taskId);
            history.put(DatabaseHelper.COLUMN_HISTORY_COMPLETED, isCompleted ? 1 : 0);
            history.put(DatabaseHelper.COLUMN_HISTORY_CHANGED_AT, now);
            db.insertOrThrow(DatabaseHelper.TABLE_TASK_STATE_HISTORY, null, history);

            db.setTransactionSuccessful();
            return getTaskById((int) taskId);
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Retrieves a task by its ID.
     * 
     * @param taskId Task ID
     * @return Task object or null if not found
     */
    @Nullable
    public Task getTaskById(int taskId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_TASKS,
                null,
                DatabaseHelper.COLUMN_TASK_ID + " = ?",
                new String[]{String.valueOf(taskId)},
                null,
                null,
                null
        );

        try {
            if (cursor.moveToFirst()) {
                return taskFromCursor(cursor);
            }
            return null;
        } finally {
            cursor.close();
        }
    }

    /**
     * Retrieves all tasks.
     * 
     * @return List of all tasks
     */
    public List<Task> getAllTasks() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_TASKS,
                null,
                null,
                null,
                null,
                null,
                DatabaseHelper.COLUMN_TASK_ID + " ASC"
        );

        return tasksFromCursor(cursor);
    }

    /**
     * Retrieves all long-term tasks.
     * 
     * @return List of long-term tasks
     */
    public List<Task> getLongTermTasks() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_TASKS,
                null,
                DatabaseHelper.COLUMN_IS_LONG_TERM + " = ?",
                new String[]{"1"},
                null,
                null,
                DatabaseHelper.COLUMN_TASK_ID + " ASC"
        );

        return tasksFromCursor(cursor);
    }

    /**
     * Retrieves child tasks of a given parent.
     * 
     * @param parentId Parent task ID
     * @return List of child tasks
     */
    public List<Task> getChildTasks(int parentId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_TASKS,
                null,
                DatabaseHelper.COLUMN_PARENT_ID + " = ?",
                new String[]{String.valueOf(parentId)},
                null,
                null,
                DatabaseHelper.COLUMN_TASK_ID + " ASC"
        );

        return tasksFromCursor(cursor);
    }

    /**
     * Updates a task in the database.
     * 
     * @param taskId Task ID to update
     * @param title New title (null to keep unchanged)
     * @param notes New notes (null to keep unchanged)
     * @param parentId New parent ID (null to keep unchanged)
     * @param dueDate New due date (null to keep unchanged)
     * @param isCompleted New completion status (null to keep unchanged)
     * @return Updated task or null if not found
     */
    @Nullable
    public Task updateTask(int taskId, @Nullable String title, @Nullable String notes,
                          @Nullable Integer parentId, @Nullable String dueDate,
                          @Nullable Boolean isCompleted) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            boolean wasCompleted = false;
            if (isCompleted != null) {
                Cursor current = db.query(DatabaseHelper.TABLE_TASKS,
                        new String[]{DatabaseHelper.COLUMN_IS_COMPLETED},
                        DatabaseHelper.COLUMN_TASK_ID + " = ?",
                        new String[]{String.valueOf(taskId)}, null, null, null);
                try {
                    if (!current.moveToFirst()) return null;
                    wasCompleted = current.getInt(0) == 1;
                } finally {
                    current.close();
                }
            }
            ContentValues values = new ContentValues();
            String now = dateFormat.format(new Date());
            if (title != null) {
                values.put(DatabaseHelper.COLUMN_TITLE, title);
            }
            if (notes != null) {
                values.put(DatabaseHelper.COLUMN_NOTES, notes);
            }
            if (parentId != null) {
                values.put(DatabaseHelper.COLUMN_PARENT_ID, parentId);
            }
            if (dueDate != null) {
                values.put(DatabaseHelper.COLUMN_DUE_DATE, dueDate);
            }
            if (isCompleted != null) {
                values.put(DatabaseHelper.COLUMN_IS_COMPLETED, isCompleted ? 1 : 0);
                if (!isCompleted) {
                    values.putNull(DatabaseHelper.COLUMN_COMPLETED_AT);
                } else if (!wasCompleted) {
                    values.put(DatabaseHelper.COLUMN_COMPLETED_AT, now);
                }
            }
            values.put(DatabaseHelper.COLUMN_UPDATED_AT, now);

            int rowsAffected = db.update(
                    DatabaseHelper.TABLE_TASKS,
                    values,
                    DatabaseHelper.COLUMN_TASK_ID + " = ?",
                    new String[]{String.valueOf(taskId)}
            );

            if (rowsAffected == 0) {
                return null;
            }

            if (isCompleted != null && isCompleted != wasCompleted) {
                ContentValues history = new ContentValues();
                history.put(DatabaseHelper.COLUMN_HISTORY_TASK_ID, taskId);
                history.put(DatabaseHelper.COLUMN_HISTORY_COMPLETED, isCompleted ? 1 : 0);
                history.put(DatabaseHelper.COLUMN_HISTORY_CHANGED_AT, now);
                db.insertOrThrow(DatabaseHelper.TABLE_TASK_STATE_HISTORY, null, history);
            }

            db.setTransactionSuccessful();
            return getTaskById(taskId);
        } finally {
            db.endTransaction();
        }
    }

    /** Updates editable detail fields, where null notes/deadline clears the value. */
    @Nullable
    public Task updateTaskDetails(int taskId, @NonNull String title,
                                  @Nullable String notes, @Nullable String dueDate) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COLUMN_TITLE, title);
        if (notes == null || notes.isEmpty()) {
            values.putNull(DatabaseHelper.COLUMN_NOTES);
        } else {
            values.put(DatabaseHelper.COLUMN_NOTES, notes);
        }
        if (dueDate == null) {
            values.putNull(DatabaseHelper.COLUMN_DUE_DATE);
        } else {
            values.put(DatabaseHelper.COLUMN_DUE_DATE, dueDate);
        }
        values.put(DatabaseHelper.COLUMN_UPDATED_AT, dateFormat.format(new Date()));
        int changed = db.update(DatabaseHelper.TABLE_TASKS, values,
                DatabaseHelper.COLUMN_TASK_ID + " = ?",
                new String[]{String.valueOf(taskId)});
        return changed == 0 ? null : getTaskById(taskId);
    }

    /**
     * Deletes a task and its associated daily plan items.
     * 
     * @param taskId Task ID to delete
     * @return true if deleted successfully, false otherwise
     */
    public boolean deleteTask(int taskId) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            // Delete daily plan items first (foreign key constraint)
            int dailyItemsDeleted = db.delete(
                    DatabaseHelper.TABLE_DAILY_PLAN_ITEMS,
                    DatabaseHelper.COLUMN_TASK_ID + " = ?",
                    new String[]{String.valueOf(taskId)}
            );

            // Delete the task
            int tasksDeleted = db.delete(
                    DatabaseHelper.TABLE_TASKS,
                    DatabaseHelper.COLUMN_TASK_ID + " = ?",
                    new String[]{String.valueOf(taskId)}
            );

            if (tasksDeleted > 0) {
                db.setTransactionSuccessful();
                return true;
            }
            return false;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Updates only the completion status of a task.
     * 
     * @param taskId Task ID
     * @param completed New completion status
     * @return Updated task or null if not found
     */
    @Nullable
    public Task setTaskCompleted(int taskId, boolean completed) {
        return updateTask(taskId, null, null, null, null, completed);
    }

    /** Returns the latest completion value before a UTC instant, or null if no history exists. */
    @Nullable
    public Boolean getCompletionStateBefore(int taskId, @NonNull String utcExclusive) {
        if (dbHelper == null) return null;
        Cursor cursor = dbHelper.getReadableDatabase().rawQuery(
                "SELECT " + DatabaseHelper.COLUMN_HISTORY_COMPLETED + " FROM "
                        + DatabaseHelper.TABLE_TASK_STATE_HISTORY + " WHERE "
                        + DatabaseHelper.COLUMN_HISTORY_TASK_ID + " = ? AND "
                        + DatabaseHelper.COLUMN_HISTORY_CHANGED_AT + " < ? ORDER BY "
                        + DatabaseHelper.COLUMN_HISTORY_CHANGED_AT + " DESC, "
                        + DatabaseHelper.COLUMN_HISTORY_ID + " DESC LIMIT 1",
                new String[]{String.valueOf(taskId), utcExclusive});
        try {
            return cursor.moveToFirst() ? cursor.getInt(0) == 1 : null;
        } finally {
            cursor.close();
        }
    }

    /** Returns every recorded completion change, oldest first. */
    @NonNull
    public List<TaskStateChange> getStateHistory() {
        Cursor cursor = dbHelper.getReadableDatabase().rawQuery(
                "SELECT " + DatabaseHelper.COLUMN_HISTORY_TASK_ID + ", "
                        + DatabaseHelper.COLUMN_HISTORY_COMPLETED + ", "
                        + DatabaseHelper.COLUMN_HISTORY_CHANGED_AT + " FROM "
                        + DatabaseHelper.TABLE_TASK_STATE_HISTORY + " ORDER BY "
                        + DatabaseHelper.COLUMN_HISTORY_CHANGED_AT + " ASC, "
                        + DatabaseHelper.COLUMN_HISTORY_ID + " ASC", null);
        List<TaskStateChange> changes = new ArrayList<>();
        try {
            while (cursor.moveToNext()) {
                changes.add(new TaskStateChange(cursor.getInt(0), cursor.getInt(1) == 1,
                        cursor.getString(2)));
            }
        } finally {
            cursor.close();
        }
        return changes;
    }

    /**
     * Converts a database cursor to a Task object.
     */
    @NonNull
    private Task taskFromCursor(@NonNull Cursor cursor) {
        int id = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_TASK_ID));
        
        int parentIndex = cursor.getColumnIndex(DatabaseHelper.COLUMN_PARENT_ID);
        Integer parentId = parentIndex != -1 && !cursor.isNull(parentIndex) 
                ? cursor.getInt(parentIndex) : null;
        
        String title = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_TITLE));
        
        int notesIndex = cursor.getColumnIndex(DatabaseHelper.COLUMN_NOTES);
        String notes = notesIndex != -1 && !cursor.isNull(notesIndex) 
                ? cursor.getString(notesIndex) : null;
        
        boolean isLongTerm = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_IS_LONG_TERM)) == 1;
        
        int dueDateIndex = cursor.getColumnIndex(DatabaseHelper.COLUMN_DUE_DATE);
        String dueDate = dueDateIndex != -1 && !cursor.isNull(dueDateIndex) 
                ? cursor.getString(dueDateIndex) : null;
        
        boolean isCompleted = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_IS_COMPLETED)) == 1;
        
        String createdAt = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_CREATED_AT));
        String updatedAt = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_UPDATED_AT));
        String addedAt = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ADDED_AT));
        int completedAtIndex = cursor.getColumnIndex(DatabaseHelper.COLUMN_COMPLETED_AT);
        String completedAt = completedAtIndex >= 0 && !cursor.isNull(completedAtIndex)
                ? cursor.getString(completedAtIndex) : null;

        return new Task(id, parentId, title, notes, isLongTerm, dueDate, 
                       isCompleted, createdAt, updatedAt, addedAt, completedAt);
    }

    /**
     * Converts a database cursor to a list of tasks.
     */
    @NonNull
    private List<Task> tasksFromCursor(@NonNull Cursor cursor) {
        List<Task> tasks = new ArrayList<>();
        try {
            if (cursor.moveToFirst()) {
                do {
                    tasks.add(taskFromCursor(cursor));
                } while (cursor.moveToNext());
            }
        } finally {
            cursor.close();
        }
        return tasks;
    }
}
