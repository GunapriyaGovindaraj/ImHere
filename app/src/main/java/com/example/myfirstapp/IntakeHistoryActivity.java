package com.example.myfirstapp;

import android.database.Cursor;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class IntakeHistoryActivity extends AppCompatActivity {

    private DatabaseHelper dbHelper;
    private RecyclerView recyclerView;
    private MedicineHistoryAdapter adapter;
    private TextView tvNoData;
    private ImageView ivBack;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_intake_history);

        dbHelper = new DatabaseHelper(this);
        recyclerView = findViewById(R.id.recycler_view_history);
        tvNoData = findViewById(R.id.tv_no_data);
        ivBack = findViewById(R.id.back_intake);

        Button btnToday = findViewById(R.id.btn_today);
        Button btnYesterday = findViewById(R.id.btn_yesterday);
        Button btnAll = findViewById(R.id.btn_all);

        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        ivBack.setOnClickListener(v -> finish());

        // 1. Initial Load (Today)
        refreshList("TODAY");

        // 2. Click Listeners
        btnToday.setOnClickListener(v -> refreshList("TODAY"));
        btnYesterday.setOnClickListener(v -> refreshList("YESTERDAY"));
        btnAll.setOnClickListener(v -> refreshList("ALL"));
    }

    private void refreshList(String filterType) {
        Cursor cursor;
        String label;

        SimpleDateFormat sdf = new SimpleDateFormat("yyyy/MM/dd", Locale.getDefault());
        Calendar cal = Calendar.getInstance();

        if (filterType.equals("TODAY")) {
            String today = sdf.format(cal.getTime());
            cursor = dbHelper.getFilteredHistory("TODAY", today, null);
            label = "Today (" + today + ")";
        } else if (filterType.equals("YESTERDAY")) {
            cal.add(Calendar.DATE, -1);
            String yesterday = sdf.format(cal.getTime());
            cursor = dbHelper.getFilteredHistory("YESTERDAY", null, yesterday);
            label = "Yesterday (" + yesterday + ")";
        } else {
            cursor = dbHelper.getFilteredHistory("ALL", null, null);
            label = "All Records";
        }

        loadData(cursor, label);
    }

    private void loadData(Cursor cursor, String filterName) {
        Log.d("HistoryLogic", "Loading data for: " + filterName);

        if (cursor != null && cursor.getCount() > 0) {
            recyclerView.setVisibility(View.VISIBLE);
            tvNoData.setVisibility(View.GONE);

            if (adapter == null) {
                adapter = new MedicineHistoryAdapter(this, cursor);
                recyclerView.setAdapter(adapter);
            } else {
                adapter.swapCursor(cursor);
            }
        } else {
            recyclerView.setVisibility(View.GONE);
            tvNoData.setVisibility(View.VISIBLE);
            tvNoData.setText("No history available for " + filterName);
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (dbHelper != null) dbHelper.close();
    }
}
