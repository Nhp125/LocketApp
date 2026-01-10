package com.example.locketbaseapp.ui.rewind;

import android.graphics.Bitmap;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Post;
import com.example.locketbaseapp.model.User;
import com.example.locketbaseapp.ui.components.AnimationHelper;
import com.example.locketbaseapp.ui.components.CollageGenerator;
import com.example.locketbaseapp.utils.SaveImageHelper;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;

public class RewindActivity extends AppCompatActivity {

    private ImageView imgBackground;
    private TextView tvTitle;
    private ImageButton btnClose;
    private FrameLayout floatingContainer;
    private View podiumLayout, collageLayout;
    private ImageView imgFriend1, imgFriend2, imgFriend3, imgCollage;
    private TextView tvName1, tvName2, tvName3;
    private Button btnSave;

    // New Scene Views
    private View sceneContainer, spotlightLayout;
    private TextView tvSceneTextPrimary, tvSceneTextSecondary;
    private ImageView imgBestFriend;
    private TextView tvBestFriendName, tvBestFriendStats;

    private FirebaseFirestore db;
    private String currentUid;
    private List<Post> myPosts = new ArrayList<>();
    private List<User> topFriends = new ArrayList<>();
    private Handler handler = new Handler(Looper.getMainLooper());
    private boolean isFinished = false;
    private Bitmap generatedCollageBitmap;
    private int currentStyleIndex = 0;

    // Timeline helpers
    private Map<Integer, List<Post>> postsByMonth = new TreeMap<>();
    private List<Integer> monthKeys = new ArrayList<>();
    private int currentMonthIndex = 0;

