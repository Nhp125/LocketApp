package com.example.locketbaseapp.ui.components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Paint;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.locketbaseapp.ui.camera.EditImageActivity;
import com.example.locketbaseapp.R;

import java.util.Objects;

public class FilterAdapter extends RecyclerView.Adapter<FilterAdapter.ViewHolder> {

    private Context context;
    private Bitmap originalBitmap;
    private OnFilterSelectedListener listener;
    private FilterItem[] filters;

    public interface OnFilterSelectedListener {
        void onFilterSelected(EditImageActivity.FilterType filter);
    }

    private static class FilterItem {
        String name;
        EditImageActivity.FilterType type;

        FilterItem(String name, EditImageActivity.FilterType type) {
            this.name = name;
            this.type = type;
        }
    }

    public FilterAdapter(Context context, Bitmap originalBitmap, OnFilterSelectedListener listener) {
        this.context = context;
        this.originalBitmap = originalBitmap;
        this.listener = listener;

        filters = new FilterItem[]{
                new FilterItem("Original", EditImageActivity.FilterType.NONE),
                new FilterItem("Grayscale", EditImageActivity.FilterType.GRAYSCALE),
                new FilterItem("Sepia", EditImageActivity.FilterType.SEPIA),
                new FilterItem("Bright", EditImageActivity.FilterType.BRIGHT),
                new FilterItem("Vintage", EditImageActivity.FilterType.VINTAGE)
        };
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_filter, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FilterItem filter = filters[position];
        holder.filterName.setText(filter.name);

        Bitmap preview = createFilterPreview(originalBitmap, filter.type);
        holder.filterPreview.setImageBitmap(preview);

        holder.itemView.setOnClickListener(v -> {
            if (listener != null) {
                listener.onFilterSelected(filter.type);
            }
        });
    }

    @Override
    public int getItemCount() {
        return filters.length;
    }

    private Bitmap createFilterPreview(Bitmap source, EditImageActivity.FilterType filterType) {
        int previewSize = 150;
        Bitmap scaled = Bitmap.createScaledBitmap(source, previewSize, previewSize, true);

        ColorMatrix colorMatrix = new ColorMatrix();

        switch (filterType) {
            case GRAYSCALE:
                colorMatrix.setSaturation(0);
                break;
            case SEPIA:
                colorMatrix.setSaturation(0);
                ColorMatrix sepiaMatrix = new ColorMatrix();
                sepiaMatrix.set(new float[] {
                        0.393f, 0.769f, 0.189f, 0, 0,
                        0.349f, 0.686f, 0.168f, 0, 0,
                        0.272f, 0.534f, 0.131f, 0, 0,
                        0, 0, 0, 1, 0
                });
                colorMatrix.postConcat(sepiaMatrix);
                break;
            case BRIGHT:
                colorMatrix.set(new float[] {
                        1.2f, 0, 0, 0, 25,
                        0, 1.2f, 0, 0, 25,
                        0, 0, 1.2f, 0, 25,
                        0, 0, 0, 1, 0
                });
                break;
            case VINTAGE:
                colorMatrix.set(new float[] {
                        0.9f, 0.5f, 0.1f, 0, 0,
                        0.3f, 0.8f, 0.1f, 0, 0,
                        0.2f, 0.3f, 0.5f, 0, 0,
                        0, 0, 0, 1, 0
                });
                break;
            case NONE:
            default:
                return scaled;
        }

        Bitmap result = Bitmap.createBitmap(scaled.getWidth(), scaled.getHeight(),
                Objects.requireNonNull(scaled.getConfig()));
        Canvas canvas = new Canvas(result);
        Paint paint = new Paint();
        paint.setColorFilter(new ColorMatrixColorFilter(colorMatrix));
        canvas.drawBitmap(scaled, 0, 0, paint);

        return result;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView filterPreview;
        TextView filterName;

        ViewHolder(View itemView) {
            super(itemView);
            filterPreview = itemView.findViewById(R.id.filterPreview);
            filterName = itemView.findViewById(R.id.filterName);
        }
    }
}
