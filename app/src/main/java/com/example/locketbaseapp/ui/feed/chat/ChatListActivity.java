package com.example.locketbaseapp.ui.feed.chat;

import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.widget.ImageButton;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.Chat;
import com.example.locketbaseapp.model.User;
import com.example.locketbaseapp.ui.components.ChatListAdapter;
import com.example.locketbaseapp.ui.components.FriendNoteAdapter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import android.widget.PopupMenu;
import android.view.MenuItem;
import android.content.SharedPreferences;
import com.google.firebase.firestore.FieldValue;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;

public class ChatListActivity extends AppCompatActivity {

    private static final String TAG = "ChatListActivity";

    private RecyclerView rvChatList;
    private ChatListAdapter adapter;
    private List<Chat> chatList = new ArrayList<>();
    private FirebaseFirestore db;
    private String currentUserId;
    private ImageButton btnBack;
    private ImageButton btnMore;
    private boolean isActiveStatusEnabled = false;
    private SharedPreferences activeStatusPrefs;
    private static final String PREF_ACTIVE_STATUS = "active_status_prefs";
    private static final String KEY_ACTIVE_STATUS_ENABLED = "enabled";
    private RecyclerView rvFriendNotes;
    private FriendNoteAdapter noteAdapter;
    private List<User> friendNoteList = new ArrayList<>();
    private android.view.GestureDetector gestureDetector;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        Log.d(TAG, "═══════════════════════════════════════");
        Log.d(TAG, "ChatListActivity onCreate() started");
        Log.d(TAG, "═══════════════════════════════════════");

