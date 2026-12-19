package com.example.myfirstapp;

import android.app.KeyguardManager;
import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;

public class ShakeCountdownActivity extends AppCompatActivity {

    private TextView tvTimer;
    private Button btnCancel;
    private CountDownTimer countDownTimer;
    private Vibrator vibrator;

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
        setContentView(R.layout.activity_shake_countdown);

        tvTimer = findViewById(R.id.tv_countdown);
        btnCancel = findViewById(R.id.btn_cancel_sos);

        vibrator = (Vibrator) getSystemService(Context.VIBRATOR_SERVICE);

        startEmergencyTimer();

        btnCancel.setOnClickListener(new View.OnClickListener() {
            @Override
            public void onClick(View v) {
                stopEverything();
                ShakeService.isCountdownActive = false; // Allow shakes again after cancel
                finish();
            }
        });
    }

    private void startEmergencyTimer() {
        countDownTimer = new CountDownTimer(10000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                int secondsRemaining = (int) (millisUntilFinished / 1000);
                tvTimer.setText(String.valueOf(secondsRemaining));
                pulseVibration();
            }

            @Override
            public void onFinish() {
                stopEverything();
                ShakeService.isCountdownActive = false;
                Intent sosIntent = new Intent(ShakeCountdownActivity.this, MainActivity.class);
                sosIntent.putExtra("trigger_sos", true);
                // Important: MainActivity also needs to show over lock screen
                sosIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                startActivity(sosIntent);
                finish();
            }
        }.start();
    }

    private void pulseVibration() {
        if (vibrator != null && vibrator.hasVibrator()) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE));
            } else {
                vibrator.vibrate(500);
            }
        }
    }

    private void stopEverything() {
        if (countDownTimer != null) {
            countDownTimer.cancel();
        }
        if (vibrator != null) {
            vibrator.cancel();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        stopEverything();
        ShakeService.isCountdownActive = false;
    }

    @Override
    public void onBackPressed() {
        // Prevent accidental closing via back button during emergency
    }
}