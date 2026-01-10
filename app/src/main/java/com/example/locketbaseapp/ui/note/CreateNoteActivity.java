package com.example.locketbaseapp.ui.note;

import android.os.Bundle;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.bumptech.glide.Glide;
import com.example.locketbaseapp.R;
import com.example.locketbaseapp.model.User;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;

import android.view.View;
import android.widget.ImageButton;

import com.example.locketbaseapp.ui.components.NoteSettingsBottomSheet;
import com.example.locketbaseapp.ui.components.IconPickerBottomSheet;
import java.util.ArrayList;
import java.util.List;

public class CreateNoteActivity extends AppCompatActivity {

    private EditText etNoteContent;
    private ImageView imgMyAvatar;
    private TextView btnShare;
    private ImageButton btnNoteSettings, btnInsertIcon;

    // Default settings
    private int audienceMode = 0; // 0: Friends, 1: Custom, 2: Private
    private int durationHours = 24;
    private List<String> selectedFriendIds = new ArrayList<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_note);

        etNoteContent = findViewById(R.id.etNoteContent);
        imgMyAvatar = findViewById(R.id.imgMyAvatar);
        btnShare = findViewById(R.id.btnShare);
        btnNoteSettings = findViewById(R.id.btnNoteSettings);
        btnInsertIcon = findViewById(R.id.btnInsertIcon);
        
        findViewById(R.id.btnClose).setOnClickListener(v -> finish());

        loadMyAvatar();

        btnShare.setOnClickListener(v -> shareNote());

        btnNoteSettings.setOnClickListener(v -> {
            NoteSettingsBottomSheet bottomSheet = new NoteSettingsBottomSheet(
                new NoteSettingsBottomSheet.NoteSettingsListener() {
                    @Override
                    public void onSettingsSaved(int mode, int duration) {
                        audienceMode = mode;
                        durationHours = duration;
                        Toast.makeText(CreateNoteActivity.this, getString(R.string.settings_saved), Toast.LENGTH_SHORT).show();
                    }

                    @Override
                    public void onCustomAudienceRequested() {
                         showCustomAudiencePicker();
                    }
                }, audienceMode, durationHours
            );
            bottomSheet.show(getSupportFragmentManager(), "NoteSettings");
        });

        btnInsertIcon.setOnClickListener(v -> {
             IconPickerBottomSheet iconPicker = new IconPickerBottomSheet(icon -> {
                 etNoteContent.append(icon);
             });
             iconPicker.show(getSupportFragmentManager(), "IconPicker");
        });
    }

    private void showIconPicker(View anchor) {
         // Deprecated in favor of BottomSheet
    }

    private void showCustomAudiencePicker() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();

        FirebaseFirestore.getInstance().collection("users").document(uid).collection("friends").get()
            .addOnSuccessListener(snapshots -> {
                List<String> names = new ArrayList<>();
                List<String> ids = new ArrayList<>();
                boolean[] checkedItems = new boolean[snapshots.size()];

                int i = 0;
                for (com.google.firebase.firestore.DocumentSnapshot doc : snapshots) {
                    names.add(doc.getString("displayName"));
                    ids.add(doc.getId());
                    if (selectedFriendIds.contains(doc.getId())) {
                        checkedItems[i] = true;
                    }
                    i++;
                }

                new androidx.appcompat.app.AlertDialog.Builder(this)
                    .setTitle(getString(R.string.dialog_select_audience))
                    .setMultiChoiceItems(names.toArray(new String[0]), checkedItems, (dialog, which, isChecked) -> {
                        String id = ids.get(which);
                        if (isChecked) {
                            if (!selectedFriendIds.contains(id)) selectedFriendIds.add(id);
                        } else {
                            selectedFriendIds.remove(id);
                        }
                    })
                    .setPositiveButton(getString(R.string.btn_save), (dialog, which) -> {
                        Toast.makeText(this, getString(R.string.toast_friends_selected, selectedFriendIds.size()), Toast.LENGTH_SHORT).show();
                    })
                    .show();
            });
    }

    private void loadMyAvatar() {
        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    User me = documentSnapshot.toObject(User.class);
                    if (me != null && me.photoUrl != null) {
                        Glide.with(this).load(me.photoUrl).into(imgMyAvatar);
                    }
                });
    }

    private void shareNote() {
        String content = etNoteContent.getText().toString().trim();
        if (content.isEmpty()) {
            Toast.makeText(this, getString(R.string.please_enter_content), Toast.LENGTH_SHORT).show();
            return;
        }

        if (FirebaseAuth.getInstance().getCurrentUser() == null) return;
        String uid = FirebaseAuth.getInstance().getCurrentUser().getUid();
        
        FirebaseFirestore.getInstance().collection("users").document(uid)
                .update(
                        "noteContent", content,
                        "noteTimestamp", FieldValue.serverTimestamp(),
                        "noteAudience", audienceMode,
                        "noteDuration", durationHours,
                        "noteVisibleTo", selectedFriendIds
                )
                .addOnSuccessListener(aVoid -> {
                    Toast.makeText(this, getString(R.string.note_shared), Toast.LENGTH_SHORT).show();
                    finish();
                })
                .addOnFailureListener(e -> {
                    Toast.makeText(this, getString(R.string.error_prefix, e.getMessage()), Toast.LENGTH_SHORT).show();
                });
    }
}
