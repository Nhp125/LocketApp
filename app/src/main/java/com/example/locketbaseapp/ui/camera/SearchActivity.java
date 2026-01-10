package com.example.locketbaseapp.ui.camera;

import android.os.Bundle;
import android.text.TextUtils;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.User;
import com.example.locketbaseapp.ui.components.FirestoreFriendAdapter;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QueryDocumentSnapshot;

import com.example.locketbaseapp.notification.NotificationHelper;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import androidx.activity.result.ActivityResultLauncher;
import com.journeyapps.barcodescanner.ScanContract;
import com.journeyapps.barcodescanner.ScanOptions;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.view.LayoutInflater;
import androidx.appcompat.app.AlertDialog;
import com.google.zxing.BarcodeFormat;
import com.google.zxing.WriterException;
import com.google.zxing.common.BitMatrix;
import com.journeyapps.barcodescanner.BarcodeEncoder;
import android.widget.ImageView;
import android.content.pm.PackageManager;

public class SearchActivity extends AppCompatActivity {
    private static final String TAG = "SearchActivity";

    EditText etQuery;
    Button btnSearch;
    ImageButton btnBack;
    TextView tvSearchResultsTitle;
    LinearLayout sentRequestSection;

    RecyclerView rvResults;
    RecyclerView rvSentRequests;

    List<User> searchResults = new ArrayList<>();
    List<User> sentRequests = new ArrayList<>();
    Map<String, Boolean> blockedStatusMap = new HashMap<>();
    Map<String, String> userStatusMap = new HashMap<>(); // "friend"/"sent"/"incoming"

    FirebaseFirestore db;
    FirebaseUser currentUser;
    FirestoreFriendAdapter searchAdapter;
    FirestoreFriendAdapter sentRequestAdapter;

