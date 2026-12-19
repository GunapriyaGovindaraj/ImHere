package com.example.myfirstapp;

import android.content.ContentValues;
import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class DatabaseHelper extends SQLiteOpenHelper {
    private static final String DATABASE_NAME = "MedicineDB";
    private static final int DATABASE_VERSION = 130; // Force reset to clear errors

    public DatabaseHelper(Context context) {
        super(context, DATABASE_NAME, null, DATABASE_VERSION);
    }

    @Override
    public void onCreate(SQLiteDatabase db) {
        // ID:0, NAME:1, PURPOSE:2, NOTES:3, INTAKER:4, TIME_LIST:5, DATE:6, DOSAGE:7, FREQUENCY:8, SELECTED_DAYS:9, TONE:10, FOOD_TIMING:11, IMAGE_URI:12, ENABLED:13, STATUS:14, TIMES_PER_DAY:15
        db.execSQL("CREATE TABLE IF NOT EXISTS medicines (" +
                "ID INTEGER PRIMARY KEY AUTOINCREMENT, " +
                "NAME TEXT, PURPOSE TEXT, NOTES TEXT, INTAKER TEXT, " +
                "TIME_LIST TEXT, DATE TEXT, DOSAGE TEXT, FREQUENCY TEXT, " +
                "SELECTED_DAYS TEXT, TONE TEXT, FOOD_TIMING TEXT, " +
                "IMAGE_URI TEXT, ENABLED INTEGER, STATUS TEXT, TIMES_PER_DAY INTEGER)");

        // Permanent History Table
        db.execSQL("CREATE TABLE IF NOT EXISTS history_table (" +
                "ID INTEGER PRIMARY KEY AUTOINCREMENT, MED_ID INTEGER, " +
                "NAME TEXT, TIME TEXT, DATE TEXT, DOSAGE TEXT, " +
                "STATUS TEXT, FOOD_TIMING TEXT, IMAGE_URI TEXT, " +
                "RESPONSE_TIME TEXT, PURPOSE TEXT, INTAKER TEXT)");
    }

    @Override
    public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
        db.execSQL("DROP TABLE IF EXISTS medicines");
        db.execSQL("DROP TABLE IF EXISTS history_table");
        onCreate(db);
    }

    public long insertMedicineWithId(String name, String purpose, String notes, String intaker, String timeList, String date, String dosage, String freq, String selectedDays, String tone, String food, String image, int timesPerDay) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("NAME", name); cv.put("PURPOSE", purpose); cv.put("NOTES", notes); cv.put("INTAKER", intaker);
        cv.put("TIME_LIST", timeList); cv.put("DATE", date); cv.put("DOSAGE", dosage); cv.put("FREQUENCY", freq);
        cv.put("SELECTED_DAYS", selectedDays); cv.put("TONE", tone); cv.put("FOOD_TIMING", food); cv.put("IMAGE_URI", image);
        cv.put("ENABLED", 1); cv.put("STATUS", "Pending"); cv.put("TIMES_PER_DAY", timesPerDay);
        long id = db.insert("medicines", null, cv);
        if (id != -1) initializeHistoryForToday((int) id);
        return id;
    }

    public void initializeHistoryForToday(int medId) {
        SQLiteDatabase db = this.getWritableDatabase();
        Cursor c = getMedicineById(medId);
        if (c != null && c.moveToFirst()) {
            String name = c.getString(c.getColumnIndexOrThrow("NAME"));
            String timeList = c.getString(c.getColumnIndexOrThrow("TIME_LIST"));
            String dosage = c.getString(c.getColumnIndexOrThrow("DOSAGE"));
            String food = c.getString(c.getColumnIndexOrThrow("FOOD_TIMING"));
            String image = c.getString(c.getColumnIndexOrThrow("IMAGE_URI"));
            String purpose = c.getString(c.getColumnIndexOrThrow("PURPOSE"));
            String intaker = c.getString(c.getColumnIndexOrThrow("INTAKER"));
            String today = new SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(new Date());

            if (timeList != null) {
                String[] times = timeList.split(",");
                for (String time : times) {
                    time = time.trim();
                    Cursor check = db.rawQuery("SELECT * FROM history_table WHERE MED_ID=? AND DATE=? AND TIME=?", new String[]{String.valueOf(medId), today, time});
                    if (check != null && check.getCount() == 0) {
                        ContentValues cv = new ContentValues();
                        cv.put("MED_ID", medId); cv.put("NAME", name); cv.put("TIME", time);
                        cv.put("DATE", today); cv.put("DOSAGE", dosage); cv.put("STATUS", "Pending");
                        cv.put("FOOD_TIMING", food); cv.put("IMAGE_URI", image);
                        cv.put("PURPOSE", purpose); cv.put("INTAKER", intaker);
                        db.insert("history_table", null, cv);
                    }
                    if (check != null) check.close();
                }
            }
            c.close();
        }
    }

    public void updateMedicine(int id, String name, String purpose, String notes, String intaker, String timeList, String date, String dosage, String freq, String selectedDays, String tone, String food, String image, int timesPerDay) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("NAME", name); cv.put("PURPOSE", purpose); cv.put("NOTES", notes); cv.put("INTAKER", intaker);
        cv.put("TIME_LIST", timeList); cv.put("DATE", date); cv.put("DOSAGE", dosage); cv.put("FREQUENCY", freq);
        cv.put("SELECTED_DAYS", selectedDays); cv.put("TONE", tone); cv.put("FOOD_TIMING", food); cv.put("IMAGE_URI", image);
        cv.put("TIMES_PER_DAY", timesPerDay);
        db.update("medicines", cv, "ID=?", new String[]{String.valueOf(id)});
        initializeHistoryForToday(id);
    }

    public void updateMedicineDashboardStatus(int id, String status) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("STATUS", status);
        db.update("medicines", cv, "ID=?", new String[]{String.valueOf(id)});
    }

    public void updateMedicineEnabledStatus(int id, int isEnabled) {
        SQLiteDatabase db = this.getWritableDatabase();
        ContentValues cv = new ContentValues();
        cv.put("ENABLED", isEnabled);
        db.update("medicines", cv, "ID = ?", new String[]{String.valueOf(id)});
        if (isEnabled == 1) initializeHistoryForToday(id);
    }

    public void logOrUpdateHistory(int medId, String name, String scheduledTime, String dosage, String status, String food, String image, String responseTime, String purpose, String intaker) {
        SQLiteDatabase db = this.getWritableDatabase();
        String today = new SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(new Date());

        ContentValues cv = new ContentValues();
        cv.put("STATUS", status);
        cv.put("RESPONSE_TIME", responseTime);
        cv.put("NAME", name);
        cv.put("DOSAGE", dosage);
        cv.put("FOOD_TIMING", food);
        cv.put("IMAGE_URI", image);
        cv.put("PURPOSE", purpose);
        cv.put("INTAKER", intaker);

        db.update("history_table", cv, "MED_ID=? AND DATE=? AND TIME=?", new String[]{String.valueOf(medId), today, scheduledTime.trim()});
    }

    public Cursor getTodaysMedicines(String todayDate, String todayDay) {
        SQLiteDatabase db = this.getReadableDatabase();
        String query = "SELECT * FROM medicines WHERE ENABLED = 1 AND (" +
                "(DATE = ?) OR " +
                "(FREQUENCY = 'Daily' AND DATE <= ?) OR " +
                "(FREQUENCY = 'Weekly' AND SELECTED_DAYS LIKE ? AND DATE <= ?)" +
                ")";
        return db.rawQuery(query, new String[]{todayDate, todayDate, "%" + todayDay + "%", todayDate});
    }

    public Cursor getDoseStatusForMain(int medId, String date, String time) {
        return getReadableDatabase().rawQuery("SELECT STATUS FROM history_table WHERE MED_ID=? AND DATE=? AND TIME=?", new String[]{String.valueOf(medId), date, time.trim()});
    }

    public Cursor getFilteredHistory(String type, String today, String yesterday) {
        SQLiteDatabase db = this.getReadableDatabase();
        String baseQuery = "SELECT MED_ID, DATE, NAME, DOSAGE, FOOD_TIMING, IMAGE_URI, PURPOSE, INTAKER FROM history_table ";
        String orderBy = " ORDER BY DATE DESC, NAME ASC";
        if (type.equals("TODAY")) return db.rawQuery(baseQuery + " WHERE DATE = ? GROUP BY MED_ID, DATE " + orderBy, new String[]{today});
        if (type.equals("YESTERDAY")) return db.rawQuery(baseQuery + " WHERE DATE = ? GROUP BY MED_ID, DATE " + orderBy, new String[]{yesterday});
        return db.rawQuery(baseQuery + " GROUP BY MED_ID, DATE " + orderBy, null);
    }

    public Cursor getMedicineById(int id) {
        return getReadableDatabase().rawQuery("SELECT * FROM medicines WHERE ID = ?", new String[]{String.valueOf(id)});
    }

    public Cursor getAllAlarms() {
        return getReadableDatabase().rawQuery("SELECT * FROM medicines ORDER BY ID DESC", null);
    }

    public void resetAllStatuses() {
        SQLiteDatabase db = this.getWritableDatabase();
        String yesterday = new SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(new Date(System.currentTimeMillis() - 86400000));
        ContentValues missedCV = new ContentValues();
        missedCV.put("STATUS", "Missed");
        db.update("history_table", missedCV, "DATE=? AND STATUS='Pending'", new String[]{yesterday});

        ContentValues cv = new ContentValues();
        cv.put("STATUS", "Pending");
        db.update("medicines", cv, null, null);
        
        Cursor cursor = getAllAlarms();
        if (cursor != null) {
            while (cursor.moveToNext()) {
                if (cursor.getInt(cursor.getColumnIndexOrThrow("ENABLED")) == 1) {
                    initializeHistoryForToday(cursor.getInt(cursor.getColumnIndexOrThrow("ID")));
                }
            }
            cursor.close();
        }
    }

    public boolean isMedicineMissed(int medId) {
        SQLiteDatabase db = this.getReadableDatabase();
        Cursor cursor = db.rawQuery("SELECT STATUS, ENABLED FROM medicines WHERE ID = ?", new String[]{String.valueOf(medId)});
        boolean missed = false;
        if (cursor != null && cursor.moveToFirst()) {
            missed = "Pending".equalsIgnoreCase(cursor.getString(0)) && cursor.getInt(1) == 1;
            cursor.close();
        }
        return missed;
    }

    public boolean isDoseSlotPending(int medId, String time) {
        SQLiteDatabase db = this.getReadableDatabase();
        String today = new SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(new Date());
        Cursor cursor = db.rawQuery("SELECT STATUS FROM history_table WHERE MED_ID = ? AND DATE = ? AND TIME = ?", 
                new String[]{String.valueOf(medId), today, time.trim()});
        boolean isPending = false;
        if (cursor != null && cursor.moveToFirst()) {
            isPending = "Pending".equalsIgnoreCase(cursor.getString(0));
            cursor.close();
        }
        return isPending;
    }

    public void deleteMedicineRecord(int id) {
        SQLiteDatabase db = this.getWritableDatabase();
        db.delete("medicines", "ID=?", new String[]{String.valueOf(id)});
        db.delete("history_table", "MED_ID=?", new String[]{String.valueOf(id)});
    }
}
