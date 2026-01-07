package com.example.locketbaseapp.ui.components;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Chat;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.FirebaseFirestore;

public class ChatListAdapter extends RecyclerView.Adapter<ChatListAdapter.ViewHolder> {

    private List<Chat> chats;
    private Context context;
    private OnChatClickListener listener;

    public interface OnChatClickListener {
        void onChatClick(Chat chat);
    }

    public ChatListAdapter(List<Chat> chats, Context context, OnChatClickListener listener) {
        this.chats = chats;
        this.context = context;
        this.listener = listener;
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_chat, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Chat chat = chats.get(position);

        // Hiển thị tên
        holder.tvName.setText(chat.friendName);
        if (chat.friendPhoto != null && !chat.friendPhoto.isEmpty()) {
            Glide.with(context).load(chat.friendPhoto).circleCrop().into(holder.ivAvatar);
            holder.tvInitial.setVisibility(View.GONE);
        } else {
            holder.ivAvatar.setImageDrawable(null);
            holder.tvInitial.setVisibility(View.VISIBLE);
            holder.tvInitial.setText(chat.friendName != null && !chat.friendName.isEmpty() ? chat.friendName.substring(0, 1).toUpperCase() : "?");
        }
        // 2. Lắng nghe cập nhật Realtime từ Server (Để fix lỗi đổi tên)
        FirebaseFirestore.getInstance().collection("users").document(chat.friendId)
            .addSnapshotListener((doc, e) -> {
                if (e != null || doc == null || !doc.exists()) return;
                // Lấy tên và ảnh mới nhất
                String newName = doc.getString("displayName");
                String newPhoto = doc.getString("photoUrl");
                // Cập nhật giao diện ngay lập tức
                if (newName != null && !newName.isEmpty()) {
                    holder.tvName.setText(newName);
                }
        
                if (newPhoto != null && !newPhoto.isEmpty()) {
                    Glide.with(context).load(newPhoto).circleCrop().into(holder.ivAvatar);
                    holder.tvInitial.setVisibility(View.GONE);
                }
            });

        // Fetch friend's active status
        FirebaseFirestore.getInstance()
            .collection("users")
            .document(chat.friendId)
            .addSnapshotListener((doc, e) -> {
                if (e != null || doc == null || !doc.exists()) return;

                Boolean friendStatusEnabled = doc.getBoolean("isActiveStatusEnabled");
                Timestamp lastActive = doc.getTimestamp("lastActive");
                
                // Default to true if not set
                boolean isFriendEnabled = friendStatusEnabled == null || friendStatusEnabled;

                if (isFriendEnabled && lastActive != null) {
                    long now = System.currentTimeMillis();
                    long lastActiveTime = lastActive.toDate().getTime();
                    long diff = now - lastActiveTime;
                    
                    boolean isOnline = diff < (5 * 60 * 1000); // 5 minutes

                    if (isOnline) {
                        // Active Now
                        if (holder.vActiveIndicator != null) {
                            holder.vActiveIndicator.setVisibility(View.VISIBLE);
                        }
                        holder.tvLastMessage.setText(context.getString(R.string.active_now));
                        holder.tvLastMessage.setTextColor(0xFF4CAF50); // Green
                        holder.tvLastMessage.setTypeface(null, android.graphics.Typeface.BOLD);
                    } else {
                        // Active ... ago
                        if (holder.vActiveIndicator != null) {
                            holder.vActiveIndicator.setVisibility(View.GONE);
                        }
                        String timeAgo = formatTimeAgo(diff);
                        holder.tvLastMessage.setText(context.getString(R.string.active_ago, timeAgo));
                        holder.tvLastMessage.setTextColor(0xFF888888); // Gray
                        holder.tvLastMessage.setTypeface(null, android.graphics.Typeface.NORMAL);
                    }
                } else {
                    // Fallback to last message if status disabled or unknown
                     if (holder.vActiveIndicator != null) {
                        holder.vActiveIndicator.setVisibility(View.GONE);
                    }
                    if (chat.lastMessage != null && !chat.lastMessage.isEmpty()) {
                        holder.tvLastMessage.setText(chat.lastMessage);
                        holder.tvLastMessage.setTextColor(0xFFAAAAAA);
                        holder.tvLastMessage.setTypeface(null, android.graphics.Typeface.NORMAL);
                    } else {
                        holder.tvLastMessage.setText(context.getString(R.string.no_reply_yet));
                        holder.tvLastMessage.setTextColor(0xFF888888);
                        holder.tvLastMessage.setTypeface(null, android.graphics.Typeface.NORMAL);
                    }
                }
            });
            
        holder.itemView.setOnClickListener(v -> listener.onChatClick(chat));
    }

    @Override
    public int getItemCount() {
        return chats.size();
    }

    private String formatTimeAgo(long diff) {
        long seconds = diff / 1000;
        long minutes = seconds / 60;
        long hours = minutes / 60;
        long days = hours / 24;

        if (minutes < 1) {
            return context.getString(R.string.just_now);
        } else if (minutes < 60) {
            return context.getString(R.string.minutes_ago, minutes);
        } else if (hours < 24) {
            return context.getString(R.string.hours_ago, hours);
        } else {
            return context.getString(R.string.days_ago, days);
        }
    }
    
    private String formatTime(Date date) {
        long diff = System.currentTimeMillis() - date.getTime();
        long days = diff / (1000 * 60 * 60 * 24);

        if (days < 1) {
            SimpleDateFormat sdf = new SimpleDateFormat("HH:mm", Locale.getDefault());
            return sdf.format(date);
        } else if (days < 7) {
            return context.getString(R.string.days_ago, days);
        } else if (days < 30) {
            long weeks = days / 7;
            return context.getString(R.string.weeks_ago, weeks);
        } else if (days < 365) {
            SimpleDateFormat sdf = new SimpleDateFormat(context.getString(R.string.date_format_short_pattern), Locale.getDefault());
            return sdf.format(date);
        } else {
            SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
            return sdf.format(date);
        }
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivAvatar;
        TextView tvName, tvLastMessage, tvTime, tvInitial;
        View vActiveIndicator;
        ViewHolder(View itemView) {
            super(itemView);
            ivAvatar = itemView.findViewById(R.id.ivAvatar);
            tvName = itemView.findViewById(R.id.tvName);
            tvLastMessage = itemView.findViewById(R.id.tvLastMessage);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvInitial = itemView.findViewById(R.id.tvInitial);
            vActiveIndicator = itemView.findViewById(R.id.vActiveIndicator);
        }
    }
}