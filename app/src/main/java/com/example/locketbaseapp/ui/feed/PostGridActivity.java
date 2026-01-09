package com.example.locketbaseapp.ui.feed;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Post;
import com.example.locketbaseapp.ui.components.PostGridAdapter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.*;

import java.util.ArrayList;
import java.util.List;

public class PostGridActivity extends AppCompatActivity {

    private static final String TAG = "PostGridActivity";

    private RecyclerView recyclerViewGrid;
    private PostGridAdapter adapter;
    private List<Post> postList = new ArrayList<>();

    private FirebaseFirestore db;
    private String currentUserId;
    private ListenerRegistration postListener;
    private android.view.GestureDetector gestureDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(com.example.locketbaseapp.R.layout.activity_post_grid);

        recyclerViewGrid = findViewById(R.id.recyclerViewGrid);
        recyclerViewGrid.setLayoutManager(new GridLayoutManager(this, 3)); // 3 cột

        adapter = new PostGridAdapter(postList, this, position -> {
            // Khi click 1 ảnh trong grid, trả về vị trí bài đó
            Intent resultIntent = new Intent();
            resultIntent.putExtra("postPosition", position);
            setResult(RESULT_OK, resultIntent);
            finish();
        });
        recyclerViewGrid.setAdapter(adapter);

        db = FirebaseFirestore.getInstance();
        currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();

        loadPosts();
        initGestureDetector();
    }

    private void initGestureDetector() {
        gestureDetector = new android.view.GestureDetector(this, new android.view.GestureDetector.SimpleOnGestureListener() {
            @Override
            public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float velocityX, float velocityY) {
                if (e1 == null || e2 == null) return false;
                float diffX = e2.getX() - e1.getX();
                float diffY = e2.getY() - e1.getY();

                // Swipe phải -> Quay về màn hình trước
                if (Math.abs(diffX) > Math.abs(diffY) && Math.abs(diffX) > 100 && Math.abs(velocityX) > 100) {
                    if (diffX > 0) {
                        finish();
                        overridePendingTransition(R.anim.slide_in_left, R.anim.slide_out_right);
                        return true;
                    }
                }
                return false;
            }

            @Override
            public boolean onDown(android.view.MotionEvent e) {
                return true;
            }
        });
    }

    @Override
    public boolean dispatchTouchEvent(android.view.MotionEvent event) {
        if (gestureDetector != null) {
            gestureDetector.onTouchEvent(event);
        }
        return super.dispatchTouchEvent(event);
    }

    private void loadPosts() {
        postListener = db.collection("posts")
                .whereArrayContains("visibleTo", currentUserId)
                .addSnapshotListener((snapshots, error) -> {
                    if (error != null) {
                        Log.e(TAG, "Error loading posts", error);
                        Toast.makeText(this, "Lỗi tải ảnh: " + error.getMessage(), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    postList.clear();
                    if (snapshots != null) {
                        for (DocumentSnapshot doc : snapshots.getDocuments()) {
                            Post post = doc.toObject(Post.class);
                            if (post != null) {
                                post.postId = doc.getId();
                                postList.add(post);
                            }
                        }
                    }
                    postList.sort((p1, p2) -> {
                        if (p1.timestamp == null && p2.timestamp == null) return 0;
                        if (p1.timestamp == null) return 1;
                        if (p2.timestamp == null) return -1;
                        return p2.timestamp.compareTo(p1.timestamp);
                    });
                    adapter.notifyDataSetChanged();
                });
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (postListener != null) {
            postListener.remove();
        }
    }
}
