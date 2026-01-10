package com.example.locketbaseapp.ui.components;

import android.annotation.SuppressLint;
import android.content.Intent;
import android.os.Bundle;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.graphics.Color;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.locketbaseapp.R;
import com.example.locketbaseapp.ui.camera.SearchActivity;
import com.example.locketbaseapp.model.User;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import java.util.ArrayList;
import java.util.List;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.EventListener;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.QuerySnapshot;

import com.example.locketbaseapp.notification.NotificationHelper;

public class FriendsBottomSheet extends BottomSheetDialogFragment {

    private RecyclerView rvFriendsList;
    private RecyclerView rvFriendRequests;
    private RecyclerView rvSentRequests;  // MỚI THÊM
    private RecyclerView rvBlockedUsers;

    private LinearLayout searchBox;
    private LinearLayout btnSeeMore;
    private LinearLayout friendRequestSection;
    private LinearLayout sentRequestsSection;  // MỚI THÊM
    private LinearLayout blockedUsersSection;

    private TextView tvSeeMore;
    private TextView tvTitle;
    private TextView tvBlockedCount;
    private TextView tvFriendsCount;

    private FirestoreFriendAdapter friendAdapter;
    private FirestoreFriendAdapter requestAdapter;
    private FirestoreFriendAdapter sentAdapter;  // MỚI THÊM
    private FirestoreFriendAdapter blockedAdapter;

    private List<User> allFriends = new ArrayList<>();
    private List<User> displayedFriends = new ArrayList<>();
    private List<User> friendRequests = new ArrayList<>();
    private List<User> sentRequests = new ArrayList<>();  // MỚI THÊM
    private List<User> blockedUsers = new ArrayList<>();

    // Listener Registrations for real-time updates
    private ListenerRegistration friendsListener;
    private ListenerRegistration requestsListener;
    private ListenerRegistration sentListener;
    private ListenerRegistration blockedListener;

    private boolean isExpanded = false;
    private static final int MAX_INITIAL_FRIENDS = 3;

    // Filter mode fields
    private boolean isFilterMode = false;
    private FilterListener filterListener;

    public interface FilterListener {
        void onFilterSelected(String userId, String displayName);
    }

    public void setFilterMode(boolean filterMode) {
        this.isFilterMode = filterMode;
    }

    public void setFilterListener(FilterListener listener) {
        this.filterListener = listener;
    }

