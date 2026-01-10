package com.example.locketbaseapp.ui.calendar;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.GridLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.DayModel;
import com.example.locketbaseapp.model.MonthModel;

import java.util.List;

public class MonthAdapter extends RecyclerView.Adapter<MonthAdapter.MonthViewHolder> {

    private List<MonthModel> months;

    public MonthAdapter(List<MonthModel> months) {
        this.months = months;
    }

    @NonNull
    @Override
    public MonthViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_month, parent, false);
        return new MonthViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MonthViewHolder holder, int position) {
        MonthModel month = months.get(position);
        
        // Get localized month name
        String[] monthNames = holder.itemView.getContext().getResources().getStringArray(R.array.month_names);
        String monthName = monthNames[month.month];
        holder.tvMonth.setText(holder.itemView.getContext().getString(R.string.month_format, monthName, month.year));

        holder.gridDays.removeAllViews();

        for (DayModel day : month.days) {
            View dayView = LayoutInflater.from(holder.itemView.getContext())
                    .inflate(R.layout.item_day, holder.gridDays, false);

            DayViewBinder.bind(dayView, day);
            holder.gridDays.addView(dayView);
        }
    }

    @Override
    public int getItemCount() {
        return months.size();
    }

    static class MonthViewHolder extends RecyclerView.ViewHolder {
        TextView tvMonth;
        GridLayout gridDays;

        public MonthViewHolder(@NonNull View itemView) {
            super(itemView);
            tvMonth = itemView.findViewById(R.id.tvMonth);
            gridDays = itemView.findViewById(R.id.gridDays);
        }
    }
}

