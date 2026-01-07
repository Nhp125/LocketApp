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
import com.example.locketbaseapp.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import java.util.Arrays;
import java.util.List;

public class EmojiBottomSheet extends BottomSheetDialogFragment {

    private OnEmojiSelectedListener listener;

    public interface OnEmojiSelectedListener {
        void onEmojiSelected(String emoji);
    }

    public void setOnEmojiSelectedListener(OnEmojiSelectedListener listener) {
        this.listener = listener;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottom_sheet_emoji, container, false);
        RecyclerView rvEmojis = view.findViewById(R.id.rvEmojis);
        rvEmojis.setLayoutManager(new GridLayoutManager(getContext(), 5)); // 5 columns

        List<String> emojis = Arrays.asList(
                "😀", "😂", "😍", "🥰", "😎", "🤩", "🥳", "🤔", "🤫", "🤭",
                "🥺", "😭", "🤯", "😱", "🥵", "🥶", "😡", "🤬", "😷", "🤒",
                "🤕", "🤢", "🤮", "🤧", "😇", "🤠", "🤡", "🤥", "🤫", "🤭",
                "🧐", "🤓", "😈", "👿", "👹", "👺", "💀", "☠️", "👻", "👽",
                "👾", "🤖", "💩", "😺", "😸", "😹", "😻", "😼", "😽", "🙀",
                "😿", "😾", "🙈", "🙉", "🙊", "💋", "💌", "💘", "💝", "💖",
                "💗", "💓", "💞", "💕", "💟", "❣️", "💔", "❤️", "🧡", "💛",
                "💚", "💙", "💜", "🤎", "🖤", "🤍", "💯", "💢", "💥", "💫",
                "💦", "💨", "🕳️", "💣", "💬", "👁️‍🗨️", "🗨️", "🗯️", "💭", "💤"
        );

        EmojiAdapter adapter = new EmojiAdapter(emojis, emoji -> {
            if (listener != null) {
                listener.onEmojiSelected(emoji);
                dismiss();
            }
        });
        rvEmojis.setAdapter(adapter);

        return view;
    }

    private static class EmojiAdapter extends RecyclerView.Adapter<EmojiAdapter.ViewHolder> {
        private List<String> emojis;
        private OnEmojiClickListener listener;

        interface OnEmojiClickListener {
            void onClick(String emoji);
        }

        EmojiAdapter(List<String> emojis, OnEmojiClickListener listener) {
            this.emojis = emojis;
            this.listener = listener;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            TextView textView = new TextView(parent.getContext());
            textView.setTextSize(32);
            textView.setPadding(16, 16, 16, 16);
            textView.setGravity(android.view.Gravity.CENTER);
            return new ViewHolder(textView);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            String emoji = emojis.get(position);
            ((TextView) holder.itemView).setText(emoji);
            holder.itemView.setOnClickListener(v -> listener.onClick(emoji));
        }

        @Override
        public int getItemCount() {
            return emojis.size();
        }

        static class ViewHolder extends RecyclerView.ViewHolder {
            ViewHolder(View itemView) {
                super(itemView);
            }
        }
    }
}
