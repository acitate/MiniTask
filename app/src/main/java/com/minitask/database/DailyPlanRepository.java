package com.minitask.database;

import android.content.ContentValues;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.minitask.models.DailyPlanItem;

import java.util.ArrayList;
import java.util.List;

/**
 * Repository for daily plan item persistence operations.
 * Handles all database operations related to task assignments to specific dates.
 */
public class DailyPlanRepository {
    
    private final DatabaseHelper dbHelper;

    public DailyPlanRepository(DatabaseHelper dbHelper) {
        this.dbHelper = dbHelper;
    }

    /** Runs a related daily-plan operation atomically using this repository's database. */
    public void runInTransaction(@NonNull Runnable operation) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            operation.run();
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Creates a new daily plan item (assigns a task to a specific date).
     * 
     * @param taskId Task ID to assign
     * @param planDate Date in ISO 8601 format (YYYY-MM-DD)
     * @return The created daily plan item
     */
    public DailyPlanItem createDailyPlanItem(int taskId, @NonNull String planDate) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        
        // Get the next position for this date
        Cursor cursor = db.rawQuery(
                "SELECT COALESCE(MAX(" + DatabaseHelper.COLUMN_POSITION + ") + 1, 0) AS next_position " +
                "FROM " + DatabaseHelper.TABLE_DAILY_PLAN_ITEMS + " " +
                "WHERE " + DatabaseHelper.COLUMN_PLAN_DATE + " = ?",
                new String[]{planDate}
        );

        int position;
        try {
            if (cursor.moveToFirst()) {
                position = cursor.getInt(cursor.getColumnIndexOrThrow("next_position"));
            } else {
                position = 0;
            }
        } finally {
            cursor.close();
        }

        ContentValues values = new ContentValues();
        values.put(DatabaseHelper.COLUMN_DAILY_TASK_ID, taskId);
        values.put(DatabaseHelper.COLUMN_PLAN_DATE, planDate);
        values.put(DatabaseHelper.COLUMN_POSITION, position);

        long itemId = db.insert(DatabaseHelper.TABLE_DAILY_PLAN_ITEMS, null, values);
        if (itemId == -1) {
            throw new RuntimeException("Failed to create daily plan item");
        }

