package com.example.myfirstapp;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Build;
import android.os.IBinder;
import androidx.core.app.NotificationCompat;

public class ShakeService extends Service implements SensorEventListener {

    private SensorManager mSensorManager;
    private float mAccel;
    private float mAccelCurrent;
    private float mAccelLast;
    private int shakeCount = 0;
    private long lastShakeTime = 0;
    private static final int SHAKE_THRESHOLD = 12;
    private static final int MIN_TIME_BETWEEN_SHAKES = 400; // ms
    private static final int SHAKE_WINDOW = 2000; // ms to complete 3 shakes

    public static boolean isCountdownActive = false;

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        createNotificationChannel();
        Notification notification = new NotificationCompat.Builder(this, "shake_service")
                .setContentTitle("Safety Mode Active")
                .setContentText("Monitoring for emergency shakes")
                .setSmallIcon(R.drawable.medicine)
                .setPriority(NotificationCompat.PRIORITY_LOW)
                .setOngoing(true)
                .build();

        startForeground(1, notification);

        mSensorManager = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        Sensor accelerometer = mSensorManager.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        if (accelerometer != null) {
            mSensorManager.registerListener(this, accelerometer, SensorManager.SENSOR_DELAY_UI);
        }

        mAccelCurrent = SensorManager.GRAVITY_EARTH;
        mAccelLast = SensorManager.GRAVITY_EARTH;
        mAccel = 0.00f;

        return START_STICKY;
    }

    @Override
    public void onSensorChanged(SensorEvent event) {
        if (isCountdownActive) return; // Don't detect shakes if countdown is already running

        float x = event.values[0];
        float y = event.values[1];
        float z = event.values[2];
        mAccelLast = mAccelCurrent;
        mAccelCurrent = (float) Math.sqrt((double) (x * x + y * y + z * z));
        float delta = mAccelCurrent - mAccelLast;
        mAccel = mAccel * 0.9f + delta;

        if (mAccel > SHAKE_THRESHOLD) {
            long now = System.currentTimeMillis();
            
            // Ignore shakes that are too close together (likely the same movement)
            if (now - lastShakeTime < MIN_TIME_BETWEEN_SHAKES) {
                return;
            }

            // Check if this shake is within the window of the previous one
            if (now - lastShakeTime < SHAKE_WINDOW) {
                shakeCount++;
            } else {
                shakeCount = 1;
            }
            lastShakeTime = now;

            if (shakeCount >= 3) {
                shakeCount = 0;
                isCountdownActive = true; // Block further triggers
                Intent i = new Intent(this, ShakeCountdownActivity.class);
                i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(i);
            }
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel channel = new NotificationChannel("shake_service",
                    "Shake Detection", NotificationManager.IMPORTANCE_LOW);
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) manager.createNotificationChannel(channel);
        }
    }

    @Override public void onAccuracyChanged(Sensor sensor, int accuracy) {}
    @Override public IBinder onBind(Intent intent) { return null; }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (mSensorManager != null) mSensorManager.unregisterListener(this);
    }
}