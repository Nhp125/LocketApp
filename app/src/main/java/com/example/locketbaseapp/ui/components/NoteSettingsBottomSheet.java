package com.example.locketbaseapp.ui.components;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.RelativeLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.example.locketbaseapp.R;
import com.google.android.material.bottomsheet.BottomSheetDialogFragment;

public class NoteSettingsBottomSheet extends BottomSheetDialogFragment {

    // Interfaces for callback
    public interface NoteSettingsListener {
        void onSettingsSaved(int audienceMode, int durationHours);
        void onCustomAudienceRequested();
    }

    private NoteSettingsListener listener;
    
    // Default values
    private int selectedAudience = 0; // 0: Friends, 1: Custom, 2: Private
    private int selectedDuration = 24; // Hours

    // UI Elements
    private ImageView checkFriends, checkCustom, checkPrivate;
    private ImageView check24h, check12h, check6h, check3h;
    
    public NoteSettingsBottomSheet(NoteSettingsListener listener, int currentAudience, int currentDuration) {
        this.listener = listener;
        this.selectedAudience = currentAudience;
        this.selectedDuration = currentDuration;
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.bottom_sheet_note_settings, container, false);

        // Bind UI
        RelativeLayout optionFriends = view.findViewById(R.id.optionFriends);
        RelativeLayout optionCustom = view.findViewById(R.id.optionCustom);
        RelativeLayout optionPrivate = view.findViewById(R.id.optionPrivate);
        
        checkFriends = view.findViewById(R.id.checkFriends);
        checkCustom = view.findViewById(R.id.checkCustom);
        checkPrivate = view.findViewById(R.id.checkPrivate);

        // ... existing duration binding ...
        RelativeLayout option24h = view.findViewById(R.id.option24h);
        RelativeLayout option12h = view.findViewById(R.id.option12h);
        RelativeLayout option6h = view.findViewById(R.id.option6h);
        RelativeLayout option3h = view.findViewById(R.id.option3h);

        check24h = view.findViewById(R.id.check24h);
        check12h = view.findViewById(R.id.check12h);
        check6h = view.findViewById(R.id.check6h);
        check3h = view.findViewById(R.id.check3h);
        
        TextView btnCancel = view.findViewById(R.id.btnCancelSettings);
        TextView btnSave = view.findViewById(R.id.btnSaveSettings);

        // Init UI state
        updateAudienceUI();
        updateDurationUI();

        // Listeners - Audience
        optionFriends.setOnClickListener(v -> { selectedAudience = 0; updateAudienceUI(); });
        optionCustom.setOnClickListener(v -> { 
            selectedAudience = 1; 
            updateAudienceUI();
            if (listener != null) listener.onCustomAudienceRequested();
        });
        optionPrivate.setOnClickListener(v -> { selectedAudience = 2; updateAudienceUI(); });

        // Listeners - Duration
        option24h.setOnClickListener(v -> { selectedDuration = 24; updateDurationUI(); });
        option12h.setOnClickListener(v -> { selectedDuration = 12; updateDurationUI(); });
        option6h.setOnClickListener(v -> { selectedDuration = 6; updateDurationUI(); });
        option3h.setOnClickListener(v -> { selectedDuration = 3; updateDurationUI(); });

        // Action Buttons
        btnCancel.setOnClickListener(v -> dismiss());
        btnSave.setOnClickListener(v -> {
            if (listener != null) {
                listener.onSettingsSaved(selectedAudience, selectedDuration);
            }
            dismiss();
        });

        return view;
    }

    private void updateAudienceUI() {
        checkFriends.setVisibility(selectedAudience == 0 ? View.VISIBLE : View.GONE);
        checkCustom.setVisibility(selectedAudience == 1 ? View.VISIBLE : View.GONE);
        checkPrivate.setVisibility(selectedAudience == 2 ? View.VISIBLE : View.GONE);
    }

    private void updateDurationUI() {
        check24h.setVisibility(selectedDuration == 24 ? View.VISIBLE : View.GONE);
        check12h.setVisibility(selectedDuration == 12 ? View.VISIBLE : View.GONE);
        check6h.setVisibility(selectedDuration == 6 ? View.VISIBLE : View.GONE);
        check3h.setVisibility(selectedDuration == 3 ? View.VISIBLE : View.GONE);
    }
    
    @Override
    public int getTheme() {
        return R.style.Theme_LocketClone_BottomSheet;
    }
}
