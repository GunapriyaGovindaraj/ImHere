package com.example.myfirstapp;

import android.app.*;
import android.content.*;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.util.Log;
import androidx.core.app.NotificationCompat;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class AlarmReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int medId = intent.getIntExtra("medId", -1);
        String name = intent.getStringExtra("medName");
        String dose = intent.getStringExtra("medDose");
        String time = intent.getStringExtra("medTime");
        String tone = intent.getStringExtra("ringtoneUri");
        String food = intent.getStringExtra("foodTiming");
        String image = intent.getStringExtra("imageUri");
        String notes = intent.getStringExtra("medNotes");

        Log.d("AlarmReceiver", "Alarm triggered for: " + name + " at " + time);

        // 1. Wake up the screen
        PowerManager pm = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (pm != null) {
            PowerManager.WakeLock wakeLock = pm.newWakeLock(
                    PowerManager.FULL_WAKE_LOCK | PowerManager.ACQUIRE_CAUSES_WAKEUP | PowerManager.ON_AFTER_RELEASE,
                    "MedicineApp:AlarmWakeLock"
            );
            wakeLock.acquire(15000);
        }

        // 2. Prepare the Intent for the Display Activity
        Intent displayIntent = new Intent(context, AlarmDisplayActivity.class);
        displayIntent.putExtra("medId", medId);
        displayIntent.putExtra("medName", name);
        displayIntent.putExtra("medDose", dose);
        displayIntent.putExtra("medTime", time);
        displayIntent.putExtra("medNotes", notes);
        displayIntent.putExtra("ringtoneUri", tone);
        displayIntent.putExtra("foodTiming", food);
        displayIntent.putExtra("imageUri", image);
        displayIntent.putExtra("startTime", System.currentTimeMillis());
        
        displayIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | 
                             Intent.FLAG_ACTIVITY_CLEAR_TOP | 
                             Intent.FLAG_ACTIVITY_SINGLE_TOP |
                             Intent.FLAG_GRANT_READ_URI_PERMISSION);

        // 3. Show Notification
        showInsistentNotification(context, medId, name, dose, food, displayIntent, tone, image);

        // 4. Auto-reschedule for the next occurrence
        rescheduleNextOccurrence(context, medId, time);
    }

    private void showInsistentNotification(Context context, int medId, String name, String dose, String food, Intent fullScreenIntent, String toneUriStr, String imageUriStr) {
        String channelId = "medicine_alarms_urgent";
        NotificationManager nm = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);

        PendingIntent pi = PendingIntent.getActivity(context, medId, fullScreenIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Uri soundUri = (toneUriStr != null) ? Uri.parse(toneUriStr) : RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM);

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel(channelId, "Urgent Medicine Reminders", NotificationManager.IMPORTANCE_HIGH);
            channel.setLockscreenVisibility(Notification.VISIBILITY_PUBLIC);
            AudioAttributes aa = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();
            channel.setSound(soundUri, aa);
            nm.createNotificationChannel(channel);
        }

        String contentText = "Take " + name + " - " + dose + (food != null ? " (" + food + ")" : "");

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, channelId)
                .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
                .setContentTitle("Medicine Reminder")
                .setContentText(contentText)
                .setPriority(NotificationCompat.PRIORITY_MAX)
                .setCategory(NotificationCompat.CATEGORY_ALARM)
                .setFullScreenIntent(pi, true)
                .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
                .setSound(soundUri)
                .setOngoing(true);

        if (imageUriStr != null) {
            try {
                Uri uri = Uri.parse(imageUriStr);
                InputStream is = context.getContentResolver().openInputStream(uri);
                Bitmap bitmap = BitmapFactory.decodeStream(is);
                if (bitmap != null) {
                    builder.setLargeIcon(bitmap);
                    builder.setStyle(new NotificationCompat.BigPictureStyle()
                            .bigPicture(bitmap)
                            .bigLargeIcon((Bitmap) null)
                            .setSummaryText(contentText));
                }
            } catch (Exception e) {
                Log.e("AlarmReceiver", "Failed to load notification image", e);
            }
        }

        Notification n = builder.build();
        n.flags |= Notification.FLAG_INSISTENT;
        nm.notify(medId, n);
    }

    private void rescheduleNextOccurrence(Context context, int medId, String triggeredTime) {
        DatabaseHelper db = new DatabaseHelper(context);
        Cursor c = db.getMedicineById(medId);
        if (c != null && c.moveToFirst()) {
            String freq = c.getString(c.getColumnIndexOrThrow("FREQUENCY"));
            String days = c.getString(c.getColumnIndexOrThrow("SELECTED_DAYS"));
            String name = c.getString(c.getColumnIndexOrThrow("NAME"));
            String dose = c.getString(c.getColumnIndexOrThrow("DOSAGE"));
            String tone = c.getString(c.getColumnIndexOrThrow("TONE"));
            String food = c.getString(c.getColumnIndexOrThrow("FOOD_TIMING"));
            String image = c.getString(c.getColumnIndexOrThrow("IMAGE_URI"));
            String notes = c.getString(c.getColumnIndexOrThrow("NOTES"));
            c.close();

            Calendar next = Calendar.getInstance();
            try {
                SimpleDateFormat sdf = new SimpleDateFormat("hh:mm aa", Locale.getDefault());
                java.util.Date parsedTime = sdf.parse(triggeredTime);
                if (parsedTime != null) {
                    Calendar timePart = Calendar.getInstance();
                    timePart.setTime(parsedTime);
                    
                    next.set(Calendar.HOUR_OF_DAY, timePart.get(Calendar.HOUR_OF_DAY));
                    next.set(Calendar.MINUTE, timePart.get(Calendar.MINUTE));
                    next.set(Calendar.SECOND, 0);
                    next.set(Calendar.MILLISECOND, 0);

                    if ("Daily".equalsIgnoreCase(freq)) {
                        next.add(Calendar.DAY_OF_YEAR, 1);
                    } else if ("Weekly".equalsIgnoreCase(freq)) {
                        for (int i = 0; i < 7; i++) {
                            next.add(Calendar.DAY_OF_YEAR, 1);
                            String dayName = new SimpleDateFormat("EEEE", Locale.getDefault()).format(next.getTime());
                            if (days != null && days.contains(dayName)) break;
                        }
                    } else {
                        return; 
                    }

                    int requestCode = medId * 100 + Math.abs(triggeredTime.hashCode() % 100);
                    // Reschedule Primary Alarm
                    scheduleAlarm(context, medId, requestCode, name, dose, triggeredTime, next.getTimeInMillis(), false, tone, food, image, notes);
                    // Reschedule Missed Check Alarm (5 minutes after primary)
                    scheduleAlarm(context, medId, requestCode, name, dose, triggeredTime, next.getTimeInMillis() + 300000, true, tone, food, image, notes);
                }
            } catch (Exception e) {
                Log.e("AlarmReceiver", "Reschedule failed", e);
            }
        }
    }

    public static void scheduleAlarm(Context context, int medId, int requestCode, String name, String dose, String time, long triggerTime, boolean isReminder, String tone, String food, String image, String notes) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        Intent intent = new Intent(context, isReminder ? MissedMedicineReceiver.class : AlarmReceiver.class);
        intent.putExtra("medId", medId);
        intent.putExtra("medName", name);
        intent.putExtra("medDose", dose);
        intent.putExtra("medTime", time);
        intent.putExtra("ringtoneUri", tone);
        intent.putExtra("foodTiming", food);
        intent.putExtra("imageUri", image);
        intent.putExtra("medNotes", notes);

        int finalRequestCode = isReminder ? requestCode + 10000 : requestCode;
        
        PendingIntent pi = PendingIntent.getBroadcast(context, finalRequestCode, intent, 
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        if (am != null) {
            try {
                if (!isReminder && Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                    AlarmManager.AlarmClockInfo info = new AlarmManager.AlarmClockInfo(triggerTime, pi);
                    am.setAlarmClock(info, pi);
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                    am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerTime, pi);
                } else {
                    am.setExact(AlarmManager.RTC_WAKEUP, triggerTime, pi);
                }
            } catch (SecurityException e) {
                am.set(AlarmManager.RTC_WAKEUP, triggerTime, pi);
            }
        }
    }
}