    @SuppressLint("MissingInflatedId")
    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setStyle(STYLE_NORMAL, R.style.Theme_LocketClone_BottomSheet);
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_friends_bottom_sheet, container, false);
        loadFriendsCount();
        // Khởi tạo views
        rvFriendsList = view.findViewById(R.id.rvFriendsList);
        rvFriendRequests = view.findViewById(R.id.rvFriendRequests);
        rvSentRequests = view.findViewById(R.id.rvSentRequests);  // MỚI THÊM
        rvBlockedUsers = view.findViewById(R.id.rvBlockedUsers);

        searchBox = view.findViewById(R.id.searchBox);
        btnSeeMore = view.findViewById(R.id.btnSeeMore);
        friendRequestSection = view.findViewById(R.id.friendRequestSection);
        sentRequestsSection = view.findViewById(R.id.sentRequestsSection);  // MỚI THÊM
        blockedUsersSection = view.findViewById(R.id.blockedUsersSection);

        tvSeeMore = view.findViewById(R.id.tvSeeMore);
        tvTitle = view.findViewById(R.id.tvTitle);
        tvBlockedCount = view.findViewById(R.id.tvBlockedCount);
        tvFriendsCount = view.findViewById(R.id.tvFriendsCount);

        // Setup RecyclerViews
        rvFriendsList.setLayoutManager(new LinearLayoutManager(getContext()));
        rvFriendRequests.setLayoutManager(new LinearLayoutManager(getContext()));
        rvSentRequests.setLayoutManager(new LinearLayoutManager(getContext()));
        rvBlockedUsers.setLayoutManager(new LinearLayoutManager(getContext()));

        // Setup adapters
        if (isFilterMode) {
            setupFilterMode();
        } else {
            setupNormalMode();
        }

        searchBox.setOnClickListener(v -> {
            Intent intent = new Intent(getContext(), SearchActivity.class);
            startActivity(intent);
        });

        btnSeeMore.setOnClickListener(v -> toggleFriendsList());

        // Setup Share Buttons
        LinearLayout btnShareMessenger = view.findViewById(R.id.btnShareMessenger);
        LinearLayout btnShareZalo = view.findViewById(R.id.btnShareZalo);
        LinearLayout btnShareInsta = view.findViewById(R.id.btnShareInsta);
        LinearLayout btnShareOthers = view.findViewById(R.id.btnShareOthers);

        if (btnShareMessenger != null) btnShareMessenger.setOnClickListener(v -> shareLink("com.facebook.orca"));
        if (btnShareZalo != null) btnShareZalo.setOnClickListener(v -> shareLink("com.zing.zalo"));
        if (btnShareInsta != null) btnShareInsta.setOnClickListener(v -> shareLink("com.instagram.android"));
        if (btnShareOthers != null) btnShareOthers.setOnClickListener(v -> shareLink(null));

        // Load dữ liệu
        loadFriends();
        if (!isFilterMode) {
            loadFriendRequests();
            loadSentRequests();  // MỚI THÊM
            loadBlockedUsers();
        }

        return view;
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        // Set background transparent cho dialog để bỏ rìa trắng
        View parent = (View) view.getParent();
        if (parent != null) {
            parent.setBackgroundColor(Color.TRANSPARENT);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        // Remove listeners to prevent memory leaks
        if (friendsListener != null) friendsListener.remove();
        if (requestsListener != null) requestsListener.remove();
        if (sentListener != null) sentListener.remove();
        if (blockedListener != null) blockedListener.remove();
    }

    private void setupNormalMode() {
        friendAdapter = new FirestoreFriendAdapter(displayedFriends, getContext(), FirestoreFriendAdapter.Mode.FRIENDS, createFriendsCallback());
        requestAdapter = new FirestoreFriendAdapter(friendRequests, getContext(), FirestoreFriendAdapter.Mode.INCOMING, createRequestsCallback());
        sentAdapter = new FirestoreFriendAdapter(sentRequests, getContext(), FirestoreFriendAdapter.Mode.SENT, createSentCallback());
        blockedAdapter = new FirestoreFriendAdapter(blockedUsers, getContext(), FirestoreFriendAdapter.Mode.BLOCKED, createBlockedCallback());

        rvFriendsList.setAdapter(friendAdapter);
        rvFriendRequests.setAdapter(requestAdapter);
        rvSentRequests.setAdapter(sentAdapter);
        rvBlockedUsers.setAdapter(blockedAdapter);
    }

    private void setupFilterMode() {
        friendAdapter = new FirestoreFriendAdapter(displayedFriends, getContext(), FirestoreFriendAdapter.Mode.FRIENDS, createFilterCallback());
        rvFriendsList.setAdapter(friendAdapter);
        
        // Hide other sections in filter mode
        if (friendRequestSection != null) friendRequestSection.setVisibility(View.GONE);
        if (sentRequestsSection != null) sentRequestsSection.setVisibility(View.GONE);
        if (blockedUsersSection != null) blockedUsersSection.setVisibility(View.GONE);
    }

    private FirestoreFriendAdapter.Callback createFilterCallback() {
        return new FirestoreFriendAdapter.Callback() {
            @Override public void onAccept(User user) { }
            @Override public void onDecline(User user) { }
            @Override public void onCancel(User user) { }
            @Override public void onRemove(User user) { }
            @Override public void onSendRequest(User user) { }
            @Override public void onBlock(User user) { }
            @Override public void onUnblock(User user) { }
            @Override public void onSelect(User user) {
                if (filterListener != null) {
                    filterListener.onFilterSelected(user.uid, user.displayName);
                    dismiss();
                }
            }
        };
    }

    private void loadFriendsCount() {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        Log.d("HomeActivity", "Loading friends count for user: " + currentUserId);

        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("users")
                .document(currentUserId)
                .collection("friends")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    int count = queryDocumentSnapshots.size();
                    Log.d("HomeActivity", "Friends count: " + count);
                    if (tvFriendsCount != null) {
                        if (count == 0) {
                            tvFriendsCount.setText(getString(R.string.no_friends));
                        } else {
                            tvFriendsCount.setText(getString(R.string.friends_count_format, count));
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e("HomeActivity", "Error loading friends count", e);
                    if (tvFriendsCount != null) {
                        tvFriendsCount.setText("... " + getString(R.string.friends));
                    }
                });
    }

    private void shareLink(String packageName) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        String link = "https://locketclone-f84b2.web.app/add-friend/" + currentUserId;
        String message = getString(R.string.share_message) + link;

        Intent shareIntent = new Intent(Intent.ACTION_SEND);
        shareIntent.setType("text/plain");
        shareIntent.putExtra(Intent.EXTRA_TEXT, message);

        if (packageName != null) {
            shareIntent.setPackage(packageName);
            try {
                startActivity(shareIntent);
            } catch (Exception e) {
                // App not installed, fallback to chooser
                startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
            }
        } else {
            startActivity(Intent.createChooser(shareIntent, getString(R.string.share_via)));
        }
    }

    // ========== CALLBACKS ==========

    private FirestoreFriendAdapter.Callback createFriendsCallback() {
        return new FirestoreFriendAdapter.Callback() {
            @Override public void onAccept(User user) { }
            @Override public void onDecline(User user) { }
            @Override public void onCancel(User user) { }
            @Override public void onRemove(User user) { removeFriend(user); }
            @Override public void onSendRequest(User user) { }
            @Override public void onBlock(User user) { blockUser(user); }
            @Override public void onUnblock(User user) { }
            @Override public void onSelect(User user) { }
        };
    }

    private FirestoreFriendAdapter.Callback createRequestsCallback() {
        return new FirestoreFriendAdapter.Callback() {
            @Override public void onAccept(User user) { acceptFriendRequest(user); }
            @Override public void onDecline(User user) { declineFriendRequest(user); }
            @Override public void onCancel(User user) { }
            @Override public void onRemove(User user) { }
            @Override public void onSendRequest(User user) { }
            @Override public void onBlock(User user) { }
            @Override public void onUnblock(User user) { }
            @Override public void onSelect(User user) { }
        };
    }

    // MỚI THÊM: Callback cho Sent Requests
    private FirestoreFriendAdapter.Callback createSentCallback() {
        return new FirestoreFriendAdapter.Callback() {
            @Override public void onAccept(User user) { }
            @Override public void onDecline(User user) { }
            @Override public void onCancel(User user) { cancelSentRequest(user); }  // NÚT HỦY
            @Override public void onRemove(User user) { }
            @Override public void onSendRequest(User user) { }
            @Override public void onBlock(User user) { }
            @Override public void onUnblock(User user) { }
            @Override public void onSelect(User user) { }
        };
    }

    private FirestoreFriendAdapter.Callback createBlockedCallback() {
        return new FirestoreFriendAdapter.Callback() {
            @Override public void onAccept(User user) { }
            @Override public void onDecline(User user) { }
            @Override public void onCancel(User user) { }
            @Override public void onRemove(User user) { }
            @Override public void onSendRequest(User user) { }
            @Override public void onBlock(User user) { }
            @Override public void onUnblock(User user) { unblockUser(user); }
            @Override public void onSelect(User user) { }
        };
    }

    // ========== LOAD DATA ==========

    private void loadFriends() {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        
        Log.d("FriendsBottomSheet", "═══════════════════════════════════════");
        Log.d("FriendsBottomSheet", "📥 loadFriends() - start listening");
        
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        if (friendsListener != null) friendsListener.remove();

        friendsListener = db.collection("users")
                .document(currentUserId)
                .collection("friends")
                .addSnapshotListener(new EventListener<QuerySnapshot>() {
                    @Override
                    public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                        if (error != null) {
                            Log.e("FriendsBottomSheet", "❌ Listen failed.", error);
                            return;
                        }

                        if (value != null) {
                            Log.d("FriendsBottomSheet", "✅ Friends updated: " + value.size());
                            processFriendsData(value);
                        }
                    }
                });
    }

    // loadFriendsFromServer removed as addSnapshotListener handles it

    private void processFriendsData(com.google.firebase.firestore.QuerySnapshot queryDocumentSnapshots) {
        Log.d("FriendsBottomSheet", "───────────────────────────────────────");
        Log.d("FriendsBottomSheet", "✅ Friends data processing");
        Log.d("FriendsBottomSheet", "   - Snapshot size: " + queryDocumentSnapshots.size());
        Log.d("FriendsBottomSheet", "   - From cache: " + queryDocumentSnapshots.getMetadata().isFromCache());
        allFriends.clear();

        // Add filter options if in filter mode
        if (isFilterMode) {
            // Add "Everyone" option
            User all = new User();
            all.uid = "ALL";
            all.displayName = getString(R.string.audience_everyone);
            allFriends.add(all);

            // Add "Me" option
            User me = new User();
            me.uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
            me.displayName = getString(R.string.label_me);
            allFriends.add(me);
        }

        for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
            User friend = document.toObject(User.class);
            if (friend != null) {
                friend.uid = document.getId();
                Log.d("FriendsBottomSheet", "   ✅ Friend loaded: " + friend.displayName + " (UID: " + friend.uid + ")");
                allFriends.add(friend);
            } else {
                Log.w("FriendsBottomSheet", "   ⚠️ Friend is null for doc: " + document.getId());
            }
        }
        
        Log.d("FriendsBottomSheet", "✅ Total friends: " + allFriends.size());
        Log.d("FriendsBottomSheet", "───────────────────────────────────────");
        
        updateDisplayedFriends();
        updateTitle();
        
        // Update the friends count TextView immediately
        if (tvFriendsCount != null) {
            int count = allFriends.size();
            if (isFilterMode) {
                 count = Math.max(0, count - 2);
            }
            if (count == 0) {
                tvFriendsCount.setText(getString(R.string.no_friends));
            } else {
                tvFriendsCount.setText(getString(R.string.friends_count_format, count));
            }
        }
    }

    private void loadFriendRequests() {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        Log.d("FriendsBottomSheet", "═══════════════════════════════════════");
        Log.d("FriendsBottomSheet", "📨 loadFriendRequests() - start listening");

        if (requestsListener != null) requestsListener.remove();

        requestsListener = db.collection("users")
                .document(currentUserId)
                .collection("friendRequests")
                .addSnapshotListener(new EventListener<QuerySnapshot>() {
                    @Override
                    public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                        if (error != null) {
                            Log.e("FriendsBottomSheet", "❌ Listen failed.", error);
                            return;
                        }

                        if (value != null) {
                            Log.d("FriendsBottomSheet", "✅ Requests updated: " + value.size());
                            processFriendRequestsData(value);
                        }
                    }
                });
    }

    // loadFriendRequestsFromServer removed as addSnapshotListener handles it

    private void processFriendRequestsData(com.google.firebase.firestore.QuerySnapshot queryDocumentSnapshots) {
        Log.d("FriendsBottomSheet", "───────────────────────────────────────");
        Log.d("FriendsBottomSheet", "✅ Friend requests data processing");
        Log.d("FriendsBottomSheet", "   - Count: " + queryDocumentSnapshots.size());
        friendRequests.clear();
        for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
            User user = document.toObject(User.class);
            if (user != null) {
                user.uid = document.getId();
                Log.d("FriendsBottomSheet", "   ✅ Request from: " + user.displayName + " (UID: " + user.uid + ")");
                friendRequests.add(user);
            }
        }
        if (!friendRequests.isEmpty()) {
            if (friendRequestSection != null) friendRequestSection.setVisibility(View.VISIBLE);
            if (requestAdapter != null) requestAdapter.notifyDataSetChanged();
            Log.d("FriendsBottomSheet", "✅ Friend requests section visible");
        } else {
            if (friendRequestSection != null) friendRequestSection.setVisibility(View.GONE);
            Log.d("FriendsBottomSheet", "ℹ️ No friend requests");
        }
        Log.d("FriendsBottomSheet", "───────────────────────────────────────");
    }

    // MỚI THÊM: Load Sent Requests
    private void loadSentRequests() {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();
        
        Log.d("FriendsBottomSheet", "═══════════════════════════════════════");
        Log.d("FriendsBottomSheet", "📤 loadSentRequests() - start listening");

        if (sentListener != null) sentListener.remove();

        sentListener = db.collection("users")
                .document(currentUserId)
                .collection("sentRequests")
                .addSnapshotListener(new EventListener<QuerySnapshot>() {
                    @Override
                    public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                        if (error != null) {
                            Log.e("FriendsBottomSheet", "❌ Listen failed.", error);
                            return;
                        }

                        if (value != null) {
                            Log.d("FriendsBottomSheet", "✅ Sent requests updated: " + value.size());
                            processSentRequestsData(value);
                        }
                    }
                });
    }

    // loadSentRequestsFromServer removed as addSnapshotListener handles it

    private void processSentRequestsData(com.google.firebase.firestore.QuerySnapshot queryDocumentSnapshots) {
        Log.d("FriendsBottomSheet", "───────────────────────────────────────");
        Log.d("FriendsBottomSheet", "✅ Sent requests data processing");
        Log.d("FriendsBottomSheet", "   - Count: " + queryDocumentSnapshots.size());
        sentRequests.clear();
        for (QueryDocumentSnapshot document : queryDocumentSnapshots) {
            User user = document.toObject(User.class);
            if (user != null) {
                user.uid = document.getId();
                Log.d("FriendsBottomSheet", "   ✅ Sent request to: " + user.displayName + " (UID: " + user.uid + ")");
                sentRequests.add(user);
            }
        }
        if (!sentRequests.isEmpty()) {
            if (sentRequestsSection != null) sentRequestsSection.setVisibility(View.VISIBLE);
            if (sentAdapter != null) sentAdapter.notifyDataSetChanged();
            Log.d("FriendsBottomSheet", "✅ Sent requests section visible");
        } else {
            if (sentRequestsSection != null) sentRequestsSection.setVisibility(View.GONE);
            Log.d("FriendsBottomSheet", "ℹ️ No sent requests");
        }
        Log.d("FriendsBottomSheet", "───────────────────────────────────────");
    }

    private void loadBlockedUsers() {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        if (blockedListener != null) blockedListener.remove();

        blockedListener = db.collection("users")
                .document(currentUserId)
                .collection("blockedUsers")
                .addSnapshotListener(new EventListener<QuerySnapshot>() {
                    @Override
                    public void onEvent(@Nullable QuerySnapshot value, @Nullable FirebaseFirestoreException error) {
                        if (error != null) {
                            Log.e("FriendsBottomSheet", "❌ Listen failed.", error);
                            return;
                        }

                        if (value != null) {
                             blockedUsers.clear();
                            for (QueryDocumentSnapshot document : value) {
                                User user = document.toObject(User.class);
                                if (user != null) {
                                    user.uid = document.getId();
                                    blockedUsers.add(user);
                                }
                            }

                            if (blockedAdapter != null) {
                                blockedAdapter.notifyDataSetChanged();
                            }

                            if (blockedUsersSection != null) {
                                blockedUsersSection.setVisibility(blockedUsers.isEmpty() ? View.GONE : View.VISIBLE);
                            }

                            if (tvBlockedCount != null) {
                                tvBlockedCount.setText(getString(R.string.blocked_users_title) + " (" + blockedUsers.size() + ")");
                            }
                        }
                    }
                });
    }

    private void updateDisplayedFriends() {
        displayedFriends.clear();

        if (isFilterMode) {
            displayedFriends.addAll(allFriends);
        } else {
            int displayCount = isExpanded ? allFriends.size() : Math.min(MAX_INITIAL_FRIENDS, allFriends.size());
            for (int i = 0; i < displayCount; i++) {
                if (i < allFriends.size()) {
                    displayedFriends.add(allFriends.get(i));
                }
            }
        }

        if (friendAdapter != null) {
            friendAdapter.notifyDataSetChanged();
        }

        if (btnSeeMore != null) {
            if (allFriends.size() > MAX_INITIAL_FRIENDS && !isFilterMode) {
                btnSeeMore.setVisibility(View.VISIBLE);
                updateSeeMoreText();
            } else {
                btnSeeMore.setVisibility(View.GONE);
            }
        }
    }

    private void toggleFriendsList() {
        isExpanded = !isExpanded;
        updateDisplayedFriends();
    }

    private void updateSeeMoreText() {
        if (tvSeeMore == null) return;
        
        if (isExpanded) {
            tvSeeMore.setText(getString(R.string.collapse));
        } else {
            int remainingCount = allFriends.size() - MAX_INITIAL_FRIENDS;
            tvSeeMore.setText(getString(R.string.view_more_count_format, remainingCount));
        }
    }

    private void updateTitle() {
        if (tvTitle == null) return;
        
        int count = allFriends.size();
        if (isFilterMode) {
             // Subtract 2 for "ALL" and "Me" options
             count = Math.max(0, count - 2);
        }
        
        if (count == 0) {
            tvTitle.setText(getString(R.string.friends));
        } else {
            tvTitle.setText(getString(R.string.friends_count_format, count));
        }
    }

    // ========== FRIEND REQUEST ACTIONS ==========

    private void acceptFriendRequest(User user) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Log.d("FriendsBottomSheet", "Accepting friend request from: " + user.uid);

        db.collection("users").document(currentUserId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    User myUser = documentSnapshot.toObject(User.class);
                    if (myUser == null) {
                        Toast.makeText(getContext(), getString(R.string.error_user_not_found), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    db.collection("users")
                            .document(currentUserId)
                            .collection("friends")
                            .document(user.uid)
                            .set(user)
                            .addOnSuccessListener(aVoid -> {
                                Log.d("FriendsBottomSheet", "Added friend to my list");

                                db.collection("users")
                                        .document(user.uid)
                                        .collection("friends")
                                        .document(currentUserId)
                                        .set(myUser)
                                        .addOnSuccessListener(aVoid1 -> {
                                            Log.d("FriendsBottomSheet", "Added me to friend's list");

                                            db.collection("users")
                                                    .document(currentUserId)
                                                    .collection("friendRequests")
                                                    .document(user.uid)
                                                    .delete()
                                                    .addOnSuccessListener(aVoid2 -> {
                                                        Log.d("FriendsBottomSheet", "Deleted from my friendRequests");

                                                        db.collection("users")
                                                                .document(user.uid)
                                                                .collection("sentRequests")
                                                                .document(currentUserId)
                                                                .delete()
                                                                .addOnSuccessListener(aVoid3 -> {
                                                                    Log.d("FriendsBottomSheet", "Deleted from friend's sentRequests");

                                                                    Toast.makeText(getContext(), getString(R.string.friend_accepted), Toast.LENGTH_SHORT).show();
                                                                    
                                                                    // Send push notification to the user who sent the request
                                                                    NotificationHelper.notifyFriendAccepted(getContext(), user.uid);
                                                                    
                                                                    // loadFriends(); removed - listener handles it
                                                                    // loadFriendRequests(); removed
                                                                    // loadSentRequests(); removed
                                                                })
                                                                .addOnFailureListener(e -> {
                                                                    Log.e("FriendsBottomSheet", "Error deleting sentRequests", e);
                                                                });
                                                    });
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e("FriendsBottomSheet", "Error adding to friend's list", e);
                                            Toast.makeText(getContext(), getString(R.string.error_add_friend) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                        });
                            })
                            .addOnFailureListener(e -> {
                                Log.e("FriendsBottomSheet", "Error adding friend", e);
                                Toast.makeText(getContext(), getString(R.string.error_accept_request) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e("FriendsBottomSheet", "Error getting user info", e);
                    Toast.makeText(getContext(), getString(R.string.error_get_info) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void declineFriendRequest(User user) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Log.d("FriendsBottomSheet", "Declining friend request from: " + user.uid);

        db.collection("users")
                .document(currentUserId)
                .collection("friendRequests")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d("FriendsBottomSheet", "Deleted from my friendRequests");

                    db.collection("users")
                            .document(user.uid)
                            .collection("sentRequests")
                            .document(currentUserId)
                            .delete()
                            .addOnSuccessListener(aVoid1 -> {
                                Log.d("FriendsBottomSheet", "Deleted from their sentRequests");
                                Toast.makeText(getContext(), getString(R.string.friend_declined), Toast.LENGTH_SHORT).show();
                                // loadFriendRequests(); removed
                            })
                            .addOnFailureListener(e -> {
                                Log.e("FriendsBottomSheet", "Error deleting sentRequests", e);
                                Toast.makeText(getContext(), getString(R.string.error_decline_request) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e("FriendsBottomSheet", "Error declining request", e);
                    Toast.makeText(getContext(), getString(R.string.error_decline_request) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // MỚI THÊM: Cancel Sent Request (NÚT HỦY)
    private void cancelSentRequest(User user) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Log.d("FriendsBottomSheet", "Cancelling sent request to: " + user.uid);

        db.collection("users")
                .document(currentUserId)
                .collection("sentRequests")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d("FriendsBottomSheet", "Deleted from my sentRequests");

                    db.collection("users")
                            .document(user.uid)
                            .collection("friendRequests")
                            .document(currentUserId)
                            .delete()
                            .addOnSuccessListener(aVoid1 -> {
                                Log.d("FriendsBottomSheet", "Deleted from their friendRequests");
                                Toast.makeText(getContext(), getString(R.string.request_cancelled), Toast.LENGTH_SHORT).show();
                                // loadSentRequests(); removed
                            })
                            .addOnFailureListener(e -> {
                                Log.e("FriendsBottomSheet", "Error deleting their friendRequests", e);
                                Toast.makeText(getContext(), getString(R.string.error_cancel_request) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e("FriendsBottomSheet", "Error cancelling sent request", e);
                    Toast.makeText(getContext(), getString(R.string.error_cancel_request) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    // ========== FRIEND MANAGEMENT ==========

    private void removeFriend(User user) {
        new android.app.AlertDialog.Builder(getContext())
                .setTitle(getString(R.string.remove_friend_title))
                .setMessage(getString(R.string.confirm_unfriend, user.displayName))
                .setPositiveButton(getString(R.string.delete), (dialog, which) -> {
                    performRemoveFriend(user);
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void performRemoveFriend(User user) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("users")
                .document(currentUserId)
                .collection("friends")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d("FriendsBottomSheet", "Removed friend from my list");

                    db.collection("users")
                            .document(user.uid)
                            .collection("friends")
                            .document(currentUserId)
                            .delete()
                            .addOnSuccessListener(aVoid1 -> {
                                Log.d("FriendsBottomSheet", "Removed me from friend's list");
                                Toast.makeText(getContext(), getString(R.string.remove_friend_success), Toast.LENGTH_SHORT).show();
                                // loadFriends(); removed
                            })
                            .addOnFailureListener(e -> {
                                Log.e("FriendsBottomSheet", "Error removing from friend's list", e);
                                Toast.makeText(getContext(), getString(R.string.error_delete_friend) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e("FriendsBottomSheet", "Error removing friend", e);
                    Toast.makeText(getContext(), getString(R.string.error_delete_friend) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void blockUser(User user) {
        new android.app.AlertDialog.Builder(getContext())
                .setTitle(getString(R.string.block_user))
                .setMessage(getString(R.string.block_confirm_message, user.displayName))
                .setPositiveButton(getString(R.string.block), (dialog, which) -> {
                    performBlockUser(user);
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void performBlockUser(User user) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        Log.d("FriendsBottomSheet", "Blocking user: " + user.uid);

        db.collection("users")
                .document(currentUserId)
                .collection("friends")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d("FriendsBottomSheet", "Removed from my friends");
                });

        db.collection("users")
                .document(user.uid)
                .collection("friends")
                .document(currentUserId)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Log.d("FriendsBottomSheet", "Removed from their friends");
                });

        db.collection("users")
                .document(currentUserId)
                .collection("friendRequests")
                .document(user.uid)
                .delete();

        db.collection("users")
                .document(currentUserId)
                .collection("sentRequests")
                .document(user.uid)
                .delete();

        db.collection("users")
                .document(user.uid)
                .collection("friendRequests")
                .document(currentUserId)
                .delete();

        db.collection("users")
                .document(user.uid)
                .collection("sentRequests")
                .document(currentUserId)
                .delete();

        db.collection("users")
                .document(currentUserId)
                .collection("blockedUsers")
                .document(user.uid)
                .set(user)
                .addOnSuccessListener(aVoid -> {
                    Log.d("FriendsBottomSheet", "Added to blockedUsers");
                    Toast.makeText(getContext(), getString(R.string.blocked_user_success, user.displayName), Toast.LENGTH_SHORT).show();
                    // loadFriends(); removed
                    // loadFriendRequests(); removed
                    // loadSentRequests(); removed
                    // loadBlockedUsers(); removed
                })
                .addOnFailureListener(e -> {
                    Log.e("FriendsBottomSheet", "Error blocking user", e);
                    Toast.makeText(getContext(), getString(R.string.error_block_user) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    private void unblockUser(User user) {
        new android.app.AlertDialog.Builder(getContext())
                .setTitle(getString(R.string.unblock))
                .setMessage(getString(R.string.unblock_confirm, user.displayName))
                .setPositiveButton(getString(R.string.unblock), (dialog, which) -> {
                    performUnblockUser(user);
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void performUnblockUser(User user) {
        String currentUserId = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        db.collection("users")
                .document(currentUserId)
                .collection("blockedUsers")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(getContext(), getString(R.string.unblock_success, user.displayName), Toast.LENGTH_SHORT).show();
                    // loadBlockedUsers(); removed
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(getContext(), getString(R.string.error_unblock_user) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }


    private Runnable onDismissListener;

    public void setOnDismissListener(Runnable listener) {
        this.onDismissListener = listener;
    }

    @Override
    public void onDismiss(@NonNull android.content.DialogInterface dialog) {
        super.onDismiss(dialog);
        if (onDismissListener != null) {
            onDismissListener.run();
        }
    }
}