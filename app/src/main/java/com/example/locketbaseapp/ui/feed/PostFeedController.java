package com.example.locketbaseapp.ui.feed;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import android.view.View;
import android.view.WindowManager;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.viewpager2.widget.ViewPager2;
import androidx.recyclerview.widget.RecyclerView;

import com.example.locketbaseapp.ui.profile.ProfileActivity;
import com.example.locketbaseapp.ui.calendar.CalendarActivity;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Post;
import com.example.locketbaseapp.ui.feed.chat.ChatListActivity;
import com.example.locketbaseapp.ui.components.EmojiBottomSheet;
import com.example.locketbaseapp.ui.components.PostDetailAdapter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.List;

import com.example.locketbaseapp.notification.NotificationHelper;

public class PostFeedController extends AppCompatActivity {

    private static final String TAG = "PostFeedController";
    private static final int REQUEST_CODE_POST_GRID = 999;

    private ViewPager2 viewPagerPosts;
    private PostDetailAdapter adapter;
    private List<Post> postList = new ArrayList<>();

    // Quick Reply UI
    private EditText etQuickReply;
    private android.widget.FrameLayout quickReplyOverlay;
    private View quickReplyDimBg;
    private EditText etQuickReplyInput;
    private ImageButton btnSendQuickReply;
    private View quickReplyInputContainer;

    private TextView tvEmptyStatus, btnReaction1, btnReaction2, btnReaction3;
    private ImageView btnMoreReactions;
    private ImageButton btnHistories;

    private TextView tvCenterLabel;
    private View btnCenterLayout;

    // Owner Reaction UI
    private TextView tvNoActivity;
    private androidx.recyclerview.widget.RecyclerView rvReactions;
    private android.widget.LinearLayout reactionButtonsLayout;
    private ReactionAdapter reactionAdapter;
    private List<Reaction> reactionList = new ArrayList<>();

    // Target post for widget redirect
    private Post mTargetPost = null;

    private ListenerRegistration reactionListener;
    private String currentUserAvatarUrl;
    
    // Keyboard handling
    private boolean isKeyboardVisible = false;

    private FirebaseFirestore db;
    private String currentUserId;
    private ListenerRegistration postListener;

