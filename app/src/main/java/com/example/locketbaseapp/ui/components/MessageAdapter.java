package com.example.locketbaseapp.ui.components;

import android.graphics.Typeface;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.recyclerview.widget.RecyclerView;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Message;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import android.widget.ImageView;
import com.bumptech.glide.Glide;

public class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MessageViewHolder> {

    private static final long ONE_HOUR_MS = 60 * 1000;

    private List<Message> messages;
    private String currentUserId;
    private OnMessageLongClickListener longClickListener;

    // Interface for long-press callback
    public interface OnMessageLongClickListener {
        void onMessageLongClick(Message message, View view);
    }

    public MessageAdapter(List<Message> messages, String currentUserId) {
        this.messages = messages;
        this.currentUserId = currentUserId;
        setHasStableIds(true);
    }

    public void setOnMessageLongClickListener(OnMessageLongClickListener listener) {
        this.longClickListener = listener;
    }
    
    @Override
    public long getItemId(int position) {
        Message message = messages.get(position);
        if (message.messageId != null) {
            return message.messageId.hashCode();
        }
        return position;
    }

    private boolean shouldShowTimestamp(int position) {
        if (position == 0) {
            return true;
        }

        Message current = messages.get(position);
        Message previous = messages.get(position - 1);

        if (current.timestamp == null || previous.timestamp == null) {
            return false;
        }

        long diff = current.timestamp.toDate().getTime() - previous.timestamp.toDate().getTime();
        return diff > ONE_HOUR_MS;
    }

