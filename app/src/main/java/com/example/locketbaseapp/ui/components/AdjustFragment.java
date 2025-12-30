package com.example.locketbaseapp.ui.components;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.locketbaseapp.R;

public class AdjustFragment extends Fragment {

    private SeekBar brightnessSeekBar;
    private SeekBar contrastSeekBar;
    private TextView brightnessValue;
    private TextView contrastValue;
    private OnAdjustListener listener;

    private float initialBrightness = 1.0f;
    private float initialContrast = 1.0f;

    public interface OnAdjustListener {
        void onBrightnessChanged(float value);
        void onContrastChanged(float value);
    }

    public static AdjustFragment newInstance(float brightness, float contrast) {
        AdjustFragment fragment = new AdjustFragment();
        Bundle args = new Bundle();
        args.putFloat("brightness", brightness);
        args.putFloat("contrast", contrast);
        fragment.setArguments(args);
        return fragment;
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (getArguments() != null) {
            initialBrightness = getArguments().getFloat("brightness", 1.0f);
            initialContrast = getArguments().getFloat("contrast", 1.0f);
        }

        if (getActivity() instanceof OnAdjustListener) {
            listener = (OnAdjustListener) getActivity();
        }
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        View view = inflater.inflate(R.layout.fragment_adjust, container, false);

        brightnessSeekBar = view.findViewById(R.id.brightnessSeekBar);
        contrastSeekBar = view.findViewById(R.id.contrastSeekBar);
        brightnessValue = view.findViewById(R.id.brightnessValue);
        contrastValue = view.findViewById(R.id.contrastValue);

        brightnessSeekBar.setProgress((int) (initialBrightness * 100));
        contrastSeekBar.setProgress((int) (initialContrast * 100));

        brightnessSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                brightnessValue.setText(String.valueOf(progress));
                if (listener != null && fromUser) {
                    float brightness = progress / 100.0f;
                    listener.onBrightnessChanged(brightness);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        contrastSeekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                contrastValue.setText(String.valueOf(progress));
                if (listener != null && fromUser) {
                    float contrast = progress / 100.0f;
                    listener.onContrastChanged(contrast);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar seekBar) {}

            @Override
            public void onStopTrackingTouch(SeekBar seekBar) {}
        });

        return view;
    }
}