    // Filter State
    private String currentFilterUserId = "ALL";
    private String currentFilterDisplayName;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_history);

        db = FirebaseFirestore.getInstance();
        currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        // Bind view
        viewPagerPosts = findViewById(R.id.viewPagerPosts);
        etQuickReply = findViewById(R.id.etQuickReply);
        tvEmptyStatus = findViewById(R.id.tvEmptyStatus);
        btnReaction1 = findViewById(R.id.btnReaction1);
        btnReaction2 = findViewById(R.id.btnReaction2);
        btnReaction3 = findViewById(R.id.btnReaction3);
        btnMoreReactions = findViewById(R.id.btnMoreReactions);
        btnHistories = findViewById(R.id.btnHistories);

        // Setup keyboard listener for quick reply overlay
        setupKeyboardListener();

        tvCenterLabel = findViewById(R.id.tvCenterLabel);
        btnCenterLayout = findViewById(R.id.btnCenterLayout);
        
        // Customize header cho History screen
        ImageView ivCenterIcon = findViewById(R.id.ivCenterIcon);
        ivCenterIcon.setImageResource(R.drawable.ic_arrow_down);
        tvCenterLabel.setText(getString(R.string.audience_everyone));

        // Owner UI
        tvNoActivity = findViewById(R.id.tvNoActivity);
        rvReactions = findViewById(R.id.rvReactions);
        reactionButtonsLayout = findViewById(R.id.reactionButtonsLayout);

        rvReactions.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this, androidx.recyclerview.widget.LinearLayoutManager.HORIZONTAL, false));
        reactionAdapter = new ReactionAdapter(reactionList);
        rvReactions.setAdapter(reactionAdapter);

        // Fetch current user avatar
        db.collection("users").document(currentUserId).get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                currentUserAvatarUrl = doc.getString("photoUrl");
            }
        });

        // Quick Reply Overlay Views
        quickReplyOverlay = findViewById(R.id.quickReplyOverlay);
        quickReplyDimBg = findViewById(R.id.quickReplyDimBg);
        etQuickReplyInput = findViewById(R.id.etQuickReplyInput);
        btnSendQuickReply = findViewById(R.id.btnSendQuickReply);
        quickReplyInputContainer = findViewById(R.id.quickReplyInputContainer);

        View btnChat = findViewById(R.id.btnChat);
        View btnSettings = findViewById(R.id.btnSettings);
        View btnCapture2 = findViewById(R.id.btnCapture2);

        // Setup ViewPager2
        adapter = new PostDetailAdapter(postList, this, currentUserId);
        viewPagerPosts.setAdapter(adapter);
        viewPagerPosts.setOrientation(ViewPager2.ORIENTATION_VERTICAL);

        // Đăng ký sự kiện lướt trang
        viewPagerPosts.registerOnPageChangeCallback(new ViewPager2.OnPageChangeCallback() {
            @Override
            public void onPageSelected(int position) {
                // Hàm này sẽ xử lý cả việc hiện reaction bar lẫn logic secure flag
                updateReactionBarForPost(position);
            }
        });

        // Reaction buttons
        btnReaction1.setOnClickListener(v -> sendReaction("🔥"));
        btnReaction2.setOnClickListener(v -> sendReaction("😍"));
        btnReaction3.setOnClickListener(v -> sendReaction("💛"));
        btnMoreReactions.setOnClickListener(v -> showEmojiBottomSheet());

        // Quick Reply Interactions
        etQuickReply.setOnClickListener(v -> showQuickReplyOverlay());
        quickReplyDimBg.setOnClickListener(v -> hideQuickReplyOverlay());
        btnSendQuickReply.setOnClickListener(v -> sendQuickReply());

        // Navigation listeners
        btnHistories.setOnClickListener(v -> {
            Intent intent = new Intent(PostFeedController.this, PostGridActivity.class);
            startActivityForResult(intent, REQUEST_CODE_POST_GRID);
        });

        btnChat.setOnClickListener(v -> {
            Intent intent = new Intent(PostFeedController.this, ChatListActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
        });

        btnSettings.setOnClickListener(v -> {
            Intent intent = new Intent(this, CalendarActivity.class);
            startActivity(intent);
            overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
        });

        btnCapture2.setOnClickListener(v -> {
            finish();
            overridePendingTransition(0, R.anim.slide_out_bottom);
        });

        // Swipe gestures - Down to dismiss, Left/Right to navigate
        android.view.GestureDetector gestureDetector = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffX = e2.getX() - e1.getX();
                float diffY = e2.getY() - e1.getY();
                
                // Swipe down - dismiss (only on first post)
                if (e1.getY() < e2.getY() && Math.abs(velocityY) > 1000 && Math.abs(diffY) > Math.abs(diffX)) {
                    if (viewPagerPosts.getCurrentItem() == 0) {
                        finish();
                        overridePendingTransition(0, R.anim.slide_out_bottom);
                        return true;
                    }
                }
                
                // Swipe left/right - navigate screens
                if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > 100 && Math.abs(velocityX) > 100) {
                    if (diffX > 0) {
                        // Swipe right -> Calendar
                        openCalendar();
                        return true;
                    } else {
                        // Swipe left -> Chat
                        openChatList();
                        return true;
                    }
                }
                return false;
            }
        });

        viewPagerPosts.setOnTouchListener((v, event) -> gestureDetector.onTouchEvent(event));
        findViewById(android.R.id.content).setOnTouchListener((v, event) -> gestureDetector.onTouchEvent(event));

        View child = viewPagerPosts.getChildAt(0);
        if (child instanceof RecyclerView) {
            child.setOnTouchListener((v, event) -> gestureDetector.onTouchEvent(event));
        }

        btnCenterLayout.setOnClickListener(v -> showFilterPopup(v));

        // Handle Back Press
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                finish();
                overridePendingTransition(0, R.anim.slide_out_bottom);
            }
        });

        // Handle Widget Intent
        String targetPostId = getIntent().getStringExtra("target_post_id");

        if (targetPostId != null) {
            loadSpecificPost(targetPostId);
        } else {
            loadPosts();
            checkIncomingReaction();
        }
    }

    // --- Logic Load Post ---
    private void loadSpecificPost(String postId) {
        db.collection("posts").document(postId).get()
                .addOnSuccessListener(doc -> {
                    Post targetPost = doc.toObject(Post.class);
                    if (targetPost != null) {
                        targetPost.postId = doc.getId();

                        // 1. Pin post from widget
                        this.mTargetPost = targetPost;

                        // 2. Display immediately
                        postList.clear();
                        postList.add(targetPost);
                        adapter.notifyDataSetChanged();

                        // 3. Load rest of feed
                        loadPosts();
                        checkIncomingReaction();
                    } else {
                        Toast.makeText(this, getString(R.string.post_not_exist), Toast.LENGTH_SHORT).show();
                        loadPosts();
                    }
                })
                .addOnFailureListener(e -> loadPosts());
    }

    private void checkIncomingReaction() {
        if (getIntent() != null && getIntent().hasExtra("reaction_emoji")) {
            String emoji = getIntent().getStringExtra("reaction_emoji");
            showFallingReaction(emoji);
        }
    }

    private void showFallingReaction(String emoji) {
        TextView reactionView = new TextView(this);
        reactionView.setText(emoji);
        reactionView.setTextSize(40);

        android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
        );
        params.gravity = android.view.Gravity.TOP | android.view.Gravity.CENTER_HORIZONTAL;
        params.topMargin = 100;

        addContentView(reactionView, params);

        reactionView.setTranslationY(-200);
        reactionView.animate()
                .translationY(1000)
                .alpha(0f)
                .setDuration(2000)
                .withEndAction(() -> ((android.view.ViewGroup) reactionView.getParent()).removeView(reactionView))
                .start();
    }

    private void showQuickReplyOverlay() {
        quickReplyOverlay.setVisibility(View.VISIBLE);
        etQuickReplyInput.requestFocus();
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        imm.showSoftInput(etQuickReplyInput, android.view.inputmethod.InputMethodManager.SHOW_IMPLICIT);
    }

    private void hideQuickReplyOverlay() {
        quickReplyOverlay.setVisibility(View.GONE);
        etQuickReplyInput.setText("");
        android.view.inputmethod.InputMethodManager imm = (android.view.inputmethod.InputMethodManager) getSystemService(android.content.Context.INPUT_METHOD_SERVICE);
        imm.hideSoftInputFromWindow(etQuickReplyInput.getWindowToken(), 0);
    }

    private void sendQuickReply() {
        String text = etQuickReplyInput.getText().toString().trim();
        if (text.isEmpty()) return;

        int position = viewPagerPosts.getCurrentItem();
        if (position < 0 || position >= postList.size()) return;
        Post post = postList.get(position);

        String otherUserId = post.userId;
        if (otherUserId == null || otherUserId.isEmpty()) return;

        String chatId;
        if (currentUserId.compareTo(otherUserId) < 0) {
            chatId = currentUserId + "_" + otherUserId;
        } else {
            chatId = otherUserId + "_" + currentUserId;
        }

        com.example.locketbaseapp.model.Message imageMessage = new com.example.locketbaseapp.model.Message();
        imageMessage.senderId = currentUserId;
        imageMessage.timestamp = com.google.firebase.Timestamp.now();
        imageMessage.isRead = false;
        imageMessage.isQuickReplyImage = true;
        imageMessage.imageUrl = post.imageUrl;

        db.collection("chats").document(chatId).collection("messages").add(imageMessage);

        com.example.locketbaseapp.model.Message textMessage = new com.example.locketbaseapp.model.Message();
        textMessage.senderId = currentUserId;
        textMessage.text = text;
        textMessage.timestamp = com.google.firebase.Timestamp.now();
        textMessage.isRead = false;

        db.collection("chats").document(chatId).collection("messages")
                .add(textMessage)
                .addOnSuccessListener(docRef -> {
                    Toast.makeText(this, getString(R.string.message_sent_toast), Toast.LENGTH_SHORT).show();
                    hideQuickReplyOverlay();

                    java.util.Map<String, Object> chatUpdates = new java.util.HashMap<>();
                    chatUpdates.put("lastMessage", text);
                    chatUpdates.put("lastMessageTime", textMessage.timestamp);
                    chatUpdates.put("participants", java.util.Arrays.asList(currentUserId, otherUserId));

                    db.collection("chats").document(chatId).set(chatUpdates, com.google.firebase.firestore.SetOptions.merge());
                    
                    // Send notification for reply to post
                    NotificationHelper.notifyNewMessage(this, otherUserId, chatId, text);
                })
                .addOnFailureListener(e -> Toast.makeText(this, getString(R.string.send_failed), Toast.LENGTH_SHORT).show());
    }

    private void loadPosts() {
        Log.d(TAG, "Loading posts for user: " + currentUserId + ", filter: " + currentFilterUserId);

        if (postListener != null) postListener.remove();

        Query query;
        if ("ALL".equals(currentFilterUserId)) {
            query = db.collection("posts")
                    .whereArrayContains("visibleTo", currentUserId)
                    .orderBy("timestamp", Query.Direction.DESCENDING);
        } else if (currentUserId.equals(currentFilterUserId)) {
            query = db.collection("posts")
                    .whereEqualTo("userId", currentUserId)
                    .orderBy("timestamp", Query.Direction.DESCENDING);
        } else {
            query = db.collection("posts")
                    .whereEqualTo("userId", currentFilterUserId)
                    .whereArrayContains("visibleTo", currentUserId)
                    .orderBy("timestamp", Query.Direction.DESCENDING);
        }

        postListener = query.addSnapshotListener((snapshots, error) -> {
            if (error != null) {
                Log.e(TAG, "Error loading posts", error);
                if (error.getMessage() != null && error.getMessage().contains("requires an index")) {
                    Toast.makeText(this, getString(R.string.missing_index_logcat), Toast.LENGTH_LONG).show();
                }
                return;
            }

            List<Post> incomingPosts = new ArrayList<>();
            if (snapshots != null) {
                for (DocumentSnapshot doc : snapshots.getDocuments()) {
                    Post post = doc.toObject(Post.class);
                    if (post != null) {
                        post.postId = doc.getId();
                        incomingPosts.add(post);
                    }
                }
            }

            postList.clear();

            if (mTargetPost != null) {
                postList.add(mTargetPost);
                for (Post p : incomingPosts) {
                    if (!p.postId.equals(mTargetPost.postId)) {
                        postList.add(p);
                    }
                }
            } else {
                postList.addAll(incomingPosts);
            }

            adapter.notifyDataSetChanged();

            if (postList.isEmpty()) {
                showEmptyState();
            } else {
                hideEmptyState();
                updateReactionBarForPost(viewPagerPosts.getCurrentItem());
            }
        });
    }

    private void showEmptyState() {
        tvEmptyStatus.setVisibility(View.VISIBLE);
        etQuickReply.setVisibility(View.GONE);
        btnReaction1.setVisibility(View.GONE);
        btnReaction2.setVisibility(View.GONE);
        btnReaction3.setVisibility(View.GONE);
        btnMoreReactions.setVisibility(View.GONE);
    }

    private void hideEmptyState() {
        tvEmptyStatus.setVisibility(View.GONE);
        etQuickReply.setVisibility(View.VISIBLE);
        btnReaction1.setVisibility(View.VISIBLE);
        btnReaction2.setVisibility(View.VISIBLE);
        btnReaction3.setVisibility(View.VISIBLE);
        btnMoreReactions.setVisibility(View.VISIBLE);
    }

    //No screenshot
    private void updateReactionBarForPost(int position) {
        if (position < 0 || position >= postList.size()) {
            showEmptyState();
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
            return;
        }

        Post currentPost = postList.get(position);

        //Turn on flag if secured
        if (currentPost.isSecure) {
            getWindow().setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE);
        } else {
            getWindow().clearFlags(WindowManager.LayoutParams.FLAG_SECURE);
        }


        boolean isOwner = currentPost.userId != null &&
                currentPost.userId.trim().equals(currentUserId.trim());

        if (isOwner) {
            tvEmptyStatus.setVisibility(View.GONE);
            etQuickReply.setVisibility(View.GONE);
            reactionButtonsLayout.setVisibility(View.GONE);
            loadReactionsForPost(currentPost.postId);
        } else {
            hideEmptyState();
            tvNoActivity.setVisibility(View.GONE);
            rvReactions.setVisibility(View.GONE);
            reactionButtonsLayout.setVisibility(View.VISIBLE);
            etQuickReply.setVisibility(View.VISIBLE);
        }
    }

    private void loadReactionsForPost(String postId) {
        if (reactionListener != null) reactionListener.remove();

        reactionListener = db.collection("posts").document(postId).collection("reactions")
                .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) return;

                    reactionList.clear();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Reaction r = doc.toObject(Reaction.class);
                            reactionList.add(r);
                        }
                    }
                    reactionAdapter.notifyDataSetChanged();

                    if (reactionList.isEmpty()) {
                        tvNoActivity.setVisibility(View.VISIBLE);
                        rvReactions.setVisibility(View.GONE);
                    } else {
                        tvNoActivity.setVisibility(View.GONE);
                        rvReactions.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void sendReaction(String emoji) {
        int currentPosition = viewPagerPosts.getCurrentItem();
        if (currentPosition < 0 || currentPosition >= postList.size()) return;

        Post currentPost = postList.get(currentPosition);
        Log.d(TAG, "Send reaction " + emoji + " to post " + currentPost.postId);

        showFloatingReaction(emoji);

        java.util.Map<String, Object> reactionData = new java.util.HashMap<>();
        reactionData.put("userId", currentUserId);
        reactionData.put("emoji", emoji);
        reactionData.put("userAvatar", currentUserAvatarUrl);
        reactionData.put("timestamp", com.google.firebase.Timestamp.now());

        db.collection("posts").document(currentPost.postId).collection("reactions")
                .add(reactionData)
                .addOnSuccessListener(docRef -> {
                    Log.d(TAG, "Reaction sent");
                    // Send notification to post owner
                    NotificationHelper.notifyReaction(this, currentPost.postId, currentPost.userId, currentPost.imageUrl, emoji);
                })
                .addOnFailureListener(e -> Log.e(TAG, "Reaction failed", e));
    }

    private void showFloatingReaction(String emoji) {
        for (int i = 0; i < 8; i++) {
            TextView reactionView = new TextView(this);
            reactionView.setText(emoji);
            reactionView.setTextSize(30 + new java.util.Random().nextInt(20));

            android.widget.FrameLayout.LayoutParams params = new android.widget.FrameLayout.LayoutParams(
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT,
                    android.widget.FrameLayout.LayoutParams.WRAP_CONTENT
            );
            params.gravity = android.view.Gravity.BOTTOM | android.view.Gravity.CENTER_HORIZONTAL;
            params.bottomMargin = 200;

            int offset = new java.util.Random().nextInt(400) - 200;
            reactionView.setTranslationX(offset);

            addContentView(reactionView, params);

            reactionView.animate()
                    .translationY(-1500 - new java.util.Random().nextInt(500))
                    .alpha(0f)
                    .setDuration(1500 + new java.util.Random().nextInt(500))
                    .setStartDelay(new java.util.Random().nextInt(300))
                    .withEndAction(() -> ((android.view.ViewGroup) reactionView.getParent()).removeView(reactionView))
                    .start();
        }
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (postListener != null) postListener.remove();
        if (reactionListener != null) reactionListener.remove();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        super.onActivityResult(requestCode, resultCode, data);

        if (requestCode == REQUEST_CODE_POST_GRID && resultCode == RESULT_OK && data != null) {
            int position = data.getIntExtra("postPosition", 0);
            if (position >= 0 && position < postList.size()) {
                viewPagerPosts.setCurrentItem(position, false);
            }
        }
    }

    public static class Reaction {
        public String userId;
        public String emoji;
        public String userAvatar;
        public com.google.firebase.Timestamp timestamp;
        public Reaction() {}
    }

    private class ReactionAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<ReactionAdapter.ViewHolder> {
        private List<Reaction> reactions;

        ReactionAdapter(List<Reaction> reactions) {
            this.reactions = reactions;
        }

        @androidx.annotation.NonNull
        @Override
        public ViewHolder onCreateViewHolder(@androidx.annotation.NonNull android.view.ViewGroup parent, int viewType) {
            View view = android.view.LayoutInflater.from(parent.getContext()).inflate(R.layout.item_reaction, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@androidx.annotation.NonNull ViewHolder holder, int position) {
            Reaction r = reactions.get(position);
            holder.tvEmoji.setText(r.emoji);
            if (r.userAvatar != null && !r.userAvatar.isEmpty()) {
                com.bumptech.glide.Glide.with(PostFeedController.this).load(r.userAvatar).circleCrop().into(holder.ivAvatar);
            } else {
                holder.ivAvatar.setImageResource(R.drawable.ic_person_circle);
            }
        }

        @Override
        public int getItemCount() { return reactions.size(); }

        class ViewHolder extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            ImageView ivAvatar;
            TextView tvEmoji;
            ViewHolder(View itemView) {
                super(itemView);
                ivAvatar = itemView.findViewById(R.id.ivAvatar);
                tvEmoji = itemView.findViewById(R.id.tvEmoji);
            }
        }
    }

    private void showFilterPopup(View anchorView) {
        View popupView = getLayoutInflater().inflate(R.layout.popup_filter_menu, null);

        final android.widget.PopupWindow popupWindow = new android.widget.PopupWindow(
                popupView,
                (int)(getResources().getDisplayMetrics().widthPixels * 0.6),
                android.view.ViewGroup.LayoutParams.WRAP_CONTENT,
                true
        );

        popupWindow.setBackgroundDrawable(new android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT));
        popupWindow.setElevation(10);

        androidx.recyclerview.widget.RecyclerView rvFilter = popupView.findViewById(R.id.rvFilterFriends);
        rvFilter.setLayoutManager(new androidx.recyclerview.widget.LinearLayoutManager(this));

        List<com.example.locketbaseapp.model.User> filterOptions = new ArrayList<>();

        com.example.locketbaseapp.model.User all = new com.example.locketbaseapp.model.User();
        all.userId = "ALL";
        all.displayName = getString(R.string.audience_everyone);
        filterOptions.add(all);

        com.example.locketbaseapp.model.User me = new com.example.locketbaseapp.model.User();
        me.userId = currentUserId;
        me.displayName = getString(R.string.label_me);
        filterOptions.add(me);

        FilterAdapter filterAdapter = new FilterAdapter(filterOptions, (userId, name) -> {
            currentFilterUserId = userId;
            currentFilterDisplayName = name;
            tvCenterLabel.setText(name);
            loadPosts();
            popupWindow.dismiss();
        });
        rvFilter.setAdapter(filterAdapter);

        db.collection("users").document(currentUserId).collection("friends").get()
                .addOnSuccessListener(snapshots -> {
                    for (DocumentSnapshot doc : snapshots) {
                        String friendId = doc.getId();
                        db.collection("users").document(friendId).get().addOnSuccessListener(userDoc -> {
                            com.example.locketbaseapp.model.User user = userDoc.toObject(com.example.locketbaseapp.model.User.class);
                            if (user != null) {
                                user.userId = friendId;
                                filterOptions.add(user);
                                filterAdapter.notifyDataSetChanged();
                            }
                        });
                    }
                });

        int popupWidth = (int)(getResources().getDisplayMetrics().widthPixels * 0.6);
        int xOffset = (anchorView.getWidth() - popupWidth) / 2;

        popupWindow.showAsDropDown(anchorView, xOffset, 0);
    }

    private static class FilterAdapter extends androidx.recyclerview.widget.RecyclerView.Adapter<FilterAdapter.ViewHolder> {
        private List<com.example.locketbaseapp.model.User> users;
        private OnFilterSelected listener;

        interface OnFilterSelected {
            void onSelect(String userId, String name);
        }

        FilterAdapter(List<com.example.locketbaseapp.model.User> users, OnFilterSelected listener) {
            this.users = users;
            this.listener = listener;
        }

        @androidx.annotation.NonNull
        @Override
        public ViewHolder onCreateViewHolder(@androidx.annotation.NonNull android.view.ViewGroup parent, int viewType) {
            android.widget.LinearLayout layout = new android.widget.LinearLayout(parent.getContext());
            layout.setOrientation(android.widget.LinearLayout.HORIZONTAL);
            layout.setPadding(32, 24, 32, 24);
            layout.setGravity(android.view.Gravity.CENTER_VERTICAL);
            layout.setLayoutParams(new androidx.recyclerview.widget.RecyclerView.LayoutParams(
                    android.view.ViewGroup.LayoutParams.MATCH_PARENT,
                    android.view.ViewGroup.LayoutParams.WRAP_CONTENT));

            ImageView ivAvatar = new ImageView(parent.getContext());
            ivAvatar.setId(View.generateViewId());
            android.widget.LinearLayout.LayoutParams params = new android.widget.LinearLayout.LayoutParams(80, 80);
            params.setMargins(0, 0, 24, 0);
            ivAvatar.setLayoutParams(params);
            layout.addView(ivAvatar);

            TextView tvName = new TextView(parent.getContext());
            tvName.setId(View.generateViewId());
            tvName.setTextColor(android.graphics.Color.WHITE);
            tvName.setTextSize(16);
            layout.addView(tvName);

            return new ViewHolder(layout, ivAvatar, tvName);
        }

        @Override
        public void onBindViewHolder(@androidx.annotation.NonNull ViewHolder holder, int position) {
            com.example.locketbaseapp.model.User user = users.get(position);
            String displayName = user.displayName != null ? user.displayName : "";
            holder.tvName.setText(displayName.trim());

            if (user.photoUrl != null && !user.photoUrl.isEmpty()) {
                com.bumptech.glide.Glide.with(holder.itemView.getContext()).load(user.photoUrl).circleCrop().into(holder.ivAvatar);
            } else {
                holder.ivAvatar.setImageResource(R.drawable.ic_person_circle);
            }

            holder.itemView.setOnClickListener(v -> listener.onSelect(user.userId, displayName.trim()));
        }

        @Override
        public int getItemCount() { return users.size(); }

        class ViewHolder extends androidx.recyclerview.widget.RecyclerView.ViewHolder {
            ImageView ivAvatar;
            TextView tvName;
            ViewHolder(View itemView, ImageView iv, TextView tv) {
                super(itemView);
                this.ivAvatar = iv;
                this.tvName = tv;
            }
        }
    }

    private void showEmojiBottomSheet() {
        EmojiBottomSheet bottomSheet = new EmojiBottomSheet();
        bottomSheet.setOnEmojiSelectedListener(this::sendReaction);
        bottomSheet.show(getSupportFragmentManager(), "EmojiBottomSheet");
    }
    
    private void openChatList() {
        Intent intent = new Intent(this, ChatListActivity.class);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_right, R.anim.slide_out_left);
    }
    
    private void openCalendar() {
        Intent intent = new Intent(this, CalendarActivity.class);
        startActivity(intent);
        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
    }

    private void setupKeyboardListener() {
        View rootView = findViewById(android.R.id.content);
        
        ViewCompat.setOnApplyWindowInsetsListener(rootView, (v, insets) -> {
            Insets imeInsets = insets.getInsets(WindowInsetsCompat.Type.ime());
            int keyboardHeight = imeInsets.bottom;
            
            if (keyboardHeight > 0) {
                // Keyboard đang hiện - set margin bottom cho input container
                if (!isKeyboardVisible) {
                    isKeyboardVisible = true;
                    android.widget.FrameLayout.LayoutParams params = 
                            (android.widget.FrameLayout.LayoutParams) quickReplyInputContainer.getLayoutParams();
                    params.bottomMargin = keyboardHeight;
                    quickReplyInputContainer.setLayoutParams(params);
                }
            } else {
                // Keyboard ẩn
                if (isKeyboardVisible) {
                    isKeyboardVisible = false;
                    android.widget.FrameLayout.LayoutParams params = 
                            (android.widget.FrameLayout.LayoutParams) quickReplyInputContainer.getLayoutParams();
                    params.bottomMargin = 0;
                    quickReplyInputContainer.setLayoutParams(params);
                }
            }
            
            return insets;
        });
    }
}