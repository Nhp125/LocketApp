package com.example.locketbaseapp.ui.components;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;
import com.example.locketbaseapp.R;
import java.util.List;

public class ColorPickerAdapter extends RecyclerView.Adapter<ColorPickerAdapter.ViewHolder> {
    private Context context;
    private List<Integer> colors;
    private OnColorSelectedListener listener;

    public interface OnColorSelectedListener {
        void onColorSelected(int color);
    }

    public ColorPickerAdapter(Context context, List<Integer> colors, OnColorSelectedListener listener) {
        this.context = context;
        this.colors = colors;
        this.listener = listener;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        // Tạo view đơn giản là 1 hình tròn (dùng drawable circle_color đã tạo ở B2)
        View view = LayoutInflater.from(context).inflate(R.layout.item_color_picker, parent, false);
        // Lưu ý: Bạn cần tạo file xml layout item_color_picker chỉ chứa 1 View background circle
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        int color = colors.get(position);
        // Đổi màu hình tròn
        GradientDrawable bg = (GradientDrawable) holder.colorView.getBackground();
        bg.setColor(color);

        holder.itemView.setOnClickListener(v -> listener.onColorSelected(color));
    }

    @Override
    public int getItemCount() { return colors.size(); }

    static class ViewHolder extends RecyclerView.ViewHolder {
        View colorView;
        ViewHolder(View itemView) {
            super(itemView);
            colorView = itemView.findViewById(R.id.viewColor); // ID trong item_color_picker
        }
    }
}