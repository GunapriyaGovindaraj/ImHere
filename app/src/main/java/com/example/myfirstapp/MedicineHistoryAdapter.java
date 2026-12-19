package com.example.myfirstapp;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Color;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import java.io.InputStream;

public class MedicineHistoryAdapter extends RecyclerView.Adapter<MedicineHistoryAdapter.ViewHolder> {

    private Cursor groupCursor;
    private Context context;
    private DatabaseHelper dbHelper;

    public MedicineHistoryAdapter(Context context, Cursor cursor) {
        this.context = context;
        this.groupCursor = cursor;
        this.dbHelper = new DatabaseHelper(context);
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_history, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        if (!groupCursor.moveToPosition(position)) return;

        final int medId = groupCursor.getInt(groupCursor.getColumnIndexOrThrow("MED_ID"));
        final String date = groupCursor.getString(groupCursor.getColumnIndexOrThrow("DATE"));
        String name = groupCursor.getString(groupCursor.getColumnIndexOrThrow("NAME"));
        String dosage = groupCursor.getString(groupCursor.getColumnIndexOrThrow("DOSAGE"));
        String food = groupCursor.getString(groupCursor.getColumnIndexOrThrow("FOOD_TIMING"));
        String imageUri = groupCursor.getString(groupCursor.getColumnIndexOrThrow("IMAGE_URI"));
        String intaker = groupCursor.getString(groupCursor.getColumnIndexOrThrow("INTAKER"));
        String purpose = groupCursor.getString(groupCursor.getColumnIndexOrThrow("PURPOSE"));

        holder.tvName.setText(name);
        holder.tvDate.setText(date);
        holder.tvDosageInfo.setText("Dose: " + dosage + " | " + food);
        holder.tvIntaker.setText("Intaker: " + (intaker != null ? intaker : "N/A"));
        holder.tvPurpose.setText("Purpose: " + (purpose != null ? purpose : "N/A"));

        // Load Main Image
        if (imageUri != null && !imageUri.isEmpty()) {
            try {
                Uri uri = Uri.parse(imageUri);
                InputStream is = context.getContentResolver().openInputStream(uri);
                Bitmap bitmap = BitmapFactory.decodeStream(is);
                holder.ivMed.setImageBitmap(bitmap);
            } catch (Exception e) {
                holder.ivMed.setImageResource(R.drawable.pill);
            }
        } else {
            holder.ivMed.setImageResource(R.drawable.pill);
        }

        // Clear and Load Dynamic Time Slots
        holder.containerSlots.removeAllViews();
        loadTimeSlots(holder.containerSlots, medId, date);
    }

    private void loadTimeSlots(LinearLayout container, int medId, String date) {
        SQLiteDatabase db = dbHelper.getReadableDatabase();
        Cursor c = db.rawQuery("SELECT TIME, STATUS FROM history_table WHERE MED_ID=? AND DATE=? ORDER BY TIME ASC", 
                new String[]{String.valueOf(medId), date});

        if (c != null && c.moveToFirst()) {
            do {
                String time = c.getString(0);
                String status = c.getString(1);

                View slotView = LayoutInflater.from(context).inflate(android.R.layout.simple_list_item_1, null);
                TextView tv = slotView.findViewById(android.R.id.text1);
                
                String icon = "⏳ ";
                int color = Color.DKGRAY;
                if ("Taken".equalsIgnoreCase(status)) { icon = "✅ "; color = Color.parseColor("#2E7D32"); }
                else if ("Missed".equalsIgnoreCase(status)) { icon = "❌ "; color = Color.RED; }
                
                tv.setText(icon + time + " - " + status);
                tv.setTextColor(color);
                tv.setTextSize(14);
                tv.setPadding(10, 5, 10, 5);

                container.addView(slotView);
            } while (c.moveToNext());
            c.close();
        }
    }

    @Override
    public int getItemCount() {
        return groupCursor != null ? groupCursor.getCount() : 0;
    }

    public void swapCursor(Cursor newCursor) {
        if (groupCursor != null) groupCursor.close();
        groupCursor = newCursor;
        if (newCursor != null) notifyDataSetChanged();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        TextView tvName, tvDate, tvDosageInfo, tvIntaker, tvPurpose;
        ImageView ivMed;
        LinearLayout containerSlots;

        public ViewHolder(@NonNull View itemView) {
            super(itemView);
            tvName = itemView.findViewById(R.id.tv_history_name);
            tvDate = itemView.findViewById(R.id.tv_history_date);
            tvDosageInfo = itemView.findViewById(R.id.tv_history_dosage_info);
            tvIntaker = itemView.findViewById(R.id.tv_history_intaker);
            tvPurpose = itemView.findViewById(R.id.tv_history_purpose);
            ivMed = itemView.findViewById(R.id.iv_history_image);
            containerSlots = itemView.findViewById(R.id.container_history_slots);
        }
    }
}