        try {
            setContentView(com.example.locketbaseapp.R.layout.activity_chat_list);

            db = FirebaseFirestore.getInstance();
            FirebaseAuth auth = FirebaseAuth.getInstance();

            // ✅ Log Firestore settings
            FirebaseFirestoreSettings settings = db.getFirestoreSettings();
            Log.d(TAG, "Firestore Cache Enabled: " + settings.isPersistenceEnabled());
            Log.d(TAG, "Firestore Host: " + settings.getHost());

            // ✅ Check authentication
            FirebaseUser currentUser = auth.getCurrentUser();
            if (currentUser == null) {
                Log.e(TAG, "❌ ERROR: User not logged in!");
                Toast.makeText(this, getString(R.string.please_login), Toast.LENGTH_SHORT).show();
                finish();
                return;
            }

            currentUserId = currentUser.getUid();
            Log.d(TAG, "✅ Current User ID: " + currentUserId);
            Log.d(TAG, "✅ User Email: " + currentUser.getEmail());

            btnBack = findViewById(com.example.locketbaseapp.R.id.btnBack);
            rvChatList = findViewById(com.example.locketbaseapp.R.id.rvChatList);

            rvFriendNotes = findViewById(com.example.locketbaseapp.R.id.rvFriendNotes);
            rvFriendNotes.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
            // Initialize Active Status
            btnMore = findViewById(com.example.locketbaseapp.R.id.btnMore);
            activeStatusPrefs = getSharedPreferences(PREF_ACTIVE_STATUS, MODE_PRIVATE);
            isActiveStatusEnabled = activeStatusPrefs.getBoolean(KEY_ACTIVE_STATUS_ENABLED, true);
            if (btnMore != null) {
                btnMore.setOnClickListener(v -> showActiveStatusMenu());
            }
            // Update active status in Firestore
            if (isActiveStatusEnabled) {
                updateLastActive();
            }
            if (btnBack == null) {
                Log.e(TAG, "❌ btnBack is null!");
            } else {
                btnBack.setOnClickListener(v -> {
                    Log.d(TAG, "Back button clicked");
                    finish();
                });
            }

            if (rvChatList == null) {
                Log.e(TAG, "❌ rvChatList is null!");
                return;
            }

            adapter = new ChatListAdapter(chatList, this, chat -> {
                Log.d(TAG, "───────────────────────────────────────");
                Log.d(TAG, "💬 Chat clicked:");
                Log.d(TAG, "   - Friend ID: " + chat.friendId);
                Log.d(TAG, "   - Friend Name: " + chat.friendName);
                Log.d(TAG, "   - Chat ID: " + chat.chatId);
                Log.d(TAG, "───────────────────────────────────────");

                Intent intent = new Intent(this, ChatActivity.class);
                intent.putExtra("friendId", chat.friendId);
                intent.putExtra("friendName", chat.friendName);
                intent.putExtra("friendPhoto", chat.friendPhoto);
                startActivity(intent);
            });
            noteAdapter = new FriendNoteAdapter(friendNoteList, this, currentUserId);
            rvFriendNotes.setAdapter(noteAdapter);
            rvChatList.setLayoutManager(new LinearLayoutManager(this));
            rvChatList.setAdapter(adapter);

            Log.d(TAG, "✅ RecyclerView setup complete");

            loadFriendsAndChats();
            initGestureDetector();

        } catch (Exception e) {
            Log.e(TAG, "❌ onCreate: Error", e);
            Log.e(TAG, "❌ Error message: " + e.getMessage());
            Toast.makeText(this, getString(R.string.error_prefix, e.getMessage()), Toast.LENGTH_LONG).show();
        }
    }

    private void initGestureDetector() {
        gestureDetector = new android.view.GestureDetector(this,
                new android.view.GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public boolean onFling(android.view.MotionEvent e1, android.view.MotionEvent e2, float velocityX,
                            float velocityY) {
                        if (e1 == null || e2 == null)
                            return false;
                        float diffX = e2.getX() - e1.getX();
                        float diffY = e2.getY() - e1.getY();

                        // Swipe phải -> Quay về Camera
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

    @Override
    protected void onResume() {
        super.onResume();
        loadFriendsAndChats();
        if (isActiveStatusEnabled) {
            updateLastActive();
        }
    }

    private void loadFriendsAndChats() {
        if (currentUserId == null)
            return;

        Log.d(TAG, "📥 bắt đầu tải danh sách bạn bè...");

        // 1. Lấy danh sách ID bạn bè
        db.collection("users").document(currentUserId).collection("friends")
                .get(Source.SERVER)
                .addOnSuccessListener(snapshots -> {
                    List<String> friendIds = new ArrayList<>();
                    for (DocumentSnapshot doc : snapshots) {
                        friendIds.add(doc.getId());
                    }

                    if (friendIds.isEmpty()) {
                        updateFriendListUI(new ArrayList<>()); // Không có bạn bè
                        return;
                    }

                    // 2. Tải chi tiết từng người (để lấy Note mới nhất)
                    List<Task<DocumentSnapshot>> tasks = new ArrayList<>();
                    for (String fid : friendIds) {
                        // Lấy dữ liệu từ collection 'users' thay vì danh sách tĩnh
                        tasks.add(db.collection("users").document(fid).get(Source.SERVER));
                    }

                    // 3. Khi tải xong hết thì cập nhật giao diện
                    Tasks.whenAllSuccess(tasks).addOnSuccessListener(objects -> {
                        List<User> realFriends = new ArrayList<>();
                        for (Object obj : objects) {
                            DocumentSnapshot doc = (DocumentSnapshot) obj;
                            User user = doc.toObject(User.class);
                            if (user != null) {
                                user.uid = doc.getId();
                                realFriends.add(user);
                            }
                        }
                        updateFriendListUI(realFriends);
                    });
                })
                .addOnFailureListener(
                        e -> Toast.makeText(this, getString(R.string.error_load_friends), Toast.LENGTH_SHORT).show());
    }

    private void loadChatsAndMerge(List<User> friends) {
        Log.d(TAG, "───────────────────────────────────────");
        Log.d(TAG, "💬 loadChatsAndMerge() started");
        Log.d(TAG, "💬 Friends to merge: " + friends.size());

        try {
            db.collection("chats")
                    .whereArrayContains("participants", currentUserId)
                    .get(Source.SERVER) // ✅ Force từ server
                    .addOnSuccessListener(chatsSnapshot -> {
                        Log.d(TAG, "───────────────────────────────────────");
                        Log.d(TAG, "💬 Chats query SUCCESS");
                        Log.d(TAG, "   - Snapshot size: " + chatsSnapshot.size());
                        Log.d(TAG, "   - From cache: " + chatsSnapshot.getMetadata().isFromCache());

                        try {
                            Map<String, Chat> existingChats = new HashMap<>();

                            for (DocumentSnapshot doc : chatsSnapshot) {
                                Log.d(TAG, "   📄 Processing chat document:");
                                Log.d(TAG, "      - Doc ID: " + doc.getId());

                                Chat chat = doc.toObject(Chat.class);
                                if (chat != null && chat.participants != null && chat.participants.size() >= 2) {
                                    chat.chatId = doc.getId();

                                    String friendId = chat.participants.get(0).equals(currentUserId)
                                            ? chat.participants.get(1)
                                            : chat.participants.get(0);

                                    existingChats.put(friendId, chat);

                                    Log.d(TAG, "      ✅ Chat loaded:");
                                    Log.d(TAG, "         - Chat ID: " + chat.chatId);
                                    Log.d(TAG, "         - With friend: " + friendId);
                                    Log.d(TAG, "         - Last message: " + chat.lastMessage);
                                } else {
                                    Log.w(TAG, "      ⚠️ Invalid chat data for doc: " + doc.getId());
                                }
                            }

                            Log.d(TAG, "✅ Total existing chats: " + existingChats.size());

                            // ✅ Merge friends with chats
                            chatList.clear();
                            for (User friend : friends) {
                                Chat chat;

                                if (existingChats.containsKey(friend.uid)) {
                                    chat = existingChats.get(friend.uid);
                                    Log.d(TAG, "   ♻️ Using existing chat for: " + friend.displayName);
                                } else {
                                    chat = new Chat();
                                    chat.chatId = generateChatId(currentUserId, friend.uid);
                                    chat.participants = new ArrayList<>();
                                    chat.participants.add(currentUserId);
                                    chat.participants.add(friend.uid);
                                    chat.lastMessage = "";
                                    chat.lastMessageTime = null;
                                    Log.d(TAG, "   ➕ Creating new chat for: " + friend.displayName);
                                }

                                chat.friendId = friend.uid;
                                chat.friendName = friend.displayName != null ? friend.displayName : friend.email;
                                chat.friendPhoto = friend.photoUrl;

                                chatList.add(chat);
                            }

                            Log.d(TAG, "✅ Final chat list size: " + chatList.size());

                            // ✅ Sắp xếp
                            chatList.sort((c1, c2) -> {
                                if (c1.lastMessageTime == null && c2.lastMessageTime == null) {
                                    return c1.friendName.compareTo(c2.friendName);
                                } else if (c1.lastMessageTime == null) {
                                    return 1;
                                } else if (c2.lastMessageTime == null) {
                                    return -1;
                                } else {
                                    return c2.lastMessageTime.compareTo(c1.lastMessageTime);
                                }
                            });

                            runOnUiThread(() -> {
                                adapter.notifyDataSetChanged();
                                Log.d(TAG, "✅ Adapter notified - UI updated");

                                // Query unread messages count for each chat
                                loadUnreadCounts();
                            });

                            Log.d(TAG, "───────────────────────────────────────");

                        } catch (Exception e) {
                            Log.e(TAG, "❌ Error merging chats", e);
                            Log.e(TAG, "❌ Error message: " + e.getMessage());
                        }
                    })
                    .addOnFailureListener(e -> {
                        Log.e(TAG, "───────────────────────────────────────");
                        Log.e(TAG, "❌ Chats query FAILED");
                        Log.e(TAG, "❌ Error: " + e.getClass().getSimpleName());
                        Log.e(TAG, "❌ Message: " + e.getMessage());

                        if (e.getMessage() != null && e.getMessage().contains("PERMISSION_DENIED")) {
                            Log.e(TAG, "❌ PERMISSION DENIED - Check Firebase Rules!");
                            Log.e(TAG, "❌ Collection: chats");
                        }

                        Log.e(TAG, "───────────────────────────────────────");
                    });

        } catch (Exception e) {
            Log.e(TAG, "❌ loadChatsAndMerge: Exception", e);
            Log.e(TAG, "❌ Error message: " + e.getMessage());
        }
    }

    private String generateChatId(String userId1, String userId2) {
        String chatId = userId1.compareTo(userId2) < 0
                ? userId1 + "_" + userId2
                : userId2 + "_" + userId1;

        Log.d(TAG, "🆔 Generated Chat ID: " + chatId);
        Log.d(TAG, "   - User 1: " + userId1);
        Log.d(TAG, "   - User 2: " + userId2);

        return chatId;
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        Log.d(TAG, "═══════════════════════════════════════");
        Log.d(TAG, "onDestroy() called");
        Log.d(TAG, "═══════════════════════════════════════");
    }

    private void showActiveStatusMenu() {
        PopupMenu popup = new PopupMenu(this, btnMore);
        popup.getMenuInflater().inflate(com.example.locketbaseapp.R.menu.menu_chatlist, popup.getMenu());

        // Set checked state
        MenuItem statusItem = popup.getMenu().findItem(com.example.locketbaseapp.R.id.menu_active_status);
        statusItem.setChecked(isActiveStatusEnabled);

        popup.setOnMenuItemClickListener(item -> {
            if (item.getItemId() == R.id.menu_active_status) {
                toggleActiveStatus();
                return true;
            }
            return false;
        });

        popup.show();
    }

    private void toggleActiveStatus() {
        isActiveStatusEnabled = !isActiveStatusEnabled;

        // Save to SharedPreferences
        activeStatusPrefs.edit()
                .putBoolean(KEY_ACTIVE_STATUS_ENABLED, isActiveStatusEnabled)
                .apply();

        // Update Firestore
        Map<String, Object> updates = new HashMap<>();
        updates.put("isActiveStatusEnabled", isActiveStatusEnabled);

        if (isActiveStatusEnabled) {
            updates.put("lastActive", FieldValue.serverTimestamp());
        }

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(currentUserId)
                .update(updates)
                .addOnSuccessListener(aVoid -> {
                    String message = isActiveStatusEnabled
                            ? getString(R.string.active_status_enabled)
                            : getString(R.string.active_status_disabled);
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                });
    }

    private void updateLastActive() {
        if (!isActiveStatusEnabled)
            return;

        FirebaseFirestore.getInstance()
                .collection("users")
                .document(currentUserId)
                .update("lastActive", FieldValue.serverTimestamp());
    }

    // Hàm mới: Cập nhật danh sách hiển thị Note và Chat
    private void updateFriendListUI(List<User> friends) {
        friendNoteList.clear();

        // 1. Thêm "Tôi" vào đầu danh sách (sẽ load data thật sau)
        User mePlaceholder = new User();
        mePlaceholder.uid = currentUserId;
        mePlaceholder.displayName = "Tôi";
        friendNoteList.add(mePlaceholder);

        // 2. Sắp xếp: Ai có Note -> Lên đầu
        friends.sort((u1, u2) -> {
            boolean isNote1 = u1.noteContent != null && !u1.noteContent.isEmpty();
            boolean isNote2 = u2.noteContent != null && !u2.noteContent.isEmpty();
            if (isNote1 && !isNote2)
                return -1;
            if (!isNote1 && isNote2)
                return 1;
            return 0;
        });

        // 3. Thêm danh sách bạn bè
        friendNoteList.addAll(friends);
        noteAdapter.notifyDataSetChanged();

        // 4. Cập nhật icon của "Tôi" từ server
        db.collection("users").document(currentUserId).get().addOnSuccessListener(s -> {
            User me = s.toObject(User.class);
            if (me != null) {
                me.uid = currentUserId;
                friendNoteList.set(0, me);
                noteAdapter.notifyItemChanged(0);
            }
        });

        // 5. Load tin nhắn chat
        loadChatsAndMerge(friends);
    }

    /**
     * Load unread message counts for each chat.
     * Queries messages collection to find messages not sent by current user that
     * are unread.
     */
    private void loadUnreadCounts() {
        for (int i = 0; i < chatList.size(); i++) {
            Chat chat = chatList.get(i);
            final int position = i;

            if (chat.chatId == null || chat.chatId.isEmpty())
                continue;

            // Get recent messages and filter in code (simpler than composite query)
            db.collection("chats").document(chat.chatId).collection("messages")
                    .orderBy("timestamp", com.google.firebase.firestore.Query.Direction.DESCENDING)
                    .limit(50) // Check last 50 messages for unread
                    .get()
                    .addOnSuccessListener(snapshot -> {
                        int unreadCount = 0;
                        for (DocumentSnapshot doc : snapshot.getDocuments()) {
                            String senderId = doc.getString("senderId");
                            Boolean isRead = doc.getBoolean("isRead");

                            // Count messages from friend that are unread
                            if (senderId != null && !senderId.equals(currentUserId)) {
                                if (isRead == null || !isRead) {
                                    unreadCount++;
                                }
                            }
                        }

                        chat.unreadCount = unreadCount;
                        chat.hasUnread = unreadCount > 0;

                        Log.d(TAG, "Chat " + chat.chatId + " has " + unreadCount + " unread messages");

                        runOnUiThread(() -> {
                            adapter.notifyItemChanged(position);
                        });
                    })
                    .addOnFailureListener(e -> {
                        Log.w(TAG, "Failed to query unread for chat: " + chat.chatId, e);
                    });
        }
    }
}