package com.example.myfirstapp;

import android.app.KeyguardManager;
import android.app.NotificationManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import java.io.InputStream;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class AlarmDisplayActivity extends AppCompatActivity {

    private MediaPlayer mediaPlayer;
    private int medId;
    private String medName, medDose, medTime, ringtoneUri, foodTiming, imageUri, medNotes;
    private DatabaseHelper dbHelper;
    
    private TextView tvRealTimeClock, tvRingingDuration;
    private Handler timeHandler = new Handler(Looper.getMainLooper());
    private Runnable timeRunnable;
    private long startTimeMillis;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        // --- LOCK SCREEN FLAGS ---
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true);
            setTurnScreenOn(true);
            KeyguardManager km = (KeyguardManager) getSystemService(Context.KEYGUARD_SERVICE);
            if (km != null) km.requestDismissKeyguard(this, null);
        } else {
            getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON |
                    WindowManager.LayoutParams.FLAG_DISMISS_KEYGUARD |
                    WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED |
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON);
        }

        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alarm_display);

        dbHelper = new DatabaseHelper(this);

        // 1. Get Data from Intent
        medId = getIntent().getIntExtra("medId", -1);
        medName = getIntent().getStringExtra("medName");
        medDose = getIntent().getStringExtra("medDose");
        medTime = getIntent().getStringExtra("medTime");
        ringtoneUri = getIntent().getStringExtra("ringtoneUri");
        foodTiming = getIntent().getStringExtra("foodTiming");
        imageUri = getIntent().getStringExtra("imageUri");
        medNotes = getIntent().getStringExtra("medNotes");
        startTimeMillis = getIntent().getLongExtra("startTime", System.currentTimeMillis());

        // 2. Initialize UI
        tvRealTimeClock = findViewById(R.id.tv_real_time_clock);
        tvRingingDuration = findViewById(R.id.tv_ringing_duration);
        TextView tvRealDate = findViewById(R.id.tv_real_date);
        TextView tvName = findViewById(R.id.tv_alarm_name);
        TextView tvMedList = findViewById(R.id.tv_med_list_content);
        TextView tvNotesDisplay = findViewById(R.id.tv_alarm_notes);
        ImageView ivMed = findViewById(R.id.iv_alarm_image);
        Button btnTaken = findViewById(R.id.btn_alarm_taken);
        Button btnSnooze = findViewById(R.id.btn_alarm_snooze);

        // Start Live Clock
        startLiveClock(tvRealDate);

        tvName.setText(medName != null ? medName : "Medicine Reminder");
        
        StringBuilder detailsBuilder = new StringBuilder();
        detailsBuilder.append("Dosage: ").append(medDose != null ? medDose : "N/A");
        detailsBuilder.append("\nTime: ").append(medTime != null ? medTime : "N/A");
        if (foodTiming != null) detailsBuilder.append("\nInstruction: ").append(foodTiming);
        tvMedList.setText(detailsBuilder.toString());

        if (medNotes != null && !medNotes.trim().isEmpty()) {
            tvNotesDisplay.setVisibility(android.view.View.VISIBLE);
            tvNotesDisplay.setText("Notes: " + medNotes);
        }

        // Load Image
        if (imageUri != null && !imageUri.isEmpty()) {
            try {
                Uri uri = Uri.parse(imageUri);
                InputStream is = getContentResolver().openInputStream(uri);
                Bitmap bitmap = BitmapFactory.decodeStream(is);
                if (bitmap != null) {
                    ivMed.setImageBitmap(bitmap);
                } else {
                    ivMed.setImageResource(R.drawable.pill);
                }
            } catch (Exception e) {
                Log.e("AlarmDisplay", "Image load failed", e);
                ivMed.setImageResource(R.drawable.pill);
            }
        } else {
            ivMed.setImageResource(R.drawable.pill);
        }

        // 3. Start Alarm Sound
        startAlarmSound();

        // 4. Button Actions
        btnTaken.setOnClickListener(v -> handleTaken());
        btnSnooze.setOnClickListener(v -> handleSnooze());

        // 5. Handle Back Press
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                handleSnooze();
            }
        });
    }

    private void startLiveClock(TextView tvDate) {
        SimpleDateFormat dateSdf = new SimpleDateFormat("EEEE, MMM dd, yyyy", Locale.getDefault());
        tvDate.setText(dateSdf.format(new Date()));

        timeRunnable = new Runnable() {
            @Override
            public void run() {
                long now = System.currentTimeMillis();
                SimpleDateFormat timeSdf = new SimpleDateFormat("hh:mm:ss aa", Locale.getDefault());
                tvRealTimeClock.setText(timeSdf.format(new Date(now)));

                long diff = now - startTimeMillis;
                long seconds = (diff / 1000) % 60;
                long minutes = (diff / (1000 * 60)) % 60;
                tvRingingDuration.setText(String.format(Locale.getDefault(), "Ringing for: %02d:%02d", minutes, seconds));

                timeHandler.postDelayed(this, 1000);
            }
        };
        timeHandler.post(timeRunnable);
    }

    private void startAlarmSound() {
        try {
            Uri alert = (ringtoneUri != null) ? Uri.parse(ringtoneUri) :
                    android.media.RingtoneManager.getDefaultUri(android.media.RingtoneManager.TYPE_ALARM);

            mediaPlayer = new MediaPlayer();
            mediaPlayer.setDataSource(this, alert);

            AudioAttributes aa = new AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build();

            mediaPlayer.setAudioAttributes(aa);
            mediaPlayer.setLooping(true);
            mediaPlayer.prepare();
            mediaPlayer.start();
        } catch (Exception e) {
            Log.e("AlarmDisplay", "Error playing sound", e);
        }
    }

    private void stopAlarm() {
        if (timeHandler != null && timeRunnable != null) {
            timeHandler.removeCallbacks(timeRunnable);
        }
        if (mediaPlayer != null) {
            try {
                if (mediaPlayer.isPlaying()) mediaPlayer.stop();
                mediaPlayer.release();
            } catch (Exception ignored) {}
            mediaPlayer = null;
        }
        NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
        if (nm != null) {
            nm.cancel(medId);
        }
    }

    private void handleTaken() {
        stopAlarm();
        dbHelper.updateMedicineDashboardStatus(medId, "Taken");
        String responseTime = new SimpleDateFormat("hh:mm:ss aa", Locale.getDefault()).format(new Date());
        
        android.database.Cursor c = dbHelper.getMedicineById(medId);
        if (c != null && c.moveToFirst()) {
            dbHelper.logOrUpdateHistory(
                medId, 
                c.getString(c.getColumnIndexOrThrow("NAME")),
                medTime,
                c.getString(c.getColumnIndexOrThrow("DOSAGE")),
                "Taken",
                c.getString(c.getColumnIndexOrThrow("FOOD_TIMING")),
                c.getString(c.getColumnIndexOrThrow("IMAGE_URI")),
                responseTime,
                c.getString(c.getColumnIndexOrThrow("PURPOSE")),
                c.getString(c.getColumnIndexOrThrow("INTAKER"))
            );
            c.close();
        }
        Toast.makeText(this, "Medicine marked as Taken", Toast.LENGTH_SHORT).show();
        finish();
    }

    private void handleSnooze() {
        stopAlarm();
        long snoozeTime = System.currentTimeMillis() + 300000; // 5 mins
        
        // requestCode: medId * 100 + hash of time
        int requestCode = medId * 100 + (medTime != null ? Math.abs(medTime.hashCode() % 100) : 0);
        
        AlarmReceiver.scheduleAlarm(
                this, medId, requestCode, medName, medDose, medTime,
                snoozeTime, false, ringtoneUri, foodTiming, imageUri, medNotes
        );
        
        String responseTime = new SimpleDateFormat("hh:mm:ss aa", Locale.getDefault()).format(new Date());
        android.database.Cursor c = dbHelper.getMedicineById(medId);
        if (c != null && c.moveToFirst()) {
            dbHelper.logOrUpdateHistory(
                medId, 
                c.getString(c.getColumnIndexOrThrow("NAME")),
                medTime,
                c.getString(c.getColumnIndexOrThrow("DOSAGE")),
                "Snoozed",
                c.getString(c.getColumnIndexOrThrow("FOOD_TIMING")),
                c.getString(c.getColumnIndexOrThrow("IMAGE_URI")),
                responseTime,
                c.getString(c.getColumnIndexOrThrow("PURPOSE")),
                c.getString(c.getColumnIndexOrThrow("INTAKER"))
            );
            c.close();
        }
        Toast.makeText(this, "Snoozed for 5 minutes", Toast.LENGTH_SHORT).show();
        finish();
    }

    @Override
    protected void onDestroy() {
        stopAlarm();
        super.onDestroy();
    }
}