    @Override
    public MessageViewHolder onCreateViewHolder(ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message, parent, false);
        return new MessageViewHolder(view);
    }

    @Override
    public void onBindViewHolder(MessageViewHolder holder, int position) {
        Message message = messages.get(position);
        boolean showTimestamp = shouldShowTimestamp(position);
        holder.bind(message, currentUserId, longClickListener, showTimestamp);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    static class MessageViewHolder extends RecyclerView.ViewHolder {
        TextView tvMessage, tvStatus, tvReactions, tvTimer, tvHeaderTimestamp;
        LinearLayout messageContainer;
        ImageView ivMessageImage;
        View cvReplyPreview;
        ImageView ivReplyImage;
        TextView tvImageTimestamp;
        
        // Quick Reply Overlay Views
        View layoutQuickReplyOverlay;
        ImageView ivOverlayAvatar;
        TextView tvOverlayName, tvOverlayTime;

        MessageViewHolder(View itemView) {
            super(itemView);
            tvMessage = itemView.findViewById(R.id.tvMessage);
            ivMessageImage = itemView.findViewById(R.id.ivMessageImage);
            tvStatus = itemView.findViewById(R.id.tvStatus);
            tvReactions = itemView.findViewById(R.id.tvReactions);
            tvTimer = itemView.findViewById(R.id.tvTimer);
            messageContainer = itemView.findViewById(R.id.messageContainer);
            tvHeaderTimestamp = itemView.findViewById(R.id.tvHeaderTimestamp);
            cvReplyPreview = itemView.findViewById(R.id.cvReplyPreview);
            ivReplyImage = itemView.findViewById(R.id.ivReplyImage);
            tvImageTimestamp = itemView.findViewById(R.id.tvImageTimestamp);
            
            // Find overlay views
            layoutQuickReplyOverlay = itemView.findViewById(R.id.layoutQuickReplyOverlay);
            ivOverlayAvatar = itemView.findViewById(R.id.ivOverlayAvatar);
            tvOverlayName = itemView.findViewById(R.id.tvOverlayName);
            tvOverlayTime = itemView.findViewById(R.id.tvOverlayTime);
        }

        void bind(Message message, String currentUserId, OnMessageLongClickListener listener, boolean showTimestamp) {
            // TIMESTAMP HEADER LOGIC
            if (showTimestamp) {
                tvHeaderTimestamp.setVisibility(View.VISIBLE);
                if (message.timestamp != null) {
                    tvHeaderTimestamp.setText(formatTimestamp(message.timestamp.toDate()));
                } else {
                    tvHeaderTimestamp.setText(itemView.getContext().getString(R.string.just_now));
                }
            } else {
                tvHeaderTimestamp.setVisibility(View.GONE);
            }

            boolean isSentByMe = message.senderId.equals(currentUserId);
            
            LinearLayout.LayoutParams params = (LinearLayout.LayoutParams) messageContainer.getLayoutParams();

            // RECALLED MESSAGE UI
            if (message.isRecalled()) {
                String recalledText = isSentByMe 
                    ? itemView.getContext().getString(R.string.message_revoked_by_you)
                    : itemView.getContext().getString(R.string.message_revoked_by_user);
                
                tvMessage.setText(recalledText);
                tvMessage.setTypeface(null, Typeface.ITALIC);
                tvMessage.setTextColor(0xFF999999);
                tvStatus.setVisibility(View.GONE);
                tvReactions.setVisibility(View.GONE);
                tvTimer.setVisibility(View.GONE);
                ivMessageImage.setVisibility(View.GONE);
                if (cvReplyPreview != null) cvReplyPreview.setVisibility(View.GONE);
                tvMessage.setVisibility(View.VISIBLE);
                if (tvImageTimestamp != null) tvImageTimestamp.setVisibility(View.GONE);
                if (layoutQuickReplyOverlay != null) layoutQuickReplyOverlay.setVisibility(View.GONE);
                
                if (isSentByMe) {
                    params.gravity = Gravity.END;
                    messageContainer.setBackgroundResource(R.drawable.bg_message_sent);
                    messageContainer.setPadding(48, 30, 48, 30);
                } else {
                    params.gravity = Gravity.START;
                    messageContainer.setBackgroundResource(R.drawable.bg_message_received);
                    messageContainer.setPadding(48, 30, 48, 30);
                }
                messageContainer.setLayoutParams(params);
                messageContainer.setOnLongClickListener(null);
                
            } else {
                // NORMAL MESSAGE UI
                tvMessage.setText(message.text);
                tvMessage.setTypeface(null, Typeface.NORMAL);
                
                // REPLY PREVIEW LOGIC
                if (message.replyPostId != null && !message.replyPostId.isEmpty() && cvReplyPreview != null && !message.isQuickReplyImage) {
                    cvReplyPreview.setVisibility(View.VISIBLE);
                    if (message.replyPostImageUrl != null) {
                        Glide.with(itemView.getContext())
                                .load(message.replyPostImageUrl)
                                .placeholder(R.drawable.ic_person_circle)
                                .into(ivReplyImage);
                    }
                } else if (cvReplyPreview != null) {
                    cvReplyPreview.setVisibility(View.GONE);
                }

                // STICKER / IMAGE LOGIC
                if (message.isQuickReplyImage) {
                    // Quick Reply Image Styling
                    ivMessageImage.setVisibility(View.VISIBLE);
                    tvMessage.setVisibility(View.GONE);
                    if (cvReplyPreview != null) cvReplyPreview.setVisibility(View.GONE);

                    ViewGroup.LayoutParams imgParams = ivMessageImage.getLayoutParams();
                    imgParams.width = 500; // Normal size
                    imgParams.height = 500;
                    ivMessageImage.setLayoutParams(imgParams);
                    
                    Glide.with(itemView.getContext())
                            .load(message.imageUrl)
                            .placeholder(R.drawable.ic_person_circle)
                            .transform(new com.bumptech.glide.load.resource.bitmap.CenterCrop(), new com.bumptech.glide.load.resource.bitmap.RoundedCorners(48))
                            .into(ivMessageImage);

                    // Hide Overlay (User requested to remove it)
                    if (layoutQuickReplyOverlay != null) {
                        layoutQuickReplyOverlay.setVisibility(View.GONE);
                    }

                } else {
                    // Text Message
                    ivMessageImage.setVisibility(View.GONE);
                    if (layoutQuickReplyOverlay != null) layoutQuickReplyOverlay.setVisibility(View.GONE);
                    
                    tvMessage.setVisibility(View.VISIBLE);
                    if (tvImageTimestamp != null) tvImageTimestamp.setVisibility(View.GONE);
                }

                if (isSentByMe) {
                    params.gravity = Gravity.END;
                    
                    if (!message.isQuickReplyImage) {
                         messageContainer.setBackgroundResource(R.drawable.bg_message_sent);
                         messageContainer.setPadding(48, 30, 48, 30);
                    } else {
                        // Image only: Remove background and padding
                        messageContainer.setBackground(null);
                        messageContainer.setPadding(0, 0, 0, 0);
                    }
                    
                    tvMessage.setTextColor(0xFF000000); // ✅ BLACK TEXT FOR SENT MESSAGES

                    String status = message.getStatus(currentUserId);
                    if (!status.isEmpty() && !message.isQuickReplyImage) {
                        tvStatus.setText(status);
                        tvStatus.setVisibility(View.VISIBLE);

                        if (status.equals("Đã xem")) {
                            tvStatus.setTextColor(0xFF4CAF50);
                        } else {
                            tvStatus.setTextColor(0xFFAAAAAA);
                        }
                    } else {
                        tvStatus.setVisibility(View.GONE);
                    }

                } else {
                    params.gravity = Gravity.START;
                    if (!message.isQuickReplyImage) {
                        messageContainer.setBackgroundResource(R.drawable.bg_message_received);
                        messageContainer.setPadding(48, 30, 48, 30);
                    } else {
                        // Image only: Remove background and padding
                        messageContainer.setBackground(null);
                        messageContainer.setPadding(0, 0, 0, 0);
                    }
                    tvMessage.setTextColor(0xFFFFFFFF); // ✅ WHITE TEXT FOR RECEIVED MESSAGES
                    tvStatus.setVisibility(View.GONE);
                }

                messageContainer.setLayoutParams(params);

                // REACTIONS DISPLAY
                if (message.reactions != null && !message.reactions.isEmpty()) {
                    Map<String, Integer> emojiCounts = new java.util.HashMap<>();
                    for (String emoji : message.reactions.values()) {
                        emojiCounts.put(emoji, emojiCounts.getOrDefault(emoji, 0) + 1);
                    }

                    StringBuilder reactionsText = new StringBuilder();
                    for (Map.Entry<String, Integer> entry : emojiCounts.entrySet()) {
                        String emoji = entry.getKey();
                        int count = entry.getValue();
                        reactionsText.append(emoji).append(" ").append(count).append("  ");
                    }
                    tvReactions.setText(reactionsText.toString().trim());
                    tvReactions.setVisibility(View.VISIBLE);
                } else {
                    tvReactions.setVisibility(View.GONE);
                }

                // SELF-DESTRUCT TIMER DISPLAY
                if (message.selfDestructDuration != null && message.selfDestructDuration > 0) {
                    if (message.expiresAt != null && message.expiresAt > 0) {
                        // Timer đã bắt đầu → Hiển thị countdown
                        long remainingMs = message.expiresAt - System.currentTimeMillis();
                        if (remainingMs > 0) {
                            String timerText = formatTimer(remainingMs);
                            tvTimer.setText("⏱️ " + timerText);
                            tvTimer.setVisibility(View.VISIBLE);
                        } else {
                            tvTimer.setVisibility(View.GONE);
                        }
                    } else {
                        // Timer chưa bắt đầu (người nhận chưa xem)
                        // Hiển thị label tĩnh
                        String durationText = formatDuration(message.selfDestructDuration);
                        tvTimer.setText("⏱️ " + durationText);
                        tvTimer.setVisibility(View.VISIBLE);
                    }
                } else {
                    tvTimer.setVisibility(View.GONE);
                }

                // LONG-PRESS LISTENER
                if (listener != null) {
                    messageContainer.setOnLongClickListener(v -> {
                        listener.onMessageLongClick(message, v);
                        return true;
                    });
                }
            }
        }

        private String formatTimestamp(Date date) {
            String pattern = itemView.getContext().getString(R.string.date_format_full_pattern);
            SimpleDateFormat sdf = new SimpleDateFormat(pattern, Locale.getDefault());
            return sdf.format(date);
        }
    }

    private static String formatTimer(long ms) {
        long seconds = ms / 1000;
        if (seconds < 60) {
            return seconds + "s";
        } else if (seconds < 3600) {
            return (seconds / 60) + "m";
        } else {
            return (seconds / 3600) + "h";
        }
    }
    
    private static String formatDuration(long durationMs) {
        long seconds = durationMs / 1000;
        if (seconds < 60) {
            return seconds + "s";
        } else if (seconds < 3600) {
            long minutes = seconds / 60;
            return minutes + "m";
        } else if (seconds < 86400) {
            long hours = seconds / 3600;
            return hours + "h";
        } else {
            long days = seconds / 86400;
            return days + "d";
        }
    }
}