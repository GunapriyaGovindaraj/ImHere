package com.example.myfirstapp;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.os.Build;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * This receiver handles two main tasks:
 * 1. Restoring alarms after a phone reboot (ACTION_BOOT_COMPLETED).
 * 2. Performing a midnight reset to clear daily "Taken" statuses.
 */
public class DailyResetReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        DatabaseHelper dbHelper = new DatabaseHelper(context);

        // Check if the phone just finished booting up
        if (Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) {
            Log.d("DailyReset", "System Boot: Restoring all active alarms...");
            restoreAllAlarms(context, dbHelper);
            scheduleDailyReset(context); // Set the next midnight reset
        } else {
            // This block runs when our scheduled midnight alarm triggers
            Log.d("DailyReset", "Midnight Reset Triggered: Refreshing statuses for a new day.");

            // This resets the 'Taken' status in the medicine table
            // so they appear as 'Pending' for the new day.
            dbHelper.resetAllStatuses();

            // Re-schedule for the next midnight
            scheduleDailyReset(context);
        }
    }

    private void restoreAllAlarms(Context context, DatabaseHelper db) {
        Cursor cursor = db.getAllAlarms();
        if (cursor != null) {
            while (cursor.moveToNext()) {
                // Check if the alarm is actually toggled ON by the user
                int isEnabled = cursor.getInt(cursor.getColumnIndexOrThrow("ENABLED"));
                if (isEnabled == 1) {
                    int id = cursor.getInt(cursor.getColumnIndexOrThrow("ID"));
                    String name = cursor.getString(cursor.getColumnIndexOrThrow("NAME"));
                    String timeList = cursor.getString(cursor.getColumnIndexOrThrow("TIME_LIST"));
                    String dose = cursor.getString(cursor.getColumnIndexOrThrow("DOSAGE"));
                    String freq = cursor.getString(cursor.getColumnIndexOrThrow("FREQUENCY"));
                    String days = cursor.getString(cursor.getColumnIndexOrThrow("SELECTED_DAYS"));
                    String tone = cursor.getString(cursor.getColumnIndexOrThrow("TONE"));
                    String food = cursor.getString(cursor.getColumnIndexOrThrow("FOOD_TIMING"));
                    String image = cursor.getString(cursor.getColumnIndexOrThrow("IMAGE_URI"));
                    String notes = cursor.getString(cursor.getColumnIndexOrThrow("NOTES"));

                    if (timeList == null || timeList.isEmpty()) continue;

                    String[] times = timeList.split(",");
                    for (int i = 0; i < times.length; i++) {
                        String time = times[i];
                        try {
                            Calendar cal = Calendar.getInstance();
                            SimpleDateFormat timeSdf = new SimpleDateFormat("hh:mm aa", Locale.getDefault());
                            java.util.Date targetDate = timeSdf.parse(time);
                            if (targetDate == null) continue;

                            Calendar targetTime = Calendar.getInstance();
                            targetTime.setTime(targetDate);

                            cal.set(Calendar.HOUR_OF_DAY, targetTime.get(Calendar.HOUR_OF_DAY));
                            cal.set(Calendar.MINUTE, targetTime.get(Calendar.MINUTE));
                            cal.set(Calendar.SECOND, 0);
                            cal.set(Calendar.MILLISECOND, 0);

                            if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                                if ("Daily".equalsIgnoreCase(freq)) {
                                    cal.add(Calendar.DAY_OF_YEAR, 1);
                                } else if ("Weekly".equalsIgnoreCase(freq)) {
                                    for (int j = 0; j < 7; j++) {
                                        cal.add(Calendar.DAY_OF_YEAR, 1);
                                        String dName = new SimpleDateFormat("EEEE", Locale.getDefault()).format(cal.getTime());
                                        if (days != null && days.contains(dName)) break;
                                    }
                                }
                            }

                            // Generate a unique ID for each slot to prevent overwriting
                            int slotId = id * 100 + i; 

                            // FIXED: Correctly passing all 12 arguments to the AlarmReceiver
                            // Primary Alarm
                            AlarmReceiver.scheduleAlarm(context, id, slotId, name, dose, time, cal.getTimeInMillis(), false, tone, food, image, notes);

                            // Secondary Reminder Alarm (30 minutes later)
                            AlarmReceiver.scheduleAlarm(context, id, slotId, name, dose, time, cal.getTimeInMillis() + (30 * 60 * 1000), true, tone, food, image, notes);

                        } catch (Exception e) {
                            Log.e("DailyReset", "Error restoring alarm " + id + " slot " + i + ": " + e.getMessage());
                        }
                    }
                }
            }
            cursor.close();
        }
    }

    /**
     * Schedules this receiver to wake up at midnight (00:00:00)
     * every day to reset medicine statuses.
     */
    public static void scheduleDailyReset(Context context) {
        Intent intent = new Intent(context, DailyResetReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(context, 0, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Calendar c = Calendar.getInstance();

        // Target exactly 12:00:00 AM
        c.set(Calendar.HOUR_OF_DAY, 0);
        c.set(Calendar.MINUTE, 0);
        c.set(Calendar.SECOND, 0);
        c.set(Calendar.MILLISECOND, 0);

        // If it is currently past midnight, move the target to tomorrow midnight
        if (c.getTimeInMillis() <= System.currentTimeMillis()) {
            c.add(Calendar.DAY_OF_MONTH, 1);
        }

        if (am != null) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                // Ensure it wakes up the phone even in Doze mode
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
            } else {
                am.setExact(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), pi);
            }
        }
    }
}
