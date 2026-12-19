package com.example.myfirstapp;

import android.Manifest;
import android.app.AlarmManager;
import android.app.KeyguardManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.graphics.Color;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.telephony.SmsManager;
import android.util.Log;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.android.gms.common.api.ResolvableApiException;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.LocationSettingsRequest;
import com.google.android.gms.location.LocationSettingsResponse;
import com.google.android.gms.location.Priority;
import com.google.android.gms.location.SettingsClient;
import com.google.android.gms.tasks.CancellationTokenSource;
import com.google.android.gms.tasks.Task;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends AppCompatActivity {

    ImageView ivProfile, ivHistory, ivAddMedicine, ivAbout;
    Button btnEmergency;
    LinearLayout medicineContainer;
    DatabaseHelper dbHelper;
    FusedLocationProviderClient fusedLocationClient;
    SwitchCompat switchShake;

    private static final int PERMISSION_REQUEST_CODE = 200;
    private static final int GPS_REQUEST_CODE = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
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
        setContentView(R.layout.activity_main2);

        ivProfile = findViewById(R.id.iv1);
        ivHistory = findViewById(R.id.v2);
        ivAddMedicine = findViewById(R.id.v3);
        ivAbout = findViewById(R.id.iv_about);
        btnEmergency = findViewById(R.id.butn1);
        medicineContainer = findViewById(R.id.medicine_list_container);
        switchShake = findViewById(R.id.switch_shake);

        dbHelper = new DatabaseHelper(this);
        fusedLocationClient = LocationServices.getFusedLocationProviderClient(this);

        checkAndRequestPermissions();
        checkExactAlarmPermission();
        checkOverlayPermission();
        scheduleDailyReset();

        SharedPreferences pref = getSharedPreferences("AppSettings", MODE_PRIVATE);
        boolean isShakeEnabled = pref.getBoolean("shake_enabled", true);
        switchShake.setChecked(isShakeEnabled);
        if (isShakeEnabled) startShakeService();

        switchShake.setOnCheckedChangeListener((buttonView, isChecked) -> {
            getSharedPreferences("AppSettings", MODE_PRIVATE).edit().putBoolean("shake_enabled", isChecked).apply();
            if (isChecked) startShakeService();
            else stopShakeService();
            Toast.makeText(this, "Shake SOS " + (isChecked ? "Enabled" : "Disabled"), Toast.LENGTH_SHORT).show();
        });

        ivProfile.setOnClickListener(v -> startActivity(new Intent(this, UserSetupActivity.class)));
        ivAddMedicine.setOnClickListener(v -> startActivity(new Intent(this, AddMedicineActivity.class)));
        ivAbout.setOnClickListener(v -> startActivity(new Intent(this, AboutActivity.class)));

        ivHistory.setOnClickListener(v -> {
            PopupMenu popup = new PopupMenu(this, ivHistory);
            popup.getMenu().add("Alarm History");
            popup.getMenu().add("Medicine Intake History");
            popup.setOnMenuItemClickListener(item -> {
                if ("Alarm History".equals(item.getTitle())) startActivity(new Intent(this, AlarmHistoryActivity.class));
                else startActivity(new Intent(this, IntakeHistoryActivity.class));
                return true;
            });
            popup.show();
        });

        btnEmergency.setOnClickListener(v -> new AlertDialog.Builder(this)
                .setTitle("CONFIRM SOS")
                .setMessage("Send SOS and call ambulance?")
                .setPositiveButton("YES", (dialog, which) -> executeEmergencyProtocol())
                .setNegativeButton("NO", null).show());

        loadTodaysMedicines();

        if (getIntent().getBooleanExtra("trigger_sos", false)) executeEmergencyProtocol();
    }

    private void startShakeService() {
        Intent intent = new Intent(this, ShakeService.class);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) startForegroundService(intent);
        else startService(intent);
    }

    private void stopShakeService() { stopService(new Intent(this, ShakeService.class)); }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        if (intent.getBooleanExtra("trigger_sos", false)) executeEmergencyProtocol();
    }

    private void executeEmergencyProtocol() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS) != PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            checkAndRequestPermissions();
            return;
        }

        LocationRequest locationRequest = new LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 1000).build();
        LocationSettingsRequest.Builder builder = new LocationSettingsRequest.Builder().addLocationRequest(locationRequest);
        SettingsClient client = LocationServices.getSettingsClient(this);
        Task<LocationSettingsResponse> task = client.checkLocationSettings(builder.build());

        task.addOnSuccessListener(this, response -> startSOSFinalStep());
        task.addOnFailureListener(this, e -> {
            if (e instanceof ResolvableApiException) {
                try { ((ResolvableApiException) e).startResolutionForResult(this, GPS_REQUEST_CODE); }
                catch (Exception ignored) { startSOSFinalStep(); }
            } else { startSOSFinalStep(); }
        });
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == GPS_REQUEST_CODE) startSOSFinalStep();
    }

    private void startSOSFinalStep() {
        SharedPreferences pref = getSharedPreferences("UserData", MODE_PRIVATE);
        final String name = pref.getString("name", "User");
        final String age = pref.getString("age", "N/A");
        final String blood = pref.getString("blood_group", "N/A");
        final String homeAddress = pref.getString("address", "N/A");
        final String ambulance = pref.getString("ambulance", "").trim();
        final String e1 = pref.getString("emergency1", "").trim();
        final String e2 = pref.getString("emergency2", "").trim();

        if (ambulance.isEmpty()) {
            Toast.makeText(this, "Emergency number not set!", Toast.LENGTH_SHORT).show();
            return;
        }

        if (ActivityCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED) {
            fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, new CancellationTokenSource().getToken())
                    .addOnCompleteListener(this, task -> {
                        android.location.Location location = task.isSuccessful() ? task.getResult() : null;
                        sendSOSMessagesAndCall(location, name, age, blood, homeAddress, ambulance, e1, e2);
                    });
        } else {
            sendSOSMessagesAndCall(null, name, age, blood, homeAddress, ambulance, e1, e2);
        }
    }

    private void sendSOSMessagesAndCall(android.location.Location location, String name, String age, String blood, String homeAddress, String ambulance, String e1, String e2) {
        String mapsLink = (location != null) ? "http://maps.google.com/?q=" + location.getLatitude() + "," + location.getLongitude() : "Location unavailable";
        String sosMsg = "!! SOS EMERGENCY !!\nPatient: " + name + " (Age: " + age + ")\nBlood: " + blood + "\nAddress: " + homeAddress + "\nGPS: " + mapsLink;

        try {
            SmsManager sms = (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ? this.getSystemService(SmsManager.class) : SmsManager.getDefault();
            if (sms != null) {
                ArrayList<String> parts = sms.divideMessage(sosMsg);
                if (!ambulance.isEmpty()) sms.sendMultipartTextMessage(ambulance, null, parts, null, null);
                if (!e1.isEmpty()) sms.sendMultipartTextMessage(e1, null, parts, null, null);
                if (!e2.isEmpty()) sms.sendMultipartTextMessage(e2, null, parts, null, null);
                Toast.makeText(this, "SOS Messages Sent!", Toast.LENGTH_LONG).show();
            }
        } catch (Exception ex) { Log.e("SOS", "SMS Failed", ex); }

        try {
            Intent callIntent = new Intent(ContextCompat.checkSelfPermission(this, Manifest.permission.CALL_PHONE) == PackageManager.PERMISSION_GRANTED ? Intent.ACTION_CALL : Intent.ACTION_DIAL, Uri.parse("tel:" + ambulance));
            startActivity(callIntent);
        } catch (Exception ignored) {}
    }

    private void checkOverlayPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this).setTitle("Permission Required").setMessage("Enable 'Display over other apps' for alarms.")
                    .setPositiveButton("Settings", (d, w) -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))).show();
        }
    }

    private void checkAndRequestPermissions() {
        List<String> remaining = new ArrayList<>();
        String[] permissions = {Manifest.permission.SEND_SMS, Manifest.permission.CALL_PHONE, Manifest.permission.ACCESS_FINE_LOCATION};
        for (String p : permissions) if (ContextCompat.checkSelfPermission(this, p) != PackageManager.PERMISSION_GRANTED) remaining.add(p);
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) remaining.add(Manifest.permission.POST_NOTIFICATIONS);
        if (!remaining.isEmpty()) ActivityCompat.requestPermissions(this, remaining.toArray(new String[0]), PERMISSION_REQUEST_CODE);
    }

    private void checkExactAlarmPermission() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
            if (am != null && !am.canScheduleExactAlarms()) startActivity(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
        }
    }

    private void loadTodaysMedicines() {
        medicineContainer.removeAllViews();
        String todayDate = new SimpleDateFormat("yyyy/MM/dd", Locale.getDefault()).format(new Date());
        String todayDay = new SimpleDateFormat("EEEE", Locale.getDefault()).format(Calendar.getInstance().getTime());

        Cursor cursor = dbHelper.getTodaysMedicines(todayDate, todayDay);
        if (cursor != null && cursor.moveToFirst()) {
            do {
                final int id = cursor.getInt(cursor.getColumnIndexOrThrow("ID"));
                String name = cursor.getString(cursor.getColumnIndexOrThrow("NAME"));
                String timeList = cursor.getString(cursor.getColumnIndexOrThrow("TIME_LIST"));
                String dose = cursor.getString(cursor.getColumnIndexOrThrow("DOSAGE"));
                String food = cursor.getString(cursor.getColumnIndexOrThrow("FOOD_TIMING"));
                String image = cursor.getString(cursor.getColumnIndexOrThrow("IMAGE_URI"));
                String purpose = cursor.getString(cursor.getColumnIndexOrThrow("PURPOSE"));
                String intaker = cursor.getString(cursor.getColumnIndexOrThrow("INTAKER"));

                if (timeList != null) {
                    for (String time : timeList.split(",")) {
                        time = time.trim();
                        Cursor history = dbHelper.getDoseStatusForMain(id, todayDate, time);
                        String status = "Pending";
                        if (history != null && history.moveToFirst()) {
                            status = history.getString(0);
                            history.close();
                        }
                        addMedicineRow(id, name, time, todayDate, dose, status, food, image, purpose, intaker);
                    }
                }
            } while (cursor.moveToNext());
            cursor.close();
        }
    }

    private void addMedicineRow(int id, String name, String time, String date, String dose, String status, String food, String image, String purpose, String intaker) {
        TextView row = new TextView(this);
        String icon = ("Taken".equals(status) ? "✅ " : ("Missed".equals(status) ? "❌ " : "💊 "));
        row.setText(icon + name + " - " + time);
        row.setTextColor("Taken".equals(status) ? Color.parseColor("#2E7D32") : ("Missed".equals(status) ? Color.RED : Color.BLACK));
        row.setTextSize(18); row.setPadding(20, 25, 20, 25);
        if (!"Taken".equals(status)) row.setOnClickListener(v -> showIntakeDialog(id, name, time, date, dose, food, image, purpose, intaker));
        medicineContainer.addView(row);
    }

    private void showIntakeDialog(int id, String name, String time, String date, String dose, String food, String image, String purpose, String intaker) {
        new AlertDialog.Builder(this).setTitle("Confirm").setMessage("Mark " + name + " as Taken?")
                .setPositiveButton("Yes", (d, w) -> {
                    String responseTime = new SimpleDateFormat("hh:mm:ss aa", Locale.getDefault()).format(new Date());
                    dbHelper.logOrUpdateHistory(id, name, time, dose, "Taken", food, image, responseTime, purpose, intaker);
                    loadTodaysMedicines();
                }).setNegativeButton("No", null).show();
    }

    private void scheduleDailyReset() {
        Intent intent = new Intent(this, DailyResetReceiver.class);
        PendingIntent pi = PendingIntent.getBroadcast(this, 0, intent, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        AlarmManager am = (AlarmManager) getSystemService(ALARM_SERVICE);
        Calendar c = Calendar.getInstance(); c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0);
        if (c.getTimeInMillis() <= System.currentTimeMillis()) c.add(Calendar.DAY_OF_MONTH, 1);
        if (am != null) am.setInexactRepeating(AlarmManager.RTC_WAKEUP, c.getTimeInMillis(), AlarmManager.INTERVAL_DAY, pi);
    }

    @Override
    protected void onResume() { super.onResume(); loadTodaysMedicines(); }
}