    private boolean USE_MOCK_DATA = false; // SET TRUE TO TEST WITHOUT REAL DATA

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_rewind);

        // Bind Views
        imgBackground = findViewById(R.id.imgBackground);
        tvTitle = findViewById(R.id.tvTitle);
        btnClose = findViewById(R.id.btnClose);
        floatingContainer = findViewById(R.id.floatingContainer);
        podiumLayout = findViewById(R.id.podiumLayout);
        imgFriend1 = findViewById(R.id.imgFriend1);
        imgFriend2 = findViewById(R.id.imgFriend2);
        imgFriend3 = findViewById(R.id.imgFriend3);
        tvName1 = findViewById(R.id.tvName1);
        tvName2 = findViewById(R.id.tvName2);
        tvName3 = findViewById(R.id.tvName3);
        collageLayout = findViewById(R.id.collageLayout);
        imgCollage = findViewById(R.id.imgCollage);
        btnSave = findViewById(R.id.btnSave);

        // New Scene Bindings
        sceneContainer = findViewById(R.id.sceneContainer);
        tvSceneTextPrimary = findViewById(R.id.tvSceneTextPrimary);
        tvSceneTextSecondary = findViewById(R.id.tvSceneTextSecondary);
        spotlightLayout = findViewById(R.id.spotlightLayout);
        imgBestFriend = findViewById(R.id.imgBestFriend);
        tvBestFriendName = findViewById(R.id.tvBestFriendName);
        tvBestFriendStats = findViewById(R.id.tvBestFriendStats);

        btnClose.setOnClickListener(v -> finish());

        // Collage switching interaction
        imgCollage.setOnClickListener(v -> {
            Toast.makeText(this, getString(R.string.changing_style), Toast.LENGTH_SHORT).show();
            currentStyleIndex++;
            generateCollage();
        });

        btnSave.setOnClickListener(v -> {
            if (generatedCollageBitmap != null) {
                SaveImageHelper.saveBitmapToGallery(this, generatedCollageBitmap, "Rewind2025");
            } else {
                Toast.makeText(this, getString(R.string.no_image_to_save), Toast.LENGTH_SHORT).show();
            }
        });

        // Start Moving Background
        AnimationHelper.animateBackgroundScroll(imgBackground, 20000);

        if (USE_MOCK_DATA) {
            Toast.makeText(this, getString(R.string.running_test_mode), Toast.LENGTH_LONG).show();
            loadFakeData();
        } else {
            db = FirebaseFirestore.getInstance();
            if (FirebaseAuth.getInstance().getCurrentUser() != null) {
                currentUid = FirebaseAuth.getInstance().getCurrentUser().getUid();
                loadData();
            } else {
                finish();
            }
        }
    }

    private void loadFakeData() {
        new Handler().postDelayed(() -> {
            myPosts = com.example.locketbaseapp.utils.MockDataProvider.getFakePosts();
            topFriends = com.example.locketbaseapp.utils.MockDataProvider.getFakeFriends();
            processPostsByMonth();
            startSequence();
        }, 1000);
    }

    private void loadData() {
        db.collection("posts")
                .whereEqualTo("userId", currentUid)
                .orderBy("timestamp", Query.Direction.ASCENDING) // Match Index (Ascending)
                .limit(1000)
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    if (isFinished)
                        return;
                    myPosts = queryDocumentSnapshots.toObjects(Post.class);
                    // Index is Ascending (Old -> New).
                    // But we want New -> Old for processing logic (or we just handle it).
                    // Actually, processPostsByMonth groups them anyway.
                    // But let's reverse to be safe if other logic expects newest first?
                    // My Mock Data generates Old -> New (Calendar loop).
                    // Real Data ASC = Old -> New.
                    // So we do NOT need to reverse if we want chronological order.
                    // BUT, if we want "Newest" and we limited 1000... ASC gives Oldest.
                    // Let's stick to ASC since it matches Index.
                    // processPostsByMonth handles grouping correctly regardless of order.

                    if (myPosts.isEmpty()) {
                        Toast.makeText(this, getString(R.string.no_posts_found), Toast.LENGTH_LONG).show();
                    }

                    processPostsByMonth();
                    fetchFriends();
                })
                .addOnFailureListener(e -> {
                    if (isFinished)
                        return;
                    Toast.makeText(this, getString(R.string.error_prefix, e.getMessage()), Toast.LENGTH_LONG).show();
                    e.printStackTrace();
                    finish();
                });
    }

    private void processPostsByMonth() {
        Calendar cal = Calendar.getInstance();
        for (Post p : myPosts) {
            if (p.timestamp != null) {
                cal.setTime(p.timestamp.toDate());
                int month = cal.get(Calendar.MONTH) + 1; // 1-12
                if (!postsByMonth.containsKey(month)) {
                    postsByMonth.put(month, new ArrayList<>());
                }
                postsByMonth.get(month).add(p);
            }
        }

        // Shuffle posts in each month to show random highlights, not just first 10
        for (List<Post> list : postsByMonth.values()) {
            Collections.shuffle(list);
        }

        monthKeys = new ArrayList<>(postsByMonth.keySet());
    }

    private void fetchFriends() {
        db.collection("users").document(currentUid).collection("friends")
                .orderBy("streak", Query.Direction.DESCENDING)
                .limit(3)
                .get()
                .addOnSuccessListener(snapshots -> {
                    if (isFinished)
                        return;
                    for (DocumentSnapshot doc : snapshots) {
                        User u = doc.toObject(User.class);
                        if (u != null) {
                            if (u.displayName == null)
                                u.displayName = "Friend";
                            topFriends.add(u);
                        }
                    }
                    startSequence();
                })
                .addOnFailureListener(e -> startSequence());
    }

    private void startSequence() {
        if (isFinished)
            return;
        playIntro();
        handler.postDelayed(this::startTimeline, 3000);
    }

    private void playIntro() {
        if (isFinished)
            return;
        AnimationHelper.animateShake(tvTitle);
        tvTitle.animate().alpha(0f).setDuration(500).setStartDelay(2500).start();
    }

    private void startTimeline() {
        if (isFinished)
            return;

        if (monthKeys.isEmpty()) {
            // No posts -> Go straight to stats or empty state
            playUserStats();
            return;
        }

        currentMonthIndex = 0;
        playNextMonth();
    }

    private void playNextMonth() {
        if (isFinished)
            return;

        if (currentMonthIndex >= monthKeys.size()) {
            // Give a bit of time for last month images to float up before switching
            handler.postDelayed(this::playUserStats, 2000);
            return;
        }

        int month = monthKeys.get(currentMonthIndex);
        List<Post> monthPosts = postsByMonth.get(month);

        // Update Text - show month name using localized string resources
        int[] monthStringIds = {
                R.string.rewind_month_1, R.string.rewind_month_2, R.string.rewind_month_3,
                R.string.rewind_month_4, R.string.rewind_month_5, R.string.rewind_month_6,
                R.string.rewind_month_7, R.string.rewind_month_8, R.string.rewind_month_9,
                R.string.rewind_month_10, R.string.rewind_month_11, R.string.rewind_month_12
        };
        tvTitle.setText(
                month >= 1 && month <= 12 ? getString(monthStringIds[month - 1]) : getString(R.string.rewind_month_1));
        tvTitle.setVisibility(View.VISIBLE);
        tvTitle.bringToFront();

        tvTitle.animate().cancel(); // STOP previous
        tvTitle.setAlpha(0f);
        tvTitle.setScaleX(0.8f);
        tvTitle.setScaleY(0.8f);

        // Reset properties
        tvTitle.setTranslationX(0f);
        tvTitle.setTranslationY(0f);
        tvTitle.setRotation(0f);

        // CRITICAL: Reset startDelay to 0, otherwise it waits 2.5s from Intro!
        tvTitle.animate()
                .alpha(1f)
                .scaleX(1.1f)
                .scaleY(1.1f)
                .setStartDelay(0)
                .setDuration(400)
                .start();

        // Spawn images for this month
        int delay = 0;
        int maxImages = Math.min(monthPosts.size(), 25);

        for (int i = 0; i < maxImages; i++) {
            Post p = monthPosts.get(i);
            handler.postDelayed(() -> {
                if (isFinished)
                    return;
                ImageView floating = AnimationHelper.createFloatingImage(this, p.imageUrl, floatingContainer);
                floatingContainer.addView(floating);
                AnimationHelper.animateFloating(floating, floatingContainer.getHeight(), null);
            }, delay);
            delay += 100;
        }

        // Hide Text EARLIER so it doesn't overlap next month
        handler.postDelayed(() -> {
            tvTitle.animate().alpha(0f).setDuration(300).start();
        }, delay + 500); // Hide shortly after last image spawned

        // Schedule next month
        currentMonthIndex++;
        handler.postDelayed(this::playNextMonth, delay + 1200); // Wait until text is definitely gone
    }

    private void playUserStats() {
        if (isFinished)
            return;

        // Ensure Title is pretty much gone
        tvTitle.animate().alpha(0f).setDuration(200).start();

        // Show "You took X lockets" scene
        sceneContainer.setVisibility(View.VISIBLE);
        sceneContainer.setAlpha(0f);
        tvSceneTextPrimary.setText(getString(R.string.rewind_you_captured));
        tvSceneTextSecondary.setText(getString(R.string.rewind_moments_count, myPosts.size()));

        // Slight delay to let Title vanish
        sceneContainer.animate().alpha(1f).setDuration(500).setStartDelay(300).start();

        // Helper to delay shake until visible
        handler.postDelayed(() -> AnimationHelper.animateShake(tvSceneTextSecondary), 800);

        // Float random USER photos
        int count = Math.min(myPosts.size(), 15);
        for (int i = 0; i < count; i++) {
            Post p = myPosts.get(i);
            handler.postDelayed(() -> {
                if (isFinished)
                    return;
                ImageView floating = AnimationHelper.createFloatingImage(this, p.imageUrl, floatingContainer);
                floatingContainer.addView(floating);
                AnimationHelper.animateFloating(floating, floatingContainer.getHeight(), null);
            }, i * 200 + 500); // Add initial delay
        }

        handler.postDelayed(this::playFriendsIntro, 5500);
    }

    private void playFriendsIntro() {
        if (isFinished)
            return;

        // Hide "User Stats"
        sceneContainer.animate().alpha(0f).setDuration(400).withEndAction(() -> sceneContainer.setVisibility(View.GONE))
                .start();

        // Show "Friends were a big part..."
        // Reuse Title, but wait for UserStats to fade
        tvTitle.setText(getString(R.string.rewind_friends_important));
        tvTitle.setScaleX(0.8f);
        tvTitle.setScaleY(0.8f);
        tvTitle.setAlpha(0f);
        tvTitle.animate().alpha(1f).scaleX(1f).scaleY(1f).setDuration(500).setStartDelay(500).start();

        // Float FRIEND avatars
        List<User> floatFriends = new ArrayList<>(topFriends);

        if (!floatFriends.isEmpty()) {
            for (int i = 0; i < 15; i++) {
                User u = floatFriends.get(i % floatFriends.size());
                String url = (u.email != null && u.email.startsWith("http")) ? u.email : "";

                // Start spawning after text appears
                handler.postDelayed(() -> {
                    if (isFinished)
                        return;
                    if (!url.isEmpty()) {
                        ImageView floating = AnimationHelper.createFloatingImage(this, url, floatingContainer);
                        floatingContainer.addView(floating);
                        AnimationHelper.animateFloating(floating, floatingContainer.getHeight(), null);
                    }
                }, i * 200 + 800);
            }
        }

        handler.postDelayed(this::playSpotlight, 5000);
    }

    private void playSpotlight() {
        if (isFinished)
            return;

        // Hide Title
        tvTitle.animate().alpha(0f).setDuration(400).start();

        if (topFriends.isEmpty()) {
            playOutro();
            return;
        }

        User bestie = topFriends.get(0);
        spotlightLayout.setVisibility(View.VISIBLE);
        spotlightLayout.setAlpha(0f);

        tvBestFriendName.setText(bestie.displayName);
        tvBestFriendStats.setText(getString(R.string.rewind_lockets_count, bestie.streak));
        String url = (bestie.email != null && bestie.email.startsWith("http")) ? bestie.email : "";

        if (!url.isEmpty()) {
            Glide.with(this).load(url).circleCrop().into(imgBestFriend);
        } else {
            imgBestFriend.setImageResource(R.drawable.avatar_circle_border);
        }

        // Wait for Title to fade (400ms) before showing Spotlight
        spotlightLayout.animate().alpha(1f).setDuration(800).setStartDelay(400).start();

        handler.postDelayed(this::playPodium, 5000);
    }

    private void playPodium() {
        if (isFinished)
            return;
        spotlightLayout.animate().alpha(0f).setDuration(500)
                .withEndAction(() -> spotlightLayout.setVisibility(View.GONE)).start();

        // Show Title High Up
        tvTitle.setText(getString(R.string.rewind_top3_friends));
        tvTitle.setTranslationY(-400f); // Move up
        tvTitle.setAlpha(0f);
        tvTitle.animate().alpha(1f).setDuration(500).start();

        // Show Podium
        podiumLayout.setAlpha(0f);
        podiumLayout.setVisibility(View.VISIBLE);
        podiumLayout.setTranslationY(200f);

        if (topFriends.isEmpty()) {
            playOutro();
            return;
        }

        if (topFriends.size() >= 1)
            bindFriend(topFriends.get(0), imgFriend1, tvName1);
        if (topFriends.size() >= 2)
            bindFriend(topFriends.get(1), imgFriend2, tvName2);
        if (topFriends.size() >= 3)
            bindFriend(topFriends.get(2), imgFriend3, tvName3);

        podiumLayout.animate().alpha(1f).translationY(0f).setDuration(1000).start();

        handler.postDelayed(this::playOutro, 4000);
    }

    private void bindFriend(User user, ImageView img, TextView name) {
        name.setText(user.displayName);
        Glide.with(this)
                .load(R.drawable.avatar_circle_border)
                .into(img);
    }

    private void playOutro() {
        if (isFinished)
            return;

        podiumLayout.animate().alpha(0f).translationY(100f).setDuration(500).start();
        tvTitle.animate().alpha(0f).setDuration(500).start();
        btnClose.setVisibility(View.GONE);

        handler.postDelayed(() -> {
            collageLayout.setVisibility(View.VISIBLE);
            collageLayout.setAlpha(0f);
            collageLayout.animate().alpha(1f).setDuration(500).start();

            Toast.makeText(this, getString(R.string.tap_to_change_style), Toast.LENGTH_LONG).show();
            generateCollage();
        }, 600);
    }

    private void generateCollage() {
        if (myPosts.isEmpty())
            return;

        new Thread(() -> {
            try {
                // Pick random 5-9 images for advanced collages
                List<Bitmap> bitmaps = new ArrayList<>();
                int targetCount = 6;
                int attempts = 0;
                while (bitmaps.size() < targetCount && attempts < 20 && attempts < myPosts.size() * 2) {
                    int idx = new Random().nextInt(myPosts.size());
                    String url = myPosts.get(idx).imageUrl;
                    try {
                        Bitmap b = Glide.with(this)
                                .asBitmap()
                                .load(url)
                                .submit(400, 400)
                                .get();
                        bitmaps.add(b);
                    } catch (Exception e) {
                        e.printStackTrace();
                    }
                    attempts++;
                }

                if (!bitmaps.isEmpty()) {
                    generatedCollageBitmap = CollageGenerator.generateCollage(
                            bitmaps,
                            1080,
                            1920,
                            currentStyleIndex);

                    runOnUiThread(() -> {
                        if (isFinished)
                            return;
                        imgCollage.setImageBitmap(generatedCollageBitmap);
                        btnClose.setVisibility(View.VISIBLE);
                    });
                }
            } catch (Exception e) {
                e.printStackTrace();
            }
        }).start();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        isFinished = true;
        handler.removeCallbacksAndMessages(null);
    }
}
