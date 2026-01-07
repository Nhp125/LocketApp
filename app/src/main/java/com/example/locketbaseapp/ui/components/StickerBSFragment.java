package com.example.locketbaseapp.ui.components;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import java.util.Arrays;
import java.util.List;

public class StickerBSFragment extends BottomSheetDialogFragment {

    // Danh sách mẫu Sticker Online (PNG trong suốt)
    private final List<String> stickerUrls = Arrays.asList(
            "https://cdn-icons-png.flaticon.com/512/742/742751.png", // Smile
            "https://cdn-icons-png.flaticon.com/512/742/742752.png", // Sad
            "https://cdn-icons-png.flaticon.com/512/742/742920.png", // Laughing
            "https://cdn-icons-png.flaticon.com/512/4710/4710963.png" // Watch
            // Thêm nhiều link khác vào đây
    );

    private StickerListener listener;

    public interface StickerListener {
        void onStickerSelected(String url);
    }

    public void setListener(StickerListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Tạo layout đơn giản chứa RecyclerView
        RecyclerView rv = new RecyclerView(getContext());
        rv.setLayoutManager(new GridLayoutManager(getContext(), 4));
        rv.setAdapter(new StickerAdapter());
        rv.setPadding(30,30,30,30);
        rv.setBackgroundColor(getResources().getColor(R.color.transparent_black));
        return rv;
    }

    // Adapter nội bộ đơn giản
    class StickerAdapter extends RecyclerView.Adapter<StickerAdapter.VH> {
        @NonNull @Override
        public VH onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            ImageView iv = new ImageView(parent.getContext());
            iv.setLayoutParams(new ViewGroup.LayoutParams(180, 180)); // Kích thước mỗi sticker
            iv.setPadding(10,10,10,10);
            return new VH(iv);
        }

        @Override
        public void onBindViewHolder(@NonNull VH holder, int position) {
            String url = stickerUrls.get(position);
            Glide.with(holder.itemView).load(url).into((ImageView) holder.itemView);
            holder.itemView.setOnClickListener(v -> {
                if(listener != null) {
                    listener.onStickerSelected(url);
                    dismiss();
                }
            });
        }

        @Override
        public int getItemCount() { return stickerUrls.size(); }
        class VH extends RecyclerView.ViewHolder { public VH(View v){super(v);} }
    }
}