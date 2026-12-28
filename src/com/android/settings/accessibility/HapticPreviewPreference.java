/*
 * Copyright (C) 2026 PixelExperience-Reborn
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.settings.accessibility;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.database.ContentObserver;
import android.media.AudioManager;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.os.VibrationAttributes;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.os.vibrator.HapticStrength;
import android.provider.Settings;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.preference.Preference;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.accessibility.AlarmVibrationIntensityPreferenceController.AlarmVibrationPreferenceConfig;
import com.android.settings.accessibility.HapticFeedbackIntensityPreferenceController.HapticFeedbackVibrationPreferenceConfig;
import com.android.settings.accessibility.HapticPixelsView.Pattern;
import com.android.settings.accessibility.HapticPixelsView.Pulse;
import com.android.settings.accessibility.MediaVibrationIntensityPreferenceController.MediaVibrationPreferenceConfig;
import com.android.settings.accessibility.NotificationVibrationIntensityPreferenceController.NotificationVibrationPreferenceConfig;
import com.android.settingslib.widget.SettingsThemeHelper;

import java.util.ArrayList;
import java.util.List;

/**
 * A live preview at the top of the vibration screen: a grid of dots that each vibration runs
 * through as a wave, and the vibrations to try.
 *
 * <p>Everything follows the system settings: a vibration plays through the vibrator service
 * with the usage it has in the system (touch, ringtone, notification, alarm, media), so the
 * intensity the user set below applies to it as to every vibration of that kind, and it is not
 * played where the system would not play it (vibration off, intensity off, silent mode). The
 * preview shows the strength of each kind, in percent where the sliders set it, where the
 * vibrations of that kind play, and follows the changes.
 */
public class HapticPreviewPreference extends Preference {
    /** Strength of the wave for each intensity, from off to high. */
    private static final float[] GAINS = {0, 0.45f, 0.72f, 1f};

    @VisibleForTesting
    static final int KIND_TOUCH = 0;
    @VisibleForTesting
    static final int KIND_RING = 1;
    @VisibleForTesting
    static final int KIND_NOTIFICATION = 2;
    @VisibleForTesting
    static final int KIND_ALARM = 3;
    @VisibleForTesting
    static final int KIND_MEDIA = 4;

    private static final int[] KIND_NAMES = {
            R.string.pe_haptic_kind_touch, R.string.pe_haptic_kind_ring,
            R.string.pe_haptic_kind_notification, R.string.pe_haptic_kind_alarm,
            R.string.pe_haptic_kind_media};
    private static final int[] KIND_USAGES = {
            VibrationAttributes.USAGE_TOUCH, VibrationAttributes.USAGE_RINGTONE,
            VibrationAttributes.USAGE_NOTIFICATION, VibrationAttributes.USAGE_ALARM,
            VibrationAttributes.USAGE_MEDIA};
    /** Where the vibrations of each kind play: what the slider of that kind changes. */
    private static final int[] KIND_USES = {
            R.string.pe_haptic_use_touch, R.string.pe_haptic_use_ring,
            R.string.pe_haptic_use_notification, R.string.pe_haptic_use_alarm,
            R.string.pe_haptic_use_media};
    private static final int[] LEVEL_NAMES = {
            R.string.pe_haptic_level_off, R.string.pe_haptic_level_low,
            R.string.pe_haptic_level_medium, R.string.pe_haptic_level_high};

    /** A vibration to try: its name, its kind, what plays and how the grid shows it. */
    @VisibleForTesting
    static final class Sample {
        final int mName;
        final int mKind;
        final VibrationEffect mEffect;
        final Pattern mPattern;
        /** Played instead where the vibrator cannot play {@link #mEffect}. */
        @Nullable final VibrationEffect mFallback;

        Sample(int name, int kind, VibrationEffect effect, Pattern pattern) {
            this(name, kind, effect, null, pattern);
        }

        Sample(int name, int kind, VibrationEffect effect, @Nullable VibrationEffect fallback,
                Pattern pattern) {
            mName = name;
            mKind = kind;
            mEffect = effect;
            mFallback = fallback;
            mPattern = pattern;
        }