    // --- UI Elements for Friend Linking ---
    LinearLayout btnShareMessenger, btnShareZalo, btnCopyLink, btnQrCode;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_search);

        etQuery = findViewById(R.id.etQuery);
        btnSearch = findViewById(R.id.btnSearch);
        btnBack = findViewById(R.id.btnBack);
        tvSearchResultsTitle = findViewById(R.id.tvSearchResultsTitle);
        sentRequestSection = findViewById(R.id.sentRequestSection);
        rvResults = findViewById(R.id.rvResults);
        rvSentRequests = findViewById(R.id.rvSentRequests);

        // Init Friend Link Buttons
        btnShareMessenger = findViewById(R.id.btnShareMessenger);
        btnShareZalo = findViewById(R.id.btnShareZalo);
        btnCopyLink = findViewById(R.id.btnCopyLink);
        btnQrCode = findViewById(R.id.btnQrCode);

        db = FirebaseFirestore.getInstance();
        currentUser = FirebaseAuth.getInstance().getCurrentUser();

        btnBack.setOnClickListener(v -> finish());
        
        // --- Button Listeners ---
        btnCopyLink.setOnClickListener(v -> copyLinkToClipboard());
        btnShareMessenger.setOnClickListener(v -> shareLinkToApp("com.facebook.orca"));
        btnShareZalo.setOnClickListener(v -> shareLinkToApp("com.zing.zalo"));
        btnQrCode.setOnClickListener(v -> showQrCodeDialog());

        // Setup RecyclerView cho kết quả tìm kiếm
        rvResults.setLayoutManager(new LinearLayoutManager(this));
        updateSearchAdapter();

        // Setup RecyclerView cho danh sách đã gửi yêu cầu
        sentRequestAdapter = new FirestoreFriendAdapter(
                sentRequests,
                this,
                FirestoreFriendAdapter.Mode.SENT,
                new FirestoreFriendAdapter.Callback() {
                    @Override public void onAccept(User user) {}
                    @Override public void onDecline(User user) {}
                    @Override public void onCancel(User user) {
                        cancelSentRequestFromSentSection(user); // FIX: dùng method mới
                    }
                    @Override public void onRemove(User user) {}
                    @Override public void onSendRequest(User user) {}
                    @Override public void onBlock(User user) {}
                    @Override public void onUnblock(User user) {}
                    @Override public void onSelect(User user) {}
                }
        );
        rvSentRequests.setAdapter(sentRequestAdapter);
        rvSentRequests.setLayoutManager(new LinearLayoutManager(this));

        btnSearch.setOnClickListener(v -> {
            String q = etQuery.getText().toString().trim(); // Keep original case for URL check
            if (TextUtils.isEmpty(q)) {
                Toast.makeText(this, getString(R.string.enter_search_keyword), Toast.LENGTH_SHORT).show();
                return;
            }
            
            // Check if it's a link (support both old https and new locketbase:// scheme)
            if (q.contains("add-friend/") || q.contains("add-friend%2F")) {
                String uid = q.substring(q.lastIndexOf("/") + 1);
                if (uid.contains("%2F")) uid = uid.substring(uid.lastIndexOf("%2F") + 3);
                if (!TextUtils.isEmpty(uid)) {
                    // Search directly by UID
                    searchUserByUid(uid);
                    return;
                }
            }

            searchUsers(q.toLowerCase());
        });

        // FIX 3: Load status trước khi search để tránh delay
        preloadAllStatuses();
        loadSentRequests();
        
        // Check if opened from Deep Link with specific action (e.g. SHOW_REQUESTS is existing, but maybe we add SCANNED_UID)
        if (getIntent().hasExtra("ADD_FRIEND_UID")) {
            String targetUid = getIntent().getStringExtra("ADD_FRIEND_UID");
            searchUserByUid(targetUid);
            etQuery.setText("ID: " + targetUid); // Or hidden
        }
    }
    
    // --- Friend Linking Methods ---
    
    private String getMyFriendLink() {
        if (currentUser == null) return "";
        return "https://locketclone-f84b2.web.app/add-friend/" + currentUser.getUid();
    }

    private void copyLinkToClipboard() {
        String link = getMyFriendLink();
        ClipboardManager clipboard = (ClipboardManager) getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        ClipData clip = ClipData.newPlainText("Locket Link", link);
        clipboard.setPrimaryClip(clip);
        Toast.makeText(this, getString(R.string.link_copied), Toast.LENGTH_SHORT).show();
    }

    private void shareLinkToApp(String packageName) {
        String link = getMyFriendLink();
        String message = String.format(getString(R.string.share_link_message), link);

        Intent intent = new Intent(Intent.ACTION_SEND);
        intent.setType("text/plain");
        intent.putExtra(Intent.EXTRA_TEXT, message);

        if (isAppInstalled(packageName)) {
            intent.setPackage(packageName);
        } else {
            // Fallback to chooser if app not installed
            // or just let system decide
        }
        
        try {
            startActivity(intent);
        } catch (Exception e) {
             // Fallback
             startActivity(Intent.createChooser(intent, getString(R.string.share_locket)));
        }
    }
    
    private boolean isAppInstalled(String packageName) {
        try {
            getPackageManager().getPackageInfo(packageName, 0);
            return true;
        } catch (PackageManager.NameNotFoundException e) {
            return false;
        }
    }

    private void showQrCodeDialog() {
        String link = getMyFriendLink();
        
        // Generate QR
        Bitmap qrBitmap = null;
        try {
             BarcodeFormat format = BarcodeFormat.QR_CODE;
             BarcodeEncoder barcodeEncoder = new BarcodeEncoder();
             qrBitmap = barcodeEncoder.encodeBitmap(link, format, 400, 400);
        } catch (Exception e) {
            Log.e(TAG, "QR Error", e);
        }

        if (qrBitmap == null) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View view = getLayoutInflater().inflate(R.layout.dialog_qr_code, null);
        
        ImageView ivQr = view.findViewById(R.id.ivQrCode);
        ivQr.setImageBitmap(qrBitmap);
        
        Button btnScan = view.findViewById(R.id.btnScanQr);
        
        AlertDialog dialog = builder.setView(view).create();
        
        btnScan.setOnClickListener(v -> {
            dialog.dismiss();
            startQrScan();
        });
        
        dialog.show();
    }
    
    private void startQrScan() {
         ScanOptions options = new ScanOptions();
         options.setDesiredBarcodeFormats(ScanOptions.QR_CODE);
         options.setPrompt(getString(R.string.qr_scan_instruction));
         options.setCameraId(0); 
         options.setBeepEnabled(false);
         options.setBarcodeImageEnabled(true);
         options.setOrientationLocked(true); // Portrait
         
         qrLauncher.launch(options);
    }
    
    private final ActivityResultLauncher<ScanOptions> qrLauncher = registerForActivityResult(new ScanContract(), result -> {
        if(result.getContents() != null) {
            String scannedData = result.getContents();
            Log.d(TAG, "Scanned: " + scannedData);
            
            // Parse URL - support both old https and new locketbase:// scheme
            if (scannedData.contains("add-friend/") || scannedData.contains("add-friend%2F")) {
                String uid = scannedData.substring(scannedData.lastIndexOf("/") + 1);
                searchUserByUid(uid);
            } else {
                Toast.makeText(this, getString(R.string.invalid_qr_code), Toast.LENGTH_SHORT).show();
            }
        }
    });
    
    /**
     * Search directly by UID (used for deep links and QR)
     */
    private void searchUserByUid(String targetUid) {
        if (targetUid == null || targetUid.isEmpty()) return;
        
        Log.d(TAG, "Searching by UID: " + targetUid);
        
        db.collection("users").document(targetUid).get().addOnSuccessListener(doc -> {
            if (doc.exists()) {
                User u = doc.toObject(User.class);
                if (u != null) {
                    u.uid = doc.getId();
                    searchResults.clear();
                    searchResults.add(u);
                    tvSearchResultsTitle.setVisibility(View.VISIBLE);
                    updateSearchAdapter();
                }
            } else {
                 Toast.makeText(this, getString(R.string.user_not_exist), Toast.LENGTH_SHORT).show();
            }
        }).addOnFailureListener(e -> {
             Toast.makeText(this, getString(R.string.search_error), Toast.LENGTH_SHORT).show();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        preloadAllStatuses();
        loadSentRequests();
    }

    /**
     * FIX 3: Preload tất cả status vào cache (chạy ngầm khi mở activity)
     */
    private void preloadAllStatuses() {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();

        // Load blocked
        db.collection("users").document(myUid).collection("blockedUsers").get()
                .addOnSuccessListener(qs -> {
                    for (QueryDocumentSnapshot doc : qs) {
                        blockedStatusMap.put(doc.getId(), true);
                    }
                });

        // Load friends
        db.collection("users").document(myUid).collection("friends").get()
                .addOnSuccessListener(qs -> {
                    for (QueryDocumentSnapshot doc : qs) {
                        userStatusMap.put(doc.getId(), "friend");
                    }
                    Log.d(TAG, "Preloaded " + userStatusMap.size() + " friends");
                });

        // Load sentRequests
        db.collection("users").document(myUid).collection("sentRequests").get()
                .addOnSuccessListener(qs -> {
                    for (QueryDocumentSnapshot doc : qs) {
                        userStatusMap.put(doc.getId(), "sent");
                    }
                });

        // Load incoming
        db.collection("users").document(myUid).collection("friendRequests").get()
                .addOnSuccessListener(qs -> {
                    for (QueryDocumentSnapshot doc : qs) {
                        userStatusMap.put(doc.getId(), "incoming");
                    }
                });
    }

    /**
     * Cập nhật adapter cho search results
     */
    private void updateSearchAdapter() {
        searchAdapter = new FirestoreFriendAdapter(
                searchResults,
                this,
                FirestoreFriendAdapter.Mode.SEARCH,
                new FirestoreFriendAdapter.Callback() {
                    @Override public void onAccept(User user) {}
                    @Override public void onDecline(User user) {}
                    @Override public void onCancel(User user) {
                        cancelSentRequestFromSearchResults(user);
                    }
                    @Override public void onRemove(User user) {}
                    @Override public void onSendRequest(User user) { sendFriendRequest(user); }
                    @Override public void onBlock(User user) {}
                    @Override public void onUnblock(User user) { unblockUserFromSearch(user); }
                    @Override public void onSelect(User user) {}
                }
        ) {
            @Override
            public void onBindViewHolder(VH holder, int position) {
                User u = getItems().get(position);

                boolean isBlocked = blockedStatusMap.containsKey(u.uid) && blockedStatusMap.get(u.uid);
                String status = userStatusMap.get(u.uid);

                String displayName = u.displayName != null && !u.displayName.isEmpty()
                        ? u.displayName
                        : (u.email != null ? u.email : "Không tên");

                if (isBlocked) {
                    displayName += getString(R.string.blocked_suffix);
                }
                holder.tvName.setText(displayName);

                if (u.photoUrl != null && !u.photoUrl.isEmpty()) {
                    com.bumptech.glide.Glide.with(SearchActivity.this)
                            .load(u.photoUrl)
                            .circleCrop()
                            .into(holder.ivAvatar);
                } else {
                    holder.ivAvatar.setImageResource(R.drawable.ic_person_circle);
                }

                holder.btnPrimary.setVisibility(View.VISIBLE);
                holder.btnSecondary.setVisibility(View.GONE);

                if (isBlocked) {
                    holder.btnPrimary.setText(getString(R.string.unblock));
                    holder.btnPrimary.setEnabled(true);
                    holder.btnPrimary.setBackgroundTintList(
                            android.content.res.ColorStateList.valueOf(0xFFFF5252)
                    );
                    holder.btnPrimary.setOnClickListener(v -> unblockUserFromSearch(u));
                } else if ("friend".equals(status)) {
                    holder.btnPrimary.setText(getString(R.string.friends));
                    holder.btnPrimary.setEnabled(false);
                    holder.btnPrimary.setAlpha(0.5f);
                    holder.btnPrimary.setBackgroundTintList(
                            android.content.res.ColorStateList.valueOf(0xFF757575)
                    );
                    holder.btnPrimary.setOnClickListener(null);
                } else if ("sent".equals(status)) {
                    // NÚT VÀNG "Hủy"
                    holder.btnPrimary.setText(getString(R.string.cancel));
                    holder.btnPrimary.setEnabled(true);
                    holder.btnPrimary.setAlpha(1.0f);
                    holder.btnPrimary.setBackgroundTintList(
                            android.content.res.ColorStateList.valueOf(0xFFFF9800) // Vàng
                    );
                    holder.btnPrimary.setOnClickListener(v -> cancelSentRequestFromSearchResults(u));
                } else if ("incoming".equals(status)) {
                    holder.btnPrimary.setText(getString(R.string.sent_to_you));
                    holder.btnPrimary.setEnabled(false);
                    holder.btnPrimary.setAlpha(0.5f);
                    holder.btnPrimary.setBackgroundTintList(
                            android.content.res.ColorStateList.valueOf(0xFF757575)
                    );
                    holder.btnPrimary.setOnClickListener(null);
                } else {
                    holder.btnPrimary.setText(getString(R.string.connect));
                    holder.btnPrimary.setEnabled(true);
                    holder.btnPrimary.setAlpha(1.0f);
                    holder.btnPrimary.setBackgroundTintList(
                            android.content.res.ColorStateList.valueOf(0xFFBB86FC)
                    );
                    holder.btnPrimary.setOnClickListener(v -> sendFriendRequest(u));
                }
            }
        };

        rvResults.setAdapter(searchAdapter);
    }

    /**
     * Load danh sách yêu cầu đã gửi
     */
    private void loadSentRequests() {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();

        db.collection("users")
                .document(myUid)
                .collection("sentRequests")
                .get()
                .addOnSuccessListener(queryDocumentSnapshots -> {
                    sentRequests.clear();
                    for (DocumentSnapshot doc : queryDocumentSnapshots) {
                        User user = doc.toObject(User.class);
                        if (user != null) {
                            sentRequests.add(user);
                        }
                    }

                    if (sentRequests.isEmpty()) {
                        sentRequestSection.setVisibility(View.GONE);
                    } else {
                        sentRequestSection.setVisibility(View.VISIBLE);
                        sentRequestAdapter.notifyDataSetChanged();
                    }
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Error loading sent requests", e);
                });
    }

    /**
     * FIX 2: Hủy yêu cầu từ section "Đã gửi" (nút xám) → sync với search results
     */
    private void cancelSentRequestFromSentSection(User user) {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();

        Log.d(TAG, "Cancelling from Sent Section: " + user.uid);

        db.collection("users")
                .document(myUid)
                .collection("sentRequests")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    db.collection("users")
                            .document(user.uid)
                            .collection("friendRequests")
                            .document(myUid)
                            .delete()
                            .addOnSuccessListener(aVoid1 -> {
                                Toast.makeText(this, getString(R.string.request_cancel_success), Toast.LENGTH_SHORT).show();

                                // FIX 2: Update status → null (có thể gửi lại)
                                userStatusMap.remove(user.uid);

                                // Reload sent section
                                loadSentRequests();

                                // Refresh search results (nếu user này đang trong search)
                                if (searchAdapter != null) {
                                    searchAdapter.notifyDataSetChanged();
                                }
                            });
                });
    }

    /**
     * Hủy yêu cầu từ search results (nút vàng)
     */
    private void cancelSentRequestFromSearchResults(User user) {
        if (currentUser == null) return;
        String myUid = currentUser.getUid();

        Log.d(TAG, "Cancelling from Search Results: " + user.uid);

        db.collection("users")
                .document(myUid)
                .collection("sentRequests")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    db.collection("users")
                            .document(user.uid)
                            .collection("friendRequests")
                            .document(myUid)
                            .delete()
                            .addOnSuccessListener(aVoid1 -> {
                                Toast.makeText(this, getString(R.string.request_cancel_success), Toast.LENGTH_SHORT).show();

                                // Update status → null
                                userStatusMap.remove(user.uid);

                                // Refresh search adapter
                                if (searchAdapter != null) {
                                    searchAdapter.notifyDataSetChanged();
                                }

                                // Reload sent section
                                loadSentRequests();
                            });
                });
    }

    /**
     * TÌM KIẾM NGƯỜI DÙNG
     */
    private void searchUsers(String q) {
        if (currentUser == null) {
            Log.e(TAG, "❌ currentUser is null!");
            return;
        }
        String myUid = currentUser.getUid();

        Log.d(TAG, "═══════════════════════════════════════");
        Log.d(TAG, "🔍 searchUsers() called");
        Log.d(TAG, "   Query: '" + q + "'");
        Log.d(TAG, "   Current User ID: " + myUid);
        Log.d(TAG, "═══════════════════════════════════════");

        db.collection("users").limit(50).get().addOnSuccessListener(qs -> {
            Log.d(TAG, "───────────────────────────────────────");
            Log.d(TAG, "✅ Query SUCCESS");
            Log.d(TAG, "   - Total users in collection: " + qs.size());

            searchResults.clear();
            int totalMatches = 0;

            for (DocumentSnapshot d : qs.getDocuments()) {
                User u = d.toObject(User.class);
                if (u == null) {
                    Log.w(TAG, "   ⚠️ User object is null for doc: " + d.getId());
                    Log.w(TAG, "      Raw data from Firestore: " + d.getData());
                    continue;
                }

                u.uid = d.getId();  // ✅ Ensure UID is set

                String name = u.displayName != null ? u.displayName.toLowerCase() : "";
                String email = u.email != null ? u.email.toLowerCase() : "";

                Log.d(TAG, "   📋 Checking user: " + d.getId());
                Log.d(TAG, "      - Name: " + (u.displayName != null ? u.displayName : "null"));
                Log.d(TAG, "      - Email: " + (u.email != null ? u.email : "null"));
                
                // 🔥 DIAGNOSTIC: Show raw Firestore data if fields are missing
                if ((u.displayName == null || u.displayName.isEmpty()) && 
                    (u.email == null || u.email.isEmpty())) {
                    Log.w(TAG, "      ⚠️ USER HAS NO DATA!");
                    Log.w(TAG, "         Raw Firestore data: " + d.getData());
                    Log.w(TAG, "         Doc exists: " + d.exists());
                }

                if (name.contains(q) || email.contains(q)) {
                    if (myUid.equals(u.uid)) {
                        Log.d(TAG, "      ℹ️ Skipping self");
                        continue;
                    }

                    Log.d(TAG, "      ✅ MATCH FOUND!");
                    totalMatches++;
                    searchResults.add(u);
                } else {
                    Log.d(TAG, "      ✗ No match");
                }
            }

            Log.d(TAG, "───────────────────────────────────────");
            Log.d(TAG, "📊 Search results:");
            Log.d(TAG, "   - Total matches: " + totalMatches);
            Log.d(TAG, "   - Query time: " + qs.getMetadata().toString());

            if (searchResults.isEmpty()) {
                Log.w(TAG, "⚠️ No results found for: " + q);
                Toast.makeText(this, getString(R.string.no_results_found), Toast.LENGTH_SHORT).show();
                tvSearchResultsTitle.setVisibility(View.GONE);
            } else {
                Log.d(TAG, "✅ Found " + searchResults.size() + " results");
                tvSearchResultsTitle.setVisibility(View.VISIBLE);
                updateSearchAdapter();
            }

            Log.d(TAG, "═══════════════════════════════════════");
        }).addOnFailureListener(e -> {
            Log.e(TAG, "───────────────────────────────────────");
            Log.e(TAG, "❌ Search query FAILED");
            Log.e(TAG, "   - Error class: " + e.getClass().getSimpleName());
            Log.e(TAG, "   - Error message: " + e.getMessage());
            Log.e(TAG, "───────────────────────────────────────");

            Toast.makeText(this, getString(R.string.search_error) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
        });
    }

    /**
     * GỬI YÊU CẦU KẾT BẠN
     */
    private void sendFriendRequest(User targetUser) {
        if (currentUser == null) {
            Log.e(TAG, "❌ Current user is null!");
            Toast.makeText(this, getString(R.string.not_logged_in), Toast.LENGTH_SHORT).show();
            return;
        }

        String myUid = currentUser.getUid();
        String targetUid = targetUser.uid;

        Log.d(TAG, "═══════════════════════════════════════");
        Log.d(TAG, "📨 sendFriendRequest() called");
        Log.d(TAG, "   From: " + myUid);
        Log.d(TAG, "   To: " + targetUid);
        Log.d(TAG, "   Target name: " + targetUser.displayName);
        Log.d(TAG, "═══════════════════════════════════════");

        if (blockedStatusMap.containsKey(targetUid) && blockedStatusMap.get(targetUid)) {
            Log.w(TAG, "⚠️ Target user is blocked");
            Toast.makeText(this, getString(R.string.error_user_blocked), Toast.LENGTH_SHORT).show();
            return;
        }

        String status = userStatusMap.get(targetUid);
        if ("friend".equals(status)) {
            Log.w(TAG, "⚠️ Already friends");
            Toast.makeText(this, getString(R.string.already_friends), Toast.LENGTH_SHORT).show();
            return;
        }
        if ("sent".equals(status)) {
            Log.w(TAG, "⚠️ Request already sent");
            Toast.makeText(this, getString(R.string.request_already_sent), Toast.LENGTH_SHORT).show();
            return;
        }

        Log.d(TAG, "✅ Pre-checks passed, loading current user...");

        db.collection("users").document(myUid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    Log.d(TAG, "───────────────────────────────────────");
                    Log.d(TAG, "✅ Loaded current user:");
                    Log.d(TAG, "   - Doc exists: " + documentSnapshot.exists());

                    User myUser = documentSnapshot.toObject(User.class);
                    if (myUser == null) {
                        Log.e(TAG, "❌ myUser is null even though doc exists!");
                        Log.e(TAG, "   Doc data: " + documentSnapshot.getData());
                        Toast.makeText(this, getString(R.string.error_user_not_found), Toast.LENGTH_SHORT).show();
                        return;
                    }

                    Log.d(TAG, "✅ myUser object created:");
                    Log.d(TAG, "   - UID: " + myUser.uid);
                    Log.d(TAG, "   - Display name: " + myUser.displayName);
                    Log.d(TAG, "   - Email: " + myUser.email);

                    Log.d(TAG, "📝 Creating friend request in target's collection...");
                    db.collection("users")
                            .document(targetUid)
                            .collection("friendRequests")
                            .document(myUid)
                            .set(myUser)
                            .addOnSuccessListener(aVoid -> {
                                Log.d(TAG, "✅ Friend request created in target's friendRequests");
                                Log.d(TAG, "   Path: /users/" + targetUid + "/friendRequests/" + myUid);

                                Log.d(TAG, "📝 Creating sent request in my collection...");
                                db.collection("users")
                                        .document(myUid)
                                        .collection("sentRequests")
                                        .document(targetUid)
                                        .set(targetUser)
                                        .addOnSuccessListener(aVoid1 -> {
                                            Log.d(TAG, "───────────────────────────────────────");
                                            Log.d(TAG, "✅ sendFriendRequest() SUCCESS!");
                                            Log.d(TAG, "   Path: /users/" + myUid + "/sentRequests/" + targetUid);
                                            Log.d(TAG, "═══════════════════════════════════════");

                                            Toast.makeText(this, getString(R.string.friend_request_sent), Toast.LENGTH_SHORT).show();

                                            // Send push notification to target user
                                            NotificationHelper.notifyFriendRequest(this, targetUid);

                                            // Update status → "sent"
                                            userStatusMap.put(targetUid, "sent");
                                            if (searchAdapter != null) {
                                                searchAdapter.notifyDataSetChanged();
                                            }

                                            loadSentRequests();
                                        })
                                        .addOnFailureListener(e -> {
                                            Log.e(TAG, "───────────────────────────────────────");
                                            Log.e(TAG, "❌ Error creating sent request");
                                            Log.e(TAG, "   Error class: " + e.getClass().getSimpleName());
                                            Log.e(TAG, "   Error message: " + e.getMessage());
                                            Log.e(TAG, "   Path: /users/" + myUid + "/sentRequests/" + targetUid);
                                            Log.e(TAG, "───────────────────────────────────────");

                                            Toast.makeText(this, getString(R.string.request_send_error) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                                        });
                            })
                            .addOnFailureListener(e -> {
                                Log.e(TAG, "───────────────────────────────────────");
                                Log.e(TAG, "❌ Error creating friend request");
                                Log.e(TAG, "   Error class: " + e.getClass().getSimpleName());
                                Log.e(TAG, "   Error message: " + e.getMessage());
                                Log.e(TAG, "   Path: /users/" + targetUid + "/friendRequests/" + myUid);

                                if (e.getMessage() != null && e.getMessage().contains("PERMISSION_DENIED")) {
                                    Log.e(TAG, "❌ PERMISSION_DENIED - Check Firestore rules!");
                                    Log.e(TAG, "❌ Required: allow write to /users/{uid}/friendRequests");
                                }

                                Log.e(TAG, "───────────────────────────────────────");
                                Toast.makeText(this, getString(R.string.request_send_error) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                            });
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "───────────────────────────────────────");
                    Log.e(TAG, "❌ Error loading current user");
                    Log.e(TAG, "   Error class: " + e.getClass().getSimpleName());
                    Log.e(TAG, "   Error message: " + e.getMessage());
                    Log.e(TAG, "   Path: /users/" + myUid);

                    if (e.getMessage() != null && e.getMessage().contains("PERMISSION_DENIED")) {
                        Log.e(TAG, "❌ PERMISSION_DENIED - Cannot read current user profile!");
                    }

                    Log.e(TAG, "───────────────────────────────────────");
                    Toast.makeText(this, getString(R.string.error_user_not_found) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }

    /**
     * GỠ CHẶN
     */
    private void unblockUserFromSearch(User user) {
        new android.app.AlertDialog.Builder(this)
                .setTitle(getString(R.string.unblock))
                .setMessage(getString(R.string.unblock_confirm, user.displayName))
                .setPositiveButton(getString(R.string.unblock), (dialog, which) -> {
                    performUnblockFromSearch(user);
                })
                .setNegativeButton(getString(R.string.cancel), null)
                .show();
    }

    private void performUnblockFromSearch(User user) {
        String myUid = currentUser.getUid();

        db.collection("users")
                .document(myUid)
                .collection("blockedUsers")
                .document(user.uid)
                .delete()
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, getString(R.string.unblock_success, user.displayName), Toast.LENGTH_SHORT).show();
                    blockedStatusMap.put(user.uid, false);
                    updateSearchAdapter();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, getString(R.string.error_unblock_user) + ": " + e.getMessage(), Toast.LENGTH_SHORT).show();
                });
    }
}
