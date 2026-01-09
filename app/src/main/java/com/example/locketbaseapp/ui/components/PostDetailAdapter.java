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
import com.example.locketbaseapp.model.Post;
import android.view.MenuItem;
import android.widget.ImageButton;
import android.widget.PopupMenu;
import android.widget.Toast;
import android.graphics.Bitmap;
import android.graphics.drawable.BitmapDrawable;
import android.provider.MediaStore;
import com.example.locketbaseapp.model.Post;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.List;

public class PostDetailAdapter extends RecyclerView.Adapter<PostDetailAdapter.ViewHolder> {

    private List<Post> posts;
    private Context context;
    private FirebaseFirestore db;
    private String currentUserId;

    public PostDetailAdapter(List<Post> posts, Context context, String currentUserId) {
        this.posts = posts;
        this.context = context;
        this.currentUserId = currentUserId;
        this.db = FirebaseFirestore.getInstance();
    }

    @Override
    public ViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(context).inflate(R.layout.item_post_fullscreen, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(ViewHolder holder, int position) {
        Post post = posts.get(position);

        // Hiển thị ảnh
        if (holder.ivPost != null) {
            holder.ivPost.setVisibility(View.VISIBLE);
            Glide.with(context)
                    .load(post.imageUrl)
                    .centerCrop()
                    .into(holder.ivPost);
        }

        // Hiển thị caption nếu có
        if (holder.tvCaption != null) {
            if (post.caption != null && !post.caption.isEmpty()) {
                holder.tvCaption.setText(post.caption);
                holder.tvCaption.setVisibility(View.VISIBLE);
            } else {
                holder.tvCaption.setVisibility(View.GONE);
            }
        }

        // Display Timestamp
        if (holder.tvTimestamp != null) {
            if (post.timestamp != null) {
                long now = System.currentTimeMillis();
                long time = post.timestamp.toDate().getTime();
                CharSequence ago = android.text.format.DateUtils.getRelativeTimeSpanString(time, now, android.text.format.DateUtils.MINUTE_IN_MILLIS);
                holder.tvTimestamp.setText(ago);
                holder.tvTimestamp.setVisibility(View.VISIBLE);
            } else {
                holder.tvTimestamp.setVisibility(View.GONE);
            }
        }

        // Load thông tin user (đồng bộ async)
        if (post.userId != null && !post.userId.isEmpty()) {
            db.collection("users").document(post.userId).get()
                    .addOnSuccessListener(doc -> {
                        if (doc.exists()) {
                            String displayName = doc.getString("displayName");
                            String photoUrl = doc.getString("photoUrl");

                            if (holder.tvUserName != null) {
                                holder.tvUserName.setText(displayName != null ? displayName : "Unknown");
                            }

                            if (holder.ivUserAvatar != null) {
                                if (photoUrl != null && !photoUrl.isEmpty()) {
                                    Glide.with(context)
                                            .load(photoUrl)
                                            .circleCrop()
                                            .into(holder.ivUserAvatar);
                                } else {
                                    holder.ivUserAvatar.setImageResource(R.drawable.ic_person_circle);
                                }
                            }
                        }
                    });
        }
        // More Options Menu
        if (holder.btnMoreOptions != null) {
            holder.btnMoreOptions.setOnClickListener(v -> showPopupMenu(holder, post, position));
        }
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
                    showDeleteConfirmationDialog(post, position);
                    return true;
                default:
                    return false;
            }
        });
        popup.show();
    }

    private void showDeleteConfirmationDialog(Post post, int position) {
        new android.app.AlertDialog.Builder(context)
                .setTitle(context.getString(R.string.delete_post_confirm_title))
                .setMessage(context.getString(R.string.delete_post_confirm_message))
                .setPositiveButton(context.getString(R.string.delete), (dialog, which) -> {
                    deletePost(post, position);
                })
                .setNegativeButton(context.getString(R.string.cancel), null)
                .show();
    }

    private void checkAndSaveImage(ViewHolder holder, Post post) {
        if (post.isSecure) {
            Toast.makeText(context, "Cannot save image (Protected)", Toast.LENGTH_SHORT).show();
        } else {
            saveImageToGallery(holder);
        }
    }

    private void saveImageToGallery(ViewHolder holder) {
        if (holder.ivPost == null || holder.ivPost.getDrawable() == null) return;
        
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
                    if (position >= 0 && position < posts.size()) {
                        posts.remove(position);
                        notifyItemRemoved(position);
                        notifyItemRangeChanged(position, posts.size());
                    }
                })
                .addOnFailureListener(e -> Toast.makeText(context, "Error: " + e.getMessage(), Toast.LENGTH_SHORT).show());
    }

    @Override
    public int getItemCount() {
        return posts == null ? 0 : posts.size();
    }

    public Post getPostAt(int position) {
        if (posts != null && position >= 0 && position < posts.size()) {
            return posts.get(position);
        }
        return null;
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView ivPost, ivUserAvatar;
        TextView tvUserName, tvCaption, tvTimestamp;
        ImageButton btnMoreOptions;

        ViewHolder(View itemView) {
            super(itemView);
            ivPost = itemView.findViewById(R.id.ivPost);
            ivUserAvatar = itemView.findViewById(R.id.ivUserAvatar);
            tvUserName = itemView.findViewById(R.id.tvUserName);
            tvTimestamp = itemView.findViewById(R.id.tvTimestamp);
            tvCaption = itemView.findViewById(R.id.tvCaption);
            btnMoreOptions = itemView.findViewById(R.id.btnMoreOptions);
        }
    }
}
