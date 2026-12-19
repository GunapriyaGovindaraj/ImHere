package com.example.myfirstapp;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.database.Cursor;
import android.telephony.SmsManager;
import android.util.Log;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class MissedMedicineReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        int medId = intent.getIntExtra("medId", -1);
        String scheduledTime = intent.getStringExtra("medTime");
        DatabaseHelper dbHelper = new DatabaseHelper(context);

        // Check if the specific time slot for today is still 'Pending'
        if (dbHelper.isDoseSlotPending(medId, scheduledTime)) {
            Cursor cursor = dbHelper.getMedicineById(medId);
            if (cursor != null && cursor.moveToFirst()) {
                String name = cursor.getString(cursor.getColumnIndexOrThrow("NAME"));
                String dose = cursor.getString(cursor.getColumnIndexOrThrow("DOSAGE"));
                String food = cursor.getString(cursor.getColumnIndexOrThrow("FOOD_TIMING"));
                String image = cursor.getString(cursor.getColumnIndexOrThrow("IMAGE_URI"));
                String purpose = cursor.getString(cursor.getColumnIndexOrThrow("PURPOSE"));
                String intaker = cursor.getString(cursor.getColumnIndexOrThrow("INTAKER"));
                cursor.close();

                // 1. Update dashboard status to Missed
                dbHelper.updateMedicineDashboardStatus(medId, "Missed");

                // 2. Log to Permanent History Table
                String responseTime = new SimpleDateFormat("hh:mm:ss aa", Locale.getDefault()).format(new Date());
                dbHelper.logOrUpdateHistory(medId, name, scheduledTime, dose, "Missed", food, image, responseTime, purpose, intaker);

                // 3. Send SMS alerts to caregivers
                SharedPreferences pref = context.getSharedPreferences("UserData", Context.MODE_PRIVATE);
                String userName = pref.getString("name", "User");
                String contact1 = pref.getString("emergency1", "").trim();
                String contact2 = pref.getString("emergency2", "").trim();

                String message = "ALERT: " + userName + " did NOT respond to their medicine reminder: " +
                        name + " (" + dose + ") scheduled for " + scheduledTime + 
                        ". Please check on them.";

                if (!contact1.isEmpty()) sendSMS(contact1, message);
                if (!contact2.isEmpty()) sendSMS(contact2, message);
            }
        }
    }

    private void sendSMS(String phone, String msg) {
        try {
            SmsManager smsManager;
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                smsManager = SmsManager.getSmsManagerForSubscriptionId(SmsManager.getDefaultSmsSubscriptionId());
            } else {
                smsManager = SmsManager.getDefault();
            }
            
            if (smsManager != null) {
                java.util.ArrayList<String> parts = smsManager.divideMessage(msg);
                smsManager.sendMultipartTextMessage(phone, null, parts, null, null);
            }
        } catch (Exception e) {
            Log.e("MissedReceiver", "SMS Failed: " + e.getMessage());
        }
    }
}
