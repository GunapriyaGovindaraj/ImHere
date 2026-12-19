package com.example.myfirstapp;

import android.app.AlarmManager;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.MediaStore;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.*;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

public class AddMedicineActivity extends AppCompatActivity {

    EditText etName, etPurpose, etNotes, etIntaker, etDosage;
    TextView tvDateShow;
    Button btnSetDate, btnSelectTone, btnSetAlarm, btnEditAlarm, btnSelectImage;
    RadioGroup rgFrequency, rgFoodTiming;
    LinearLayout layoutWeekly, containerTimePickers;
    ImageView ivBack, ivMedicineImage;
    Spinner spTimesPerDay;
    DatabaseHelper dbHelper;
    int currentMedicineId = -1;

    CheckBox cbMon, cbTue, cbWed, cbThu, cbFri, cbSat, cbSun;
    private List<String> selectedTimes = new ArrayList<>();

    private String selectedRingtoneUri = null;
    private String selectedImageUri = null;
    private static final int RINGTONE_PICKER_REQUEST = 999;
    private static final int IMAGE_PICKER_REQUEST = 888;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main3);

        dbHelper = new DatabaseHelper(this);
        initializeViews();

        ivBack.setOnClickListener(v -> finish());

        btnSelectTone.setOnClickListener(v -> {
            Intent intent = new Intent(RingtoneManager.ACTION_RINGTONE_PICKER);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM);
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, "Select Alarm Tone");
            intent.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, (Uri) null);
            startActivityForResult(intent, RINGTONE_PICKER_REQUEST);
        });

        btnSelectImage.setOnClickListener(v -> {
            Intent intent = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            intent.addCategory(Intent.CATEGORY_OPENABLE);
            intent.setType("image/*");
            startActivityForResult(intent, IMAGE_PICKER_REQUEST);
        });

        setupTimesPerDaySpinner();

        if (getIntent().getBooleanExtra("IS_EDIT", false)) {
            loadEditData();
        } else {
            btnSetAlarm.setVisibility(View.VISIBLE);
            btnEditAlarm.setVisibility(View.GONE);
            spTimesPerDay.setSelection(0);
        }

        btnSetDate.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            DatePickerDialog datePicker = new DatePickerDialog(this, (view, year, month, day) -> {
                String formattedDate = String.format(Locale.getDefault(), "%04d/%02d/%02d", year, month + 1, day);
                tvDateShow.setText(formattedDate);
            }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH));
            datePicker.show();
        });

        rgFrequency.setOnCheckedChangeListener((group, checkedId) -> layoutWeekly.setVisibility(checkedId == R.id.rb_weekly ? View.VISIBLE : View.GONE));

        btnSetAlarm.setOnClickListener(v -> saveMedicineToDatabase());
        btnEditAlarm.setOnClickListener(v -> saveMedicineToDatabase());
    }

    private void initializeViews() {
        etName = findViewById(R.id.et_medicine_name1);
        etPurpose = findViewById(R.id.et_purpose1);
        etNotes = findViewById(R.id.et_notes1);
        etIntaker = findViewById(R.id.et_intaker_name1);
        etDosage = findViewById(R.id.et_dosage1);
        tvDateShow = findViewById(R.id.ed_date2);
        btnSetDate = findViewById(R.id.ed_date1);
        btnSelectTone = findViewById(R.id.alarm_btn);
        btnSetAlarm = findViewById(R.id.btn_set_alarm);
        btnEditAlarm = findViewById(R.id.btn_edit_alarm);
        rgFrequency = findViewById(R.id.rg_frequency);
        rgFoodTiming = findViewById(R.id.rg_food_timing);
        layoutWeekly = findViewById(R.id.layout_weekly_options);
        ivBack = findViewById(R.id.iv5);
        ivMedicineImage = findViewById(R.id.iv_medicine_image);
        btnSelectImage = findViewById(R.id.btn_select_image);
        spTimesPerDay = findViewById(R.id.sp_times_per_day);
        containerTimePickers = findViewById(R.id.container_time_pickers);

        cbMon = findViewById(R.id.checkBox3);
        cbTue = findViewById(R.id.checkBox4);
        cbWed = findViewById(R.id.checkBox5);
        cbThu = findViewById(R.id.checkBox6);
        cbFri = findViewById(R.id.checkBox7);
        cbSat = findViewById(R.id.checkBox8);
        cbSun = findViewById(R.id.checkBox9);
    }

    private void setupTimesPerDaySpinner() {
        String[] options = {"1", "2", "3", "4", "5"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, options);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spTimesPerDay.setAdapter(adapter);

        spTimesPerDay.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                int count = Integer.parseInt(options[position]);
                generateTimePickerUI(count);
            }
            @Override
            public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    private void generateTimePickerUI(int count) {
        containerTimePickers.removeAllViews();
        selectedTimes.clear();
        for (int i = 0; i < count; i++) {
            selectedTimes.add(""); 
            addTimeSlotView(i);
        }
    }

    private void addTimeSlotView(final int index) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, 10, 0, 10);

        TextView label = new TextView(this);
        label.setText("Time " + (index + 1) + ":");
        label.setLayoutParams(new LinearLayout.LayoutParams(250, LinearLayout.LayoutParams.WRAP_CONTENT));
        label.setTextColor(Color.BLACK);
        label.setTextSize(16);

        final TextView timeText = new TextView(this);
        timeText.setText("Not Set");
        timeText.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));
        timeText.setGravity(Gravity.END);
        timeText.setPadding(0, 0, 20, 0);
        timeText.setTextSize(16);
        timeText.setTextColor(Color.BLUE);

        Button btnPick = new Button(this);
        btnPick.setText("Set");
        btnPick.setOnClickListener(v -> {
            Calendar c = Calendar.getInstance();
            new TimePickerDialog(AddMedicineActivity.this, (view, hour, minute) -> {
                String am_pm = (hour < 12) ? "AM" : "PM";
                int displayHour = (hour == 0 || hour == 12) ? 12 : hour % 12;
                String formatted = String.format(Locale.getDefault(), "%02d:%02d %s", displayHour, minute, am_pm);
                timeText.setText(formatted);
                selectedTimes.set(index, formatted);
            }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), false).show();
        });

        row.addView(label);
        row.addView(timeText);
        row.addView(btnPick);
        containerTimePickers.addView(row);
    }

    private void loadEditData() {
        currentMedicineId = getIntent().getIntExtra("ID", -1);
        etName.setText(getIntent().getStringExtra("NAME"));
        etPurpose.setText(getIntent().getStringExtra("PURPOSE"));
        etNotes.setText(getIntent().getStringExtra("NOTES"));
        etIntaker.setText(getIntent().getStringExtra("INTAKER"));
        etDosage.setText(getIntent().getStringExtra("DOSE"));
        tvDateShow.setText(getIntent().getStringExtra("DATE"));

        String freq = getIntent().getStringExtra("FREQ");
        String foodTiming = getIntent().getStringExtra("FOOD_TIMING");
        selectedImageUri = getIntent().getStringExtra("IMAGE_URI");
        int timesPerDay = getIntent().getIntExtra("TIMES_PER_DAY", 1);
        String timeList = getIntent().getStringExtra("TIME_LIST");

        if ("After Food".equalsIgnoreCase(foodTiming)) rgFoodTiming.check(R.id.rb_after_food);
        else rgFoodTiming.check(R.id.rb_before_food);

        if (selectedImageUri != null) {
            try { ivMedicineImage.setImageURI(Uri.parse(selectedImageUri)); }
            catch (Exception e) { ivMedicineImage.setImageResource(android.R.drawable.ic_menu_gallery); }
        }

        spTimesPerDay.setSelection(timesPerDay - 1);
        if (timeList != null && !timeList.isEmpty()) {
            String[] times = timeList.split(",");
            generateTimePickerUI(timesPerDay);
            for (int i = 0; i < times.length && i < containerTimePickers.getChildCount(); i++) {
                LinearLayout row = (LinearLayout) containerTimePickers.getChildAt(i);
                TextView tv = (TextView) row.getChildAt(1);
                tv.setText(times[i]);
                selectedTimes.set(i, times[i]);
            }
        }

        if ("Weekly".equalsIgnoreCase(freq)) {
            rgFrequency.check(R.id.rb_weekly);
            layoutWeekly.setVisibility(View.VISIBLE);
            String days = getIntent().getStringExtra("SELECTED_DAYS");
            if (days != null) {
                cbMon.setChecked(days.contains("Monday"));
                cbTue.setChecked(days.contains("Tuesday"));
                cbWed.setChecked(days.contains("Wednesday"));
                cbThu.setChecked(days.contains("Thursday"));
                cbFri.setChecked(days.contains("Friday"));
                cbSat.setChecked(days.contains("Saturday"));
                cbSun.setChecked(days.contains("Sunday"));
            }
        } else {
            rgFrequency.check(R.id.rb1);
            layoutWeekly.setVisibility(View.GONE);
        }

        btnSetAlarm.setVisibility(View.GONE);
        btnEditAlarm.setVisibility(View.VISIBLE);
    }

    private void saveMedicineToDatabase() {
        String name = etName.getText().toString();
        String date = tvDateShow.getText().toString();
        String dose = etDosage.getText().toString();
        String notes = etNotes.getText().toString();
        String freq = (rgFrequency.getCheckedRadioButtonId() == R.id.rb_weekly) ? "Weekly" : "Daily";
        int timesPerDay = Integer.parseInt(spTimesPerDay.getSelectedItem().toString());

        for (String t : selectedTimes) {
            if (t.isEmpty()) {
                Toast.makeText(this, "Please set all time slots", Toast.LENGTH_SHORT).show();
                return;
            }
        }
        Set<String> uniqueTimes = new HashSet<>(selectedTimes);
        if (uniqueTimes.size() < selectedTimes.size()) {
            Toast.makeText(this, "Duplicate times are not allowed", Toast.LENGTH_SHORT).show();
            return;
        }

        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < selectedTimes.size(); i++) {
            sb.append(selectedTimes.get(i));
            if (i < selectedTimes.size() - 1) sb.append(",");
        }
        String timeList = sb.toString();

        int selectedFoodId = rgFoodTiming.getCheckedRadioButtonId();
        if (selectedFoodId == -1) {
            Toast.makeText(this, "Please select Food Timing", Toast.LENGTH_SHORT).show();
            return;
        }
        String foodTiming = (selectedFoodId == R.id.rb_after_food) ? "After Food" : "Before Food";

        StringBuilder selectedDays = new StringBuilder();
        if (freq.equals("Weekly")) {
            if (cbMon.isChecked()) selectedDays.append("Monday,");
            if (cbTue.isChecked()) selectedDays.append("Tuesday,");
            if (cbWed.isChecked()) selectedDays.append("Wednesday,");
            if (cbThu.isChecked()) selectedDays.append("Thursday,");
            if (cbFri.isChecked()) selectedDays.append("Friday,");
            if (cbSat.isChecked()) selectedDays.append("Saturday,");
            if (cbSun.isChecked()) selectedDays.append("Sunday,");
            if (selectedDays.length() == 0) {
                Toast.makeText(this, "Please select at least one day", Toast.LENGTH_SHORT).show();
                return;
            }
        }

        if (name.isEmpty() || date.isEmpty()) {
            Toast.makeText(this, "Please fill in Name and Date", Toast.LENGTH_SHORT).show();
            return;
        }

        long id;
        if (currentMedicineId != -1) {
            dbHelper.updateMedicine(currentMedicineId, name, etPurpose.getText().toString(), notes,
                    etIntaker.getText().toString(), timeList, date, dose, freq, selectedDays.toString(), selectedRingtoneUri, foodTiming, selectedImageUri, timesPerDay);
            id = currentMedicineId;
        } else {
            id = dbHelper.insertMedicineWithId(name, etPurpose.getText().toString(), notes,
                    etIntaker.getText().toString(), timeList, date, dose, freq, selectedDays.toString(), selectedRingtoneUri, foodTiming, selectedImageUri, timesPerDay);
        }

        if (id != -1) {
            scheduleAllReminders((int) id, name, dose, selectedTimes, freq, selectedDays.toString(), date, foodTiming, notes);
            Toast.makeText(this, "Medicine Saved Successfully!", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void scheduleAllReminders(int id, String name, String dose, List<String> times, String freq, String days, String startDate, String foodTiming, String notes) {
        SimpleDateFormat sdf = new SimpleDateFormat("yyyy/MM/dd hh:mm aa", Locale.getDefault());
        for (int i = 0; i < times.size(); i++) {
            String time = times.get(i);
            try {
                Calendar cal = Calendar.getInstance();
                java.util.Date parsedDate = sdf.parse(startDate + " " + time);
                if (parsedDate != null) {
                    cal.setTime(parsedDate);
                    if (cal.getTimeInMillis() <= System.currentTimeMillis()) {
                        if (freq.equals("Daily")) cal.add(Calendar.DAY_OF_YEAR, 1);
                        else if (freq.equals("Weekly")) {
                            for (int j = 0; j < 7; j++) {
                                cal.add(Calendar.DAY_OF_YEAR, 1);
                                String dName = new SimpleDateFormat("EEEE", Locale.getDefault()).format(cal.getTime());
                                if (days.contains(dName)) break;
                            }
                        }
                    }
                    int slotId = id * 100 + i; 
                    AlarmReceiver.scheduleAlarm(this, id, slotId, name, dose, time, cal.getTimeInMillis(), false, selectedRingtoneUri, foodTiming, selectedImageUri, notes);
                    // FIXED: Missed Check now fires in 5 minutes (300,000 ms) instead of 30 mins
                    AlarmReceiver.scheduleAlarm(this, id, slotId, name, dose, time, cal.getTimeInMillis() + 300000, true, selectedRingtoneUri, foodTiming, selectedImageUri, notes);
                }
            } catch (Exception e) { e.printStackTrace(); }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (resultCode == RESULT_OK && data != null) {
            if (requestCode == RINGTONE_PICKER_REQUEST) {
                Uri uri = data.getParcelableExtra(RingtoneManager.EXTRA_RINGTONE_PICKED_URI);
                if (uri != null) {
                    selectedRingtoneUri = uri.toString();
                    Toast.makeText(this, "Tone Selected!", Toast.LENGTH_SHORT).show();
                }
            } else if (requestCode == IMAGE_PICKER_REQUEST) {
                Uri uri = data.getData();
                if (uri != null) {
                    selectedImageUri = uri.toString();
                    ivMedicineImage.setImageURI(uri);
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                        try { getContentResolver().takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION); }
                        catch (SecurityException e) { e.printStackTrace(); }
                    }
                }
            }
        }
    }
}