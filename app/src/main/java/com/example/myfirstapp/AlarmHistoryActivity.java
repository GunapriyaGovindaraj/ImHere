package com.example.myfirstapp;

import android.content.Intent;
import android.database.Cursor;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;

public class AlarmHistoryActivity extends AppCompatActivity {

    ImageView ivBack;
    LinearLayout historyContainer;
    DatabaseHelper dbHelper;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_alarm_history);

        dbHelper = new DatabaseHelper(this);

        ivBack = findViewById(R.id.back_alarm);
        historyContainer = findViewById(R.id.history_list_inner);

        ivBack.setOnClickListener(v -> {
            Intent intent = new Intent(AlarmHistoryActivity.this, MainActivity.class);
            startActivity(intent);
            finish();
        });

        loadAlarmHistory();
    }

    private void loadAlarmHistory() {
        historyContainer.removeAllViews();
        Cursor cursor = dbHelper.getAllAlarms();

        if (cursor != null && cursor.getCount() > 0) {
            while (cursor.moveToNext()) {
                final int recordId = cursor.getInt(cursor.getColumnIndexOrThrow("ID"));
                String name = cursor.getString(cursor.getColumnIndexOrThrow("NAME"));
                String purpose = cursor.getString(cursor.getColumnIndexOrThrow("PURPOSE"));
                String notes = cursor.getString(cursor.getColumnIndexOrThrow("NOTES"));
                String intaker = cursor.getString(cursor.getColumnIndexOrThrow("INTAKER"));
                // FIXED: Use TIME_LIST instead of TIME
                String timeList = cursor.getString(cursor.getColumnIndexOrThrow("TIME_LIST"));
                String date = cursor.getString(cursor.getColumnIndexOrThrow("DATE"));
                String dose = cursor.getString(cursor.getColumnIndexOrThrow("DOSAGE"));
                String freq = cursor.getString(cursor.getColumnIndexOrThrow("FREQUENCY"));
                String selectedDays = cursor.getString(cursor.getColumnIndexOrThrow("SELECTED_DAYS"));
                String foodTiming = cursor.getString(cursor.getColumnIndexOrThrow("FOOD_TIMING"));
                int timesPerDay = cursor.getInt(cursor.getColumnIndexOrThrow("TIMES_PER_DAY"));
                int isEnabled = cursor.getInt(cursor.getColumnIndexOrThrow("ENABLED"));
                String imageUri = cursor.getString(cursor.getColumnIndexOrThrow("IMAGE_URI"));

                LinearLayout itemLayout = new LinearLayout(this);
                itemLayout.setOrientation(LinearLayout.VERTICAL);
                itemLayout.setPadding(40, 40, 40, 40);
                itemLayout.setBackgroundResource(android.R.drawable.dialog_holo_light_frame);

                LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT);
                params.setMargins(10, 20, 10, 20);
                itemLayout.setLayoutParams(params);

                // Top Header: Icon + Name + Switch
                LinearLayout headerLayout = new LinearLayout(this);
                headerLayout.setOrientation(LinearLayout.HORIZONTAL);
                headerLayout.setGravity(Gravity.CENTER_VERTICAL);

                TextView tvMain = new TextView(this);
                tvMain.setText("💊 " + name);
                tvMain.setTextSize(22);
                tvMain.setTypeface(null, Typeface.BOLD);
                tvMain.setTextColor(isEnabled == 1 ? Color.BLACK : Color.GRAY);
                tvMain.setLayoutParams(new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f));

                SwitchCompat swToggle = new SwitchCompat(this);
                swToggle.setChecked(isEnabled == 1);
                swToggle.setOnCheckedChangeListener((buttonView, isChecked) -> {
                    dbHelper.updateMedicineEnabledStatus(recordId, isChecked ? 1 : 0);
                    tvMain.setTextColor(isChecked ? Color.BLACK : Color.GRAY);
                    Toast.makeText(this, name + (isChecked ? ": Activated" : ": Deactivated"), Toast.LENGTH_SHORT).show();
                });

                headerLayout.addView(tvMain);
                headerLayout.addView(swToggle);
                itemLayout.addView(headerLayout);

                addDetailRow(itemLayout, "Dosage: ", dose, isEnabled);
                addDetailRow(itemLayout, "Timing: ", foodTiming, isEnabled);
                addDetailRow(itemLayout, "Purpose: ", purpose, isEnabled);
                if (notes != null && !notes.isEmpty()) addDetailRow(itemLayout, "Notes: ", notes, isEnabled);
                addDetailRow(itemLayout, "Intaker: ", intaker, isEnabled);
                addDetailRow(itemLayout, "Freq: ", freq + (freq.equalsIgnoreCase("Weekly") ? " (" + selectedDays + ")" : ""), isEnabled);

                // Interactive Times Per Day
                LinearLayout timesLayout = new LinearLayout(this);
                timesLayout.setOrientation(LinearLayout.HORIZONTAL);
                timesLayout.setGravity(Gravity.CENTER_VERTICAL);
                timesLayout.setPadding(0, 10, 0, 0);

                TextView tvLabel = new TextView(this);
                tvLabel.setText("Schedule: ");
                tvLabel.setTextSize(16);
                tvLabel.setTypeface(null, Typeface.BOLD);

                final String[] timesArray = timeList != null ? timeList.split(",") : new String[0];
                Spinner spTimes = new Spinner(this);
                String[] spinnerItems = new String[timesArray.length + 1];
                spinnerItems[0] = timesPerDay + " Times (View)";
                System.arraycopy(timesArray, 0, spinnerItems, 1, timesArray.length);

                ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, spinnerItems);
                spTimes.setAdapter(spinnerAdapter);
                
                timesLayout.addView(tvLabel);
                timesLayout.addView(spTimes);
                itemLayout.addView(timesLayout);

                // Setup intent for editing
                itemLayout.setOnClickListener(v -> {
                    Intent intent = new Intent(AlarmHistoryActivity.this, AddMedicineActivity.class);
                    intent.putExtra("ID", recordId);
                    intent.putExtra("NAME", name);
                    intent.putExtra("PURPOSE", purpose);
                    intent.putExtra("NOTES", notes);
                    intent.putExtra("INTAKER", intaker);
                    intent.putExtra("TIME_LIST", timeList);
                    intent.putExtra("DATE", date);
                    intent.putExtra("DOSE", dose);
                    intent.putExtra("FREQ", freq);
                    intent.putExtra("SELECTED_DAYS", selectedDays);
                    intent.putExtra("FOOD_TIMING", foodTiming);
                    intent.putExtra("TIMES_PER_DAY", timesPerDay);
                    intent.putExtra("IMAGE_URI", imageUri);
                    intent.putExtra("IS_EDIT", true);
                    startActivity(intent);
                });

                itemLayout.setOnLongClickListener(v -> {
                    new AlertDialog.Builder(AlarmHistoryActivity.this)
                            .setTitle("Delete Alarm")
                            .setMessage("Are you sure you want to delete this alarm?")
                            .setPositiveButton("Delete", (dialog, which) -> {
                                dbHelper.deleteMedicineRecord(recordId);
                                loadAlarmHistory();
                            })
                            .setNegativeButton("Cancel", null)
                            .show();
                    return true;
                });

                historyContainer.addView(itemLayout);
            }
            cursor.close();
        } else {
            TextView empty = new TextView(this);
            empty.setText("No alarms found.");
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(0, 50, 0, 0);
            historyContainer.addView(empty);
        }
    }

    private void addDetailRow(LinearLayout parent, String label, String value, int isEnabled) {
        TextView tv = new TextView(this);
        tv.setText(label + (value != null ? value : "N/A"));
        tv.setTextSize(16);
        tv.setTextColor(isEnabled == 1 ? Color.DKGRAY : Color.LTGRAY);
        tv.setPadding(0, 5, 0, 0);
        parent.addView(tv);
    }
}
