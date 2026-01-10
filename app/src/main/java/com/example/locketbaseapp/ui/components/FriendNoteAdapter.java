package com.example.locketbaseapp.ui.components;

import android.content.Context;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.ui.note.CreateNoteActivity;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.ui.note.ViewNoteActivity;
import com.example.locketbaseapp.model.User;

import java.util.List;

public class FriendNoteAdapter extends RecyclerView.Adapter<FriendNoteAdapter.NoteViewHolder> {

    private List<User> friendList; // List đã bao gồm bản thân ở vị trí 0
    private Context context;
    private String currentUserId;

    // Time limit: 24h
    private static final long ONE_DAY_MILLIS = 24 * 60 * 60 * 1000;

    public FriendNoteAdapter(List<User> friendList, Context context, String currentUserId) {
        this.friendList = friendList;
        this.context = context;
        this.currentUserId = currentUserId;
    }

    @NonNull
    @Override
    public NoteViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_friend_note, parent, false);
        return new NoteViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull NoteViewHolder holder, int position) {
        User user = friendList.get(position);
        boolean isMe = user.getUid().equals(currentUserId);

        // Reset views
        holder.tvNoteBubble.setVisibility(View.GONE);
        holder.containerAddNote.setVisibility(View.GONE);
        holder.viewOnlineStatus.setVisibility(View.GONE);

        // 1. Tên hiển thị
        if (isMe) {
            holder.tvName.setText(context.getString(R.string.create_note));
            // Hiển thị nút "+" nếu là mình
            holder.containerAddNote.setVisibility(View.VISIBLE);
        } else {
            holder.tvName.setText(getShortName(user.getDisplayName()));
        }

        // 2. Avatar
        if (user.getPhotoUrl() != null && !user.getPhotoUrl().isEmpty()) {
            Glide.with(context)
                    .load(user.getPhotoUrl())
                    .placeholder(R.drawable.ic_launcher_background)
                    .into(holder.imgAvatar);
        } else {
            holder.imgAvatar.setImageResource(R.drawable.ic_launcher_background);
        }

        // 3. Logic hiển thị Note (Kiểm tra hết hạn & Quyền riêng tư)
        if (user.noteContent != null && !user.noteContent.isEmpty() && user.noteTimestamp != null) {
            long now = System.currentTimeMillis();
            long noteTime = user.noteTimestamp.toDate().getTime();

            // Logic hết hạn (Duration)
            long durationMillis = user.noteDuration <= 0 ? (24 * 60 * 60 * 1000L) : (user.noteDuration * 60 * 60 * 1000L);
            boolean isExpired = (now - noteTime) >= durationMillis;
            
            // Logic quyền xem (Audience)
            boolean canView = true;
            if (!isMe) {
                 if (user.noteAudience == 2) { // Riêng tư
                     canView = false;
                 } else if (user.noteAudience == 1) { // Custom
                     if (user.noteVisibleTo == null || !user.noteVisibleTo.contains(currentUserId)) {
                         canView = false;
                     }
                 }
            }

            if (!isExpired && canView) {
                // Còn hạn và có quyền xem -> Hiển thị
                holder.tvNoteBubble.setText(user.noteContent);
                holder.tvNoteBubble.setVisibility(View.VISIBLE);
                
                // Nếu đang hiển thị Note, ẩn dấu cộng đi (cho đẹp)
                if(isMe) holder.containerAddNote.setVisibility(View.GONE);
            } else {
                // Hết hạn hoặc không có quyền -> Ẩn
                holder.tvNoteBubble.setVisibility(View.GONE);
                if(isMe) holder.containerAddNote.setVisibility(View.VISIBLE);
            }
        } else {
             // Không có note -> Ẩn
             holder.tvNoteBubble.setVisibility(View.GONE);
             if(isMe) holder.containerAddNote.setVisibility(View.VISIBLE);
        }

        // 4. Logic hiển thị Online Status (Chỉ hiển thị cho BẠN BÈ, không phải bản thân)
        if (!isMe && user.isOnline && user.isActiveStatusEnabled) {
             holder.viewOnlineStatus.setVisibility(View.VISIBLE);
        }

        // 5. Sự kiện Click
        holder.itemView.setOnClickListener(v -> {
            if (isMe) {
                // Mở màn hình tạo note
                Intent intent = new Intent(context, CreateNoteActivity.class);
                if (user.noteContent != null) {
                    intent.putExtra("CURRENT_NOTE", user.noteContent);
                }
                context.startActivity(intent);
            } else {
                // Click vào bạn bè -> Xem Note (nếu có note đang hiển thị), hoặc mở Chat
                if (holder.tvNoteBubble.getVisibility() == View.VISIBLE) {
                    Intent intent = new Intent(context, ViewNoteActivity.class);
                    intent.putExtra("friendId", user.getUid());
                    intent.putExtra("friendName", user.getDisplayName());
                    intent.putExtra("friendPhoto", user.getPhotoUrl());
                    intent.putExtra("noteContent", user.noteContent);
                    // Pass timestamp as long
                    if (user.noteTimestamp != null) {
                         intent.putExtra("noteTimestamp", user.noteTimestamp.toDate().getTime());
                    }
                    context.startActivity(intent);
                } else {
                   // Mở chat với người này
                   Intent intent = new Intent(context, com.example.locketbaseapp.ui.feed.chat.ChatActivity.class);
                   intent.putExtra("friendId", user.getUid());
                   intent.putExtra("friendName", user.getDisplayName());
                   intent.putExtra("friendPhoto", user.getPhotoUrl());
                   context.startActivity(intent);
                }
            }
        });
    }

    private String getShortName(String fullName) {
        if (fullName == null) return "User";
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length > 0) return parts[parts.length - 1]; // Lấy tên cuối
        return fullName;
    }

    @Override
    public int getItemCount() {
        return friendList.size();
    }

    public static class NoteViewHolder extends RecyclerView.ViewHolder {
        ImageView imgAvatar;
        TextView tvName, tvNoteBubble;
        FrameLayout containerAddNote;
        View viewOnlineStatus;

        public NoteViewHolder(@NonNull View itemView) {
            super(itemView);
            imgAvatar = itemView.findViewById(R.id.imgAvatar);
            tvName = itemView.findViewById(R.id.tvName);
            tvNoteBubble = itemView.findViewById(R.id.tvNoteBubble);
            containerAddNote = itemView.findViewById(R.id.containerAddNote);
            viewOnlineStatus = itemView.findViewById(R.id.viewOnlineStatus);
        }
    }
}
