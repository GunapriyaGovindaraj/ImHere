package com.example.myfirstapp;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.Spinner;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class UserSetupActivity extends AppCompatActivity {

    private EditText etName, etPhone, etAge, etAddress, etEmergency1, etEmergency2, etAmbulance;
    private Spinner spBloodGroup;
    private Button btnSave, btnEdit;
    private ImageView ivBack;
    private static final String PREF_NAME = "UserData";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        initViews();
        setupSpinner();
        loadUserData();

        btnSave.setOnClickListener(v -> {
            saveUserData();
            Toast.makeText(this, "Profile Saved!", Toast.LENGTH_SHORT).show();
            startActivity(new Intent(UserSetupActivity.this, MainActivity.class));
            finish();
        });

        btnEdit.setOnClickListener(v -> setFieldsEnabled(true));
        ivBack.setOnClickListener(v -> {
            startActivity(new Intent(UserSetupActivity.this, MainActivity.class));
            finish();
        });
    }

    private void initViews() {
        etName = findViewById(R.id.etname);
        etPhone = findViewById(R.id.etphone);
        etAge = findViewById(R.id.etage);
        spBloodGroup = findViewById(R.id.sp_blood_group);
        etAddress = findViewById(R.id.edaddress);
        etEmergency1 = findViewById(R.id.etemergency1);
        etEmergency2 = findViewById(R.id.edemergency2);
        etAmbulance = findViewById(R.id.edambulance);
        btnSave = findViewById(R.id.btn1);
        btnEdit = findViewById(R.id.btn2);
        ivBack = findViewById(R.id.iv);
    }

    private void setupSpinner() {
        String[] bloodGroups = {"A+", "A-", "B+", "B-", "O+", "O-", "AB+", "AB-"};
        ArrayAdapter<String> adapter = new ArrayAdapter<>(this, android.R.layout.simple_spinner_item, bloodGroups);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spBloodGroup.setAdapter(adapter);
    }

    private void saveUserData() {
        SharedPreferences pref = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        SharedPreferences.Editor editor = pref.edit();
        editor.putString("name", etName.getText().toString());
        editor.putString("phone", etPhone.getText().toString());
        editor.putString("age", etAge.getText().toString());
        editor.putString("address", etAddress.getText().toString());
        editor.putString("emergency1", etEmergency1.getText().toString());
        editor.putString("emergency2", etEmergency2.getText().toString());
        editor.putString("ambulance", etAmbulance.getText().toString());

        editor.putString("blood_group", spBloodGroup.getSelectedItem().toString());
        editor.putInt("blood_group_index", spBloodGroup.getSelectedItemPosition());

        editor.putBoolean("isSetupComplete", true);
        editor.apply();
        setFieldsEnabled(false);
    }

    private void loadUserData() {
        SharedPreferences pref = getSharedPreferences(PREF_NAME, MODE_PRIVATE);
        if (pref.getBoolean("isSetupComplete", false)) {
            etName.setText(pref.getString("name", ""));
            etPhone.setText(pref.getString("phone", ""));
            etAge.setText(pref.getString("age", ""));
            etAddress.setText(pref.getString("address", ""));
            etEmergency1.setText(pref.getString("emergency1", ""));
            etEmergency2.setText(pref.getString("emergency2", ""));
            etAmbulance.setText(pref.getString("ambulance", ""));
            spBloodGroup.setSelection(pref.getInt("blood_group_index", 0));
            setFieldsEnabled(false);
        } else {
            setFieldsEnabled(true);
        }
    }

    private void setFieldsEnabled(boolean enabled) {
        etName.setEnabled(enabled); etPhone.setEnabled(enabled); etAge.setEnabled(enabled);
        etAddress.setEnabled(enabled); etEmergency1.setEnabled(enabled);
        etEmergency2.setEnabled(enabled); etAmbulance.setEnabled(enabled);
        spBloodGroup.setEnabled(enabled);
        btnSave.setVisibility(enabled ? View.VISIBLE : View.GONE);
    }
}