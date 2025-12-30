package com.example.locketbaseapp.ui.components;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class IconPickerBottomSheet extends BottomSheetDialogFragment {

    public interface IconPickerListener {
        void onIconSelected(String icon);
    }

    private IconPickerListener listener;
    private static final String[] ICONS = {
        "❤️", "😂", "🔥", "👍", "🎉", "👀", "🍕", "💤", "😍", "😭",
        "😡", "🤢", "👻", "💀", "💩", "🤖", "💪", "👊", "👋", "👌",
        "🤞", "🤟", "🤘", "🤙", "👈", "👉", "👆", "👇", "👑", "🎩",
        "👟", "🎒", "👓", "🕶️", "🐶", "🐱", "🐭", "🐹", "🐰", "🦊",
        "🐻", "🐼", "🐨", "🐯", "🦁", "cow", "🐷", "🐸", "🐵", "🐔",
        "🐧", "🐦", "🐤", "🦆", "🦅", "🦉", "🦇", "🐺", "🐗", "🐴"
    };

    public IconPickerBottomSheet(IconPickerListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        // Reuse bottom_sheet_note_settings for consistent styling, or programmatically create
        // Simplest is to create a dynamic layout since it's just a grid
        RecyclerView recyclerView = new RecyclerView(requireContext());
        recyclerView.setLayoutParams(new ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 
                600 // Fixed height approx
        ));
        recyclerView.setPadding(32, 32, 32, 32);
        recyclerView.setLayoutManager(new GridLayoutManager(requireContext(), 5));
        
        recyclerView.setAdapter(new IconAdapter());

        return recyclerView;
    }

    private class IconAdapter extends RecyclerView.Adapter<IconAdapter.IconViewHolder> {

        @NonNull
        @Override
        public IconViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView textView = new TextView(parent.getContext());
            textView.setTextSize(32);
            textView.setPadding(16, 16, 16, 16);
            textView.setGravity(android.view.Gravity.CENTER);
            return new IconViewHolder(textView);
        }

        @Override
        public void onBindViewHolder(@NonNull IconViewHolder holder, int position) {
            String icon = ICONS[position];
            holder.textView.setText(icon);
            holder.itemView.setOnClickListener(v -> {
                if (listener != null) {
                    listener.onIconSelected(icon);
                    dismiss();
                }
            });
        }

        @Override
        public int getItemCount() {
            return ICONS.length;
        }

        class IconViewHolder extends RecyclerView.ViewHolder {
            TextView textView;
            IconViewHolder(@NonNull TextView itemView) {
                super(itemView);
                this.textView = itemView;
            }
        }
    }
}