        VibrationEffect effectFor(Vibrator vibrator) {
            return mFallback != null && !vibrator.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK) ? mFallback : mEffect;
        }
    }

    // Touch effects last a few tens of ms: their 200 ms are shown over 1.2 s.
    private static Pattern touch(float length, float amplitude) {
        return new Pattern(200, 1200, 9, new Pulse(10, length, amplitude));
    }

    // One round of Telecom's default ring vibration: two priming taps, then a ramp to the peak.
    // The pause that ends the round is left out: nothing follows it here. The grid draws the
    // taps longer than their 12 ms, or they would not be seen, and the ramp as one held pulse
    // that rises from 30% (77 of 255) to full strength, slowly at first, like the amplitudes.
    private static final long[] RING_TIMINGS = {
            0, 12, 250, 12, 500,
            50, 50, 50, 50, 50, 50, 50, 50, 50, 50, 50, 50, 50, 50, 300};
    private static final int[] RING_AMPLITUDES = {
            0, 255, 0, 255, 0,
            77, 77, 78, 79, 81, 84, 87, 93, 101, 114, 133, 162, 205, 255, 255};
    // The default notification vibration (config_defaultNotificationVibePattern).
    private static final long[] NOTIFICATION_TIMINGS = {0, 350, 250, 350};
    // An alarm clock's pattern: half a second on, half a second off, twice.
    private static final long[] ALARM_TIMINGS = {0, 500, 500, 500};

    @VisibleForTesting
    static final Sample[] SAMPLES = {
            new Sample(R.string.pe_haptic_effect_click, KIND_TOUCH,
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK),
                    touch(34, 0.9f)),
            new Sample(R.string.pe_haptic_effect_double_click, KIND_TOUCH,
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK),
                    new Pattern(200, 1200, 9, new Pulse(10, 34, 0.9f), new Pulse(120, 34, 0.9f))),
            new Sample(R.string.pe_haptic_effect_tick, KIND_TOUCH,
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK),
                    touch(16, 0.5f)),
            new Sample(R.string.pe_haptic_effect_thud, KIND_TOUCH,
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_THUD),
                    touch(120, 1f)),
            new Sample(R.string.pe_haptic_effect_pop, KIND_TOUCH,
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_POP),
                    touch(22, 0.75f)),
            new Sample(R.string.pe_haptic_effect_heavy_click, KIND_TOUCH,
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK),
                    touch(56, 1f)),
            new Sample(R.string.pe_haptic_effect_ring, KIND_RING,
                    VibrationEffect.createWaveform(RING_TIMINGS, RING_AMPLITUDES, -1),
                    new Pattern(1800, 1800, 11, new Pulse(0, 12, 0.9f), new Pulse(262, 12, 0.9f),
                            Pulse.held(774, 1000, 0.3f, 1f, 700))),
            new Sample(R.string.pe_haptic_effect_notification, KIND_NOTIFICATION,
                    VibrationEffect.createWaveform(NOTIFICATION_TIMINGS, -1),
                    new Pattern(1100, 1100, 11, new Pulse(0, 350, 0.9f), new Pulse(600, 350, 0.9f))),
            new Sample(R.string.pe_haptic_effect_alarm, KIND_ALARM,
                    VibrationEffect.createWaveform(ALARM_TIMINGS, -1),
                    new Pattern(1600, 1600, 11, new Pulse(0, 500, 1f), new Pulse(1000, 500, 1f))),
            new Sample(R.string.pe_haptic_effect_media, KIND_MEDIA,
                    VibrationEffect.startComposition()
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.5f)
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 0.75f, 90)
                            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, 1f, 90)
                            .compose(),
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK),
                    new Pattern(300, 1200, 9, new Pulse(0, 20, 0.5f), new Pulse(105, 20, 0.75f),
                            new Pulse(210, 20, 1f))),
    };

    private final Vibrator mVibrator;
    private final VibrationPreferenceConfig[] mConfigs;
    /** Whether the sliders set the strength in percent rather than the intensity levels. */
    private final boolean mSetsStrength;
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final ContentObserver mObserver = new ContentObserver(mHandler) {
        @Override
        public void onChange(boolean selfChange, @Nullable Uri uri) {
            onSettingChanged(uri);
        }
    };
    private final BroadcastReceiver mRingerModeReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            refresh();
        }
    };
    private boolean mRegistered;

    private int mSelected;
    private float mOriginX = 0.5f;
    private float mOriginY = 0.5f;
    private boolean mShownOnce;

    @Nullable private HapticPixelsView mPixels;
    @Nullable private TextView mName;
    @Nullable private TextView mMeta;
    @Nullable private TextView mUse;
    @Nullable private TextView mOffLabel;
    @Nullable private TextView mSpeed;
    @Nullable private View mPlay;
    private final List<TextView> mChips = new ArrayList<>();

    public HapticPreviewPreference(@NonNull Context context) {
        this(context, null);
    }

    public HapticPreviewPreference(@NonNull Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        setLayoutResource(R.layout.pe_haptic_preview);
        setSelectable(false);
        setPersistent(false);
        mVibrator = context.getSystemService(Vibrator.class);
        mConfigs = new VibrationPreferenceConfig[] {
                new HapticFeedbackVibrationPreferenceConfig(context),
                new RingVibrationPreferenceConfig(context),
                new NotificationVibrationPreferenceConfig(context),
                new AlarmVibrationPreferenceConfig(context),
                new MediaVibrationPreferenceConfig(context)};
        mSetsStrength = VibrationPreferenceConfig.isStrengthSupported(context);
    }

    @Override
    public void onAttached() {
        super.onAttached();
        if (mRegistered) {
            return;
        }
        mRegistered = true;
        final Context context = getContext();
        context.getContentResolver().registerContentObserver(
                Settings.System.getUriFor(VibrationPreferenceConfig.MAIN_SWITCH_SETTING_KEY),
                false, mObserver);
        context.getContentResolver().registerContentObserver(
                Settings.System.getUriFor(Settings.System.HAPTIC_FEEDBACK_ENABLED),
                false, mObserver);
        for (VibrationPreferenceConfig config : mConfigs) {
            context.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(config.getSettingKey()), false, mObserver);
            context.getContentResolver().registerContentObserver(
                    Settings.System.getUriFor(config.getStrengthSettingKey()), false, mObserver);
        }
        context.registerReceiver(mRingerModeReceiver,
                new IntentFilter(AudioManager.INTERNAL_RINGER_MODE_CHANGED_ACTION));
    }

    @Override
    public void onDetached() {
        if (mRegistered) {
            mRegistered = false;
            final Context context = getContext();
            context.getContentResolver().unregisterContentObserver(mObserver);
            context.unregisterReceiver(mRingerModeReceiver);
        }
        if (mPixels != null) {
            mPixels.stop();
        }
        super.onDetached();
    }

    @Override
    public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
        super.onBindViewHolder(holder);
        holder.setDividerAllowedAbove(false);
        holder.setDividerAllowedBelow(false);
        final View root = holder.itemView;
        if (SettingsThemeHelper.isExpressiveTheme(getContext())) {
            // The settings list already insets its items.
            root.setPaddingRelative(0, root.getPaddingTop(), 0, root.getPaddingBottom());
        }
        mPixels = root.findViewById(R.id.pe_haptic_pixels);
        mName = root.findViewById(R.id.pe_haptic_name);
        mMeta = root.findViewById(R.id.pe_haptic_meta);
        mUse = root.findViewById(R.id.pe_haptic_use);
        final TextView strengthHint = root.findViewById(R.id.pe_haptic_strength_hint);
        strengthHint.setVisibility(mSetsStrength ? View.VISIBLE : View.GONE);
        strengthHint.setText(getContext().getString(R.string.pe_haptic_strength_hint,
                HapticStrengthText.format(getContext(), HapticStrength.MIN),
                HapticStrengthText.format(getContext(), HapticStrength.MAX)));
        mOffLabel = root.findViewById(R.id.pe_haptic_off);
        mSpeed = root.findViewById(R.id.pe_haptic_speed);
        mPlay = root.findViewById(R.id.pe_haptic_play);
        // The wave starts from the finger only where the dots are touched; the replay button,
        // the chips and the sliders start it from the middle.
        mPixels.setOnTapListener((x, y) -> {
            mOriginX = x;
            mOriginY = y;
            play(true);
        });
        mPlay.setOnClickListener(v -> playFromMiddle(true));

        mChips.clear();
        final ViewGroup touchRow = root.findViewById(R.id.pe_haptic_touch_chips);
        final ViewGroup alertRow = root.findViewById(R.id.pe_haptic_alert_chips);
        touchRow.removeAllViews();
        alertRow.removeAllViews();
        final LayoutInflater inflater = LayoutInflater.from(getContext());
        for (int i = 0; i < SAMPLES.length; i++) {
            final ViewGroup row = SAMPLES[i].mKind == KIND_TOUCH ? touchRow : alertRow;
            final TextView chip = (TextView) inflater.inflate(R.layout.pe_haptic_chip, row, false);
            chip.setText(SAMPLES[i].mName);
            final int index = i;
            chip.setOnClickListener(v -> {
                mSelected = index;
                playFromMiddle(true);
            });
            row.addView(chip);
            mChips.add(chip);
        }
        refresh();
        if (!mShownOnce) {
            // Show the wave once when the screen opens, without vibrating.
            mShownOnce = true;
            mPixels.post(() -> playFromMiddle(false));
        }
    }

    private void onSettingChanged(@Nullable Uri uri) {
        refresh();
        // Show the new strength of the vibration in view; the slider plays it already.
        final VibrationPreferenceConfig config = mConfigs[SAMPLES[mSelected].mKind];
        if (uri != null && (uri.equals(Settings.System.getUriFor(config.getSettingKey()))
                || uri.equals(Settings.System.getUriFor(config.getStrengthSettingKey())))) {
            playFromMiddle(false);
        }
    }

    private void playFromMiddle(boolean vibrate) {
        mOriginX = 0.5f;
        mOriginY = 0.5f;
        play(vibrate);
    }

    /** Runs the wave of the selected vibration, and plays it if {@code vibrate}. */
    private void play(boolean vibrate) {
        final Sample sample = SAMPLES[mSelected];
        final float gain = gain(sample.mKind);
        if (vibrate && gain > 0 && mVibrator != null) {
            mVibrator.vibrate(sample.effectFor(mVibrator), VibrationPreferenceConfig
                    .createPreviewVibrationAttributes(KIND_USAGES[sample.mKind]));
        }
        refresh();
        if (mPixels != null) {
            mPixels.play(sample.mPattern, gain, mOriginX, mOriginY);
        }
    }

    /** The intensity the system plays a vibration of this kind with, from 0 (off) to 3. */
    private int level(int kind) {
        final int level = mConfigs[kind].readIntensity();
        return Math.max(0, Math.min(LEVEL_NAMES.length - 1, level));
    }

    /** The strength of this kind in percent, as the sliders set it, or 0 when it is off. */
    private int strength(int kind) {
        return mConfigs[kind].readStrength();
    }

    private float gain(int kind) {
        if (!mConfigs[kind].isPreferenceEnabled()) {
            return 0;
        }
        return mSetsStrength ? strength(kind) / 100f : GAINS[level(kind)];
    }

    private void refresh() {
        if (mName == null || mMeta == null || mUse == null || mOffLabel == null || mSpeed == null
                || mPixels == null) {
            return;
        }
        final Context context = getContext();
        final Sample sample = SAMPLES[mSelected];
        final VibrationPreferenceConfig config = mConfigs[sample.mKind];
        final int level = level(sample.mKind);
        final CharSequence name = context.getText(sample.mName);
        final CharSequence strength = mSetsStrength && level > 0
                ? HapticStrengthText.format(context, strength(sample.mKind))
                : context.getText(LEVEL_NAMES[level]);
        final CharSequence meta = context.getString(R.string.pe_haptic_meta,
                context.getText(KIND_NAMES[sample.mKind]), strength);
        mName.setText(name);
        mMeta.setText(meta);
        mUse.setText(KIND_USES[sample.mKind]);

        final int off;
        if (!VibrationPreferenceConfig.isMainVibrationSwitchEnabled(
                context.getContentResolver())) {
            off = R.string.pe_haptic_vibration_off;
        } else if (!config.isPreferenceEnabled()) {
            off = R.string.pe_haptic_silent_mode;
        } else if (level == 0) {
            off = R.string.pe_haptic_vibration_off;
        } else {
            off = 0;
        }
        mOffLabel.setVisibility(off == 0 ? View.GONE : View.VISIBLE);
        if (off != 0) {
            mOffLabel.setText(off);
        }

        final int slowdown = sample.mPattern.slowdown();
        mSpeed.setText(slowdown == 1
                ? context.getText(R.string.pe_haptic_real_time)
                : context.getResources().getQuantityString(
                        R.plurals.pe_haptic_slowed_down, slowdown, slowdown));

        mPixels.setContentDescription(context.getString(R.string.pe_haptic_replay_description,
                name, off == 0 ? meta : context.getText(off)) + ". "
                + context.getText(KIND_USES[sample.mKind]));
        for (int i = 0; i < mChips.size(); i++) {
            mChips.get(i).setSelected(i == mSelected);
        }
    }
}