        return getDailyPlanItemById((int) itemId);
    }

    /**
     * Retrieves a daily plan item by its ID.
     * 
     * @param itemId Item ID
     * @return DailyPlanItem or null if not found
     */
    @Nullable
    public DailyPlanItem getDailyPlanItemById(int itemId) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_DAILY_PLAN_ITEMS,
                null,
                DatabaseHelper.COLUMN_ITEM_ID + " = ?",
                new String[]{String.valueOf(itemId)},
                null,
                null,
                null
        );

        try {
            if (cursor.moveToFirst()) {
                return dailyPlanItemFromCursor(cursor);
            }
            return null;
        } finally {
            cursor.close();
        }
    }

    /**
     * Retrieves all daily plan items for a specific date.
     * 
     * @param planDate Date in ISO 8601 format (YYYY-MM-DD)
     * @return List of daily plan items ordered by position
     */
    public List<DailyPlanItem> getDailyPlanItemsForDate(@NonNull String planDate) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_DAILY_PLAN_ITEMS,
                null,
                DatabaseHelper.COLUMN_PLAN_DATE + " = ?",
                new String[]{planDate},
                null,
                null,
                DatabaseHelper.COLUMN_POSITION + " ASC, " + DatabaseHelper.COLUMN_ITEM_ID + " ASC"
        );

        return dailyPlanItemsFromCursor(cursor);
    }

    /** Retrieves plan items dated within {@code [fromDate, toDate]}, ordered by date then position. */
    @NonNull
    public List<DailyPlanItem> getDailyPlanItemsBetween(@NonNull String fromDate,
                                                        @NonNull String toDate) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_DAILY_PLAN_ITEMS,
                null,
                DatabaseHelper.COLUMN_PLAN_DATE + " >= ? AND " + DatabaseHelper.COLUMN_PLAN_DATE + " <= ?",
                new String[]{fromDate, toDate},
                null,
                null,
                DatabaseHelper.COLUMN_PLAN_DATE + " ASC, " + DatabaseHelper.COLUMN_POSITION + " ASC, "
                        + DatabaseHelper.COLUMN_ITEM_ID + " ASC"
        );
        return dailyPlanItemsFromCursor(cursor);
    }

    /**
     * Removes a task from a specific daily plan.
     * 
     * @param taskId Task ID to remove
     * @param planDate Date in ISO 8601 format (YYYY-MM-DD)
     * @return true if removed successfully, false otherwise
     */
    public boolean removeTaskFromDate(int taskId, @NonNull String planDate) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        int rowsAffected = db.delete(
                DatabaseHelper.TABLE_DAILY_PLAN_ITEMS,
                DatabaseHelper.COLUMN_DAILY_TASK_ID + " = ? AND " + DatabaseHelper.COLUMN_PLAN_DATE + " = ?",
                new String[]{String.valueOf(taskId), planDate}
        );
        return rowsAffected > 0;
    }

    /**
     * Reorders daily plan items for a specific date.
     * 
     * @param planDate Date in ISO 8601 format (YYYY-MM-DD)
     * @param taskIds Ordered list of task IDs
     * @return true if successful, false otherwise
     */
    public boolean reorderDailyPlan(@NonNull String planDate, @NonNull List<Integer> taskIds) {
        SQLiteDatabase db = dbHelper.getWritableDatabase();
        db.beginTransaction();
        try {
            // Verify all tasks exist in the plan
            List<DailyPlanItem> existingItems = getDailyPlanItemsForDate(planDate);
            if (existingItems.size() != taskIds.size()) {
                return false;
            }

            // Check if task IDs match
            for (DailyPlanItem item : existingItems) {
                if (!taskIds.contains(item.getTaskId())) {
                    return false;
                }
            }

            // Update positions
            for (int i = 0; i < taskIds.size(); i++) {
                ContentValues values = new ContentValues();
                values.put(DatabaseHelper.COLUMN_POSITION, i);
                db.update(
                        DatabaseHelper.TABLE_DAILY_PLAN_ITEMS,
                        values,
                        DatabaseHelper.COLUMN_DAILY_TASK_ID + " = ? AND " + DatabaseHelper.COLUMN_PLAN_DATE + " = ?",
                        new String[]{String.valueOf(taskIds.get(i)), planDate}
                );
            }

            db.setTransactionSuccessful();
            return true;
        } finally {
            db.endTransaction();
        }
    }

    /**
     * Checks if a task is already assigned to a specific date.
     * 
     * @param taskId Task ID
     * @param planDate Date in ISO 8601 format (YYYY-MM-DD)
     * @return true if assigned, false otherwise
     */
    public boolean isTaskAssignedToDate(int taskId, @NonNull String planDate) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.query(
                DatabaseHelper.TABLE_DAILY_PLAN_ITEMS,
                new String[]{DatabaseHelper.COLUMN_ITEM_ID},
                DatabaseHelper.COLUMN_DAILY_TASK_ID + " = ? AND " + DatabaseHelper.COLUMN_PLAN_DATE + " = ?",
                new String[]{String.valueOf(taskId), planDate},
                null,
                null,
                null
        );

        try {
            return cursor.getCount() > 0;
        } finally {
            cursor.close();
        }
    }

    /**
     * Gets all dates that have daily plan items.
     * 
     * @return List of plan dates
     */
    public List<String> getAllPlanDates() {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor cursor = db.rawQuery(
                "SELECT DISTINCT " + DatabaseHelper.COLUMN_PLAN_DATE + " " +
                "FROM " + DatabaseHelper.TABLE_DAILY_PLAN_ITEMS + " " +
                "ORDER BY " + DatabaseHelper.COLUMN_PLAN_DATE,
                null
        );

        List<String> dates = new ArrayList<>();
        try {
            if (cursor.moveToFirst()) {
                do {
                    dates.add(cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PLAN_DATE)));
                } while (cursor.moveToNext());
            }
        } finally {
            cursor.close();
        }
        return dates;
    }

    /**
     * Converts a database cursor to a DailyPlanItem object.
     */
    @NonNull
    private DailyPlanItem dailyPlanItemFromCursor(@NonNull Cursor cursor) {
        int id = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_ITEM_ID));
        int taskId = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_DAILY_TASK_ID));
        String planDate = cursor.getString(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_PLAN_DATE));
        int position = cursor.getInt(cursor.getColumnIndexOrThrow(DatabaseHelper.COLUMN_POSITION));

        return new DailyPlanItem(id, taskId, planDate, position);
    }

    /**
     * Converts a database cursor to a list of daily plan items.
     */
    @NonNull
    private List<DailyPlanItem> dailyPlanItemsFromCursor(@NonNull Cursor cursor) {
        List<DailyPlanItem> items = new ArrayList<>();
        try {
            if (cursor.moveToFirst()) {
                do {
                    items.add(dailyPlanItemFromCursor(cursor));
                } while (cursor.moveToNext());
            }
        } finally {
            cursor.close();
        }
        return items;
    }
}
