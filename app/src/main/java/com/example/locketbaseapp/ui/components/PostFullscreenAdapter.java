package com.example.locketbaseapp.ui.components;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.provider.MediaStore;
import android.view.LayoutInflater;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.PopupMenu;
import android.widget.TextView;
import android.widget.Toast;

import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Post;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class PostFullscreenAdapter extends RecyclerView.Adapter<PostFullscreenAdapter.ViewHolder> {

    private List<Post> posts;
    private Context context;
    private FirebaseFirestore db;
    private String currentUserId;

    public PostFullscreenAdapter(List<Post> posts, Context context) {
        this.posts = posts;
        this.context = context;
        this.db = FirebaseFirestore.getInstance();
        if (FirebaseAuth.getInstance().getCurrentUser() != null) {
            this.currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        }
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_post_fullscreen, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Post post = posts.get(position);

        // Load image (High Res)
        Glide.with(context)
                .load(post.imageUrl)
                .into(holder.ivPost);

        // Caption
        if (post.caption != null && !post.caption.isEmpty()) {
            holder.tvCaption.setText(post.caption);
            holder.tvCaption.setVisibility(View.VISIBLE);
        } else {
            holder.tvCaption.setVisibility(View.GONE);
        }

        // Time
        if (post.timestamp != null) {
            holder.tvTime.setText(getTimeAgo(post.timestamp.toDate()));
        }

        // Load User Info
        db.collection("users").document(post.userId).get()
                .addOnSuccessListener(doc -> {
                    if (doc.exists()) {
                        String displayName = doc.getString("displayName");
                        String photoUrl = doc.getString("photoUrl");
                        holder.tvUserName.setText(displayName != null ? displayName : "Unknown");
                        if (photoUrl != null && !photoUrl.isEmpty()) {
                            Glide.with(context).load(photoUrl).circleCrop().into(holder.ivUserAvatar);
                        } else {
                            holder.ivUserAvatar.setImageResource(R.drawable.ic_person_circle);
                        }
                    }
                });

        // More Options Menu
        holder.btnMoreOptions.setOnClickListener(v -> showPopupMenu(holder, post, position));
    }

    private void showPopupMenu(ViewHolder holder, Post post, int position) {
        PopupMenu popup = new PopupMenu(context, holder.btnMoreOptions);
        
        // Add Menu Items
        popup.getMenu().add(0, 1, 0, context.getString(R.string.save)); // Save
        if (currentUserId != null && currentUserId.equals(post.userId)) {
            popup.getMenu().add(0, 2, 0, context.getString(R.string.delete)); // Delete
        }

        popup.setOnMenuItemClickListener(item -> {
            switch (item.getItemId()) {
                case 1: // Save
                    checkAndSaveImage(holder, post);
                    return true;
                case 2: // Delete
                    deletePost(post, position);
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void checkAndSaveImage(ViewHolder holder, Post post) {
        if (post.isSecure) {
            Toast.makeText(context, "Cannot save image (Protected)", Toast.LENGTH_SHORT).show();
        } else {
            saveImageToGallery(holder);
        }
    }

    private void saveImageToGallery(ViewHolder holder) {
        if (holder.ivPost.getDrawable() == null) return;
        
        Bitmap bitmap = ((BitmapDrawable) holder.ivPost.getDrawable()).getBitmap();
        String savedImageURL = MediaStore.Images.Media.insertImage(
                context.getContentResolver(),
                bitmap,
                "Locket_" + System.currentTimeMillis(),
                "Image from LocketBaseApp"
        );

        if (savedImageURL != null) {
            Toast.makeText(context, "Saved to Gallery!", Toast.LENGTH_SHORT).show();
        } else {
            Toast.makeText(context, "Error saving image", Toast.LENGTH_SHORT).show();
        }
    }

    private void deletePost(Post post, int position) {
        db.collection("posts").document(post.postId).delete()
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(context, "Deleted", Toast.LENGTH_SHORT).show();
                    posts.remove(position);
                    notifyItemRemoved(position);
                    notifyItemRangeChanged(position, posts.size());
                })
                .addOnFailureListener(e -> Toast.makeText(context, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    @Override
    public int getItemCount() {
        return posts.size();
    }

    private String getTimeAgo(Date date) {
        long diff = System.currentTimeMillis() - date.getTime();
        long seconds = TimeUnit.MILLISECONDS.toSeconds(diff);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(diff);
        long hours = TimeUnit.MILLISECONDS.toHours(diff);
        long days = TimeUnit.MILLISECONDS.toDays(diff);

        if (seconds < 60) return "Just now";
        else if (minutes < 60) return minutes + "m ago";
        else if (hours < 24) return hours + "h ago";
        else if (days < 7) return days + "d ago";
        else {
             SimpleDateFormat sdf = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
             return sdf.format(date);
        }
    }

    private void sendReaction(Post post, String emoji) {
        // Placeholder
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivPost, ivUserAvatar;
        TextView tvUserName, tvTime, tvCaption;
        TextView btnReaction1, btnReaction2, btnReaction3;
        // ImageButton btnMoreReactions; 
        ImageButton btnMoreOptions; // New Action Button

        ViewHolder(View itemView) {
            super(itemView);
            ivPost = itemView.findViewById(R.id.ivPost);
            ivUserAvatar = itemView.findViewById(R.id.ivUserAvatar);
            tvUserName = itemView.findViewById(R.id.tvUserName);
            tvTime = itemView.findViewById(R.id.tvTime);
            tvCaption = itemView.findViewById(R.id.tvCaption);
            btnReaction1 = itemView.findViewById(R.id.btnReaction1);
            btnReaction2 = itemView.findViewById(R.id.btnReaction2);
            btnReaction3 = itemView.findViewById(R.id.btnReaction3);
            btnMoreOptions = itemView.findViewById(R.id.btnMoreOptions);
        }
    }
}