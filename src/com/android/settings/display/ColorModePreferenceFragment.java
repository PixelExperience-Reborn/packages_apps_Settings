/*
 * Copyright (C) 2017 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License"); you may not use this file
 * except in compliance with the License. You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software distributed under the
 * License is distributed on an "AS IS" BASIS, WITHOUT WARRANTIES OR CONDITIONS OF ANY
 * KIND, either express or implied. See the License for the specific language governing
 * permissions and limitations under the License.
 */
package com.android.settings.display;

import static android.hardware.display.ColorDisplayManager.COLOR_MODE_AUTOMATIC;
import static android.hardware.display.ColorDisplayManager.COLOR_MODE_BOOSTED;
import static android.hardware.display.ColorDisplayManager.COLOR_MODE_NATURAL;

import android.app.Activity;
import android.app.WallpaperColors;
import android.app.WallpaperManager;
import android.app.settings.SettingsEnums;
import android.content.ContentResolver;
import android.content.Context;
import android.content.SharedPreferences;
import android.database.ContentObserver;
import android.graphics.Bitmap;
import android.graphics.Color;
import android.hardware.display.ColorDisplayManager;
import android.hardware.display.DisplayCalibration;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings.Secure;
import android.transition.ChangeBounds;
import android.transition.TransitionManager;
import android.util.ArrayMap;
import android.util.Log;
import android.view.View;
import android.view.ViewGroup;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.LinearLayout;
import android.widget.RadioButton;
import android.widget.Switch;
import android.widget.TextView;

import androidx.annotation.VisibleForTesting;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.display.colorlab.ChannelGainView;
import com.android.settings.display.colorlab.ColorLabGamut;
import com.android.settings.display.colorlab.GamutDiagramView;
import com.android.settings.display.colorlab.LabRangeView;
import com.android.settings.display.colorlab.LabSliderView;
import com.android.settings.display.colorlab.PreviewSceneView;
import com.android.settings.display.colorlab.SharedTextSize;
import com.android.settings.display.colorlab.WhitePointPadView;
import com.android.settings.search.BaseSearchIndexProvider;
import com.android.settingslib.search.SearchIndexable;
import com.android.settingslib.search.SearchIndexableRaw;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.LayoutPreference;
import com.android.settingslib.widget.SettingsThemeHelper;

import com.google.android.material.materialswitch.MaterialSwitch;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * PixelExperience: the color screen. Reference images to judge by, the chromaticity diagram
 * of the selected color mode with its white point, the color modes, the white balance and
 * adjustments on top of the mode.
 *
 * <p>The color mode goes through {@link ColorDisplayManager}; the white balance and the
 * adjustments are the {@code Secure.DISPLAY_CALIBRATION_*} settings, which ColorDisplayService
 * turns into a color matrix. Holding the diagram shows the screen without them.
 */
// LINT.IfChange
@SearchIndexable
public class ColorModePreferenceFragment extends SettingsPreferenceFragment implements
        LabRangeView.OnValueChangeListener, WhitePointPadView.OnWhitePointChangeListener,
        GamutDiagramView.OnCompareListener {

    private static final String TAG = "ColorModeFragment";

    private static final String KEY_COLOR_MODE_PREFIX = "color_mode_";
    private static final String KEY_PREVIEW = "pe_color_lab_preview";
    private static final String KEY_GAMUT = "pe_color_lab_gamut";
    private static final String KEY_WHITE = "pe_color_lab_white";
    private static final String KEY_ADJUST = "pe_color_lab_adjust";

    private static final String PREFS = "pe_color_lab";
    private static final String PREF_SCENE = "scene";
    private static final String PREF_CUSTOM_CCT = "custom_cct";
    private static final String PREF_CUSTOM_TINT = "custom_tint";

    /**
     * White balance presets as {temperature, tint}: warm and cool where the stock firmware
     * puts them, standard at D65.
     */
    private static final int[][] PRESETS = {{6100, 0}, {6500, 0}, {6900, 0}};

    /** Writes during a drag are batched at about this interval. */
    private static final long WRITE_DELAY_MS = 40;
    private static final long PREVIEW_TRANSITION_MS = 250;
    private static final float PREVIEW_SELECTED_WEIGHT = 1.7f;
    /** Height the wallpaper is scaled to for its reference image. */
    private static final int WALLPAPER_PREVIEW_HEIGHT = 360;
    private static final float DISABLED_ALPHA = 0.38f;

    private static final int[] SCENES = {
            PreviewSceneView.SCENE_CITRUS,
            PreviewSceneView.SCENE_DUSK,
            PreviewSceneView.SCENE_WALLPAPER,
    };

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final ArrayMap<String, Integer> mPendingWrites = new ArrayMap<>();
    private final Runnable mFlushWrites = this::flushWrites;

    private ColorDisplayManager mColorDisplayManager;
    private ContentObserver mAccessibilityObserver;
    private SharedPreferences mPrefs;
    private boolean mResumed;

    // Reference images.
    private ViewGroup mPreviewContainer;
    private final View[] mPreviewFrames = new View[SCENES.length];
    private PreviewSceneView mWallpaperScene;
    private int mScene;

    // Gamut and color modes.
    private GamutDiagramView mDiagram;
    private TextView mGamutName;
    private TextView mGamutWhite;
    private View mLegendOther;
    private LinearLayout mModeContainer;
    private TextView mModeSummary;
    private final ArrayMap<Integer, TextView> mModeButtons = new ArrayMap<>();
    private int mColorMode;
    private boolean mComparing;

    // White balance.
    private WhitePointPadView mPad;
    private TextView mKelvin;
    private TextView mTintText;
    private TextView mWhiteReset;
    private final TextView[] mPresetChips = new TextView[PRESETS.length];
    private TextView mCustomChip;
    private View mAdaptive;
    private MaterialSwitch mAdaptiveSwitch;
    private int mCct = DisplayCalibration.CCT_DEFAULT;
    private int mTint = DisplayCalibration.TINT_DEFAULT;

    // Adjustments.
    private MaterialSwitch mAdjustSwitch;
    private final ChannelGainView[] mChannels = new ChannelGainView[3];
    private LabSliderView mHue;
    private TextView mHueValue;
    private LabSliderView mSaturation;
    private TextView mSaturationValue;
    private TextView mAdjustReset;
    private final List<View> mAdjustLabels = new ArrayList<>();
    private boolean mAdjustEnabled;
    private final int[] mGains = {DisplayCalibration.GAIN_DEFAULT,
            DisplayCalibration.GAIN_DEFAULT, DisplayCalibration.GAIN_DEFAULT};
    private int mHueValueDegrees = DisplayCalibration.HUE_DEFAULT;
    private int mSaturationPercent = DisplayCalibration.SATURATION_DEFAULT;

    private static final String[] GAIN_KEYS = {
            Secure.DISPLAY_CALIBRATION_RED,
            Secure.DISPLAY_CALIBRATION_GREEN,
            Secure.DISPLAY_CALIBRATION_BLUE,
    };

    @Override
    public void onAttach(Context context) {
        super.onAttach(context);
        mColorDisplayManager = context.getSystemService(ColorDisplayManager.class);
        mPrefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        final ContentResolver cr = context.getContentResolver();
        mAccessibilityObserver = new ContentObserver(mHandler) {
            @Override
            public void onChange(boolean selfChange, Uri uri) {
                final Context ctx = getContext();
                if (ctx != null && ColorDisplayManager.areAccessibilityTransformsEnabled(ctx)) {
                    // Color modes are not configurable when Accessibility transforms are enabled.
                    // Close this fragment in that case.
                    final Activity activity = getActivity();
                    if (activity != null) {
                        activity.finish();
                    }
                }
            }
        };
        cr.registerContentObserver(
                Secure.getUriFor(Secure.ACCESSIBILITY_DISPLAY_INVERSION_ENABLED),
                false /* notifyForDescendants */, mAccessibilityObserver);
        cr.registerContentObserver(
                Secure.getUriFor(Secure.ACCESSIBILITY_DISPLAY_DALTONIZER_ENABLED),
                false /* notifyForDescendants */, mAccessibilityObserver);
    }

    @Override
    public void onDetach() {
        if (mAccessibilityObserver != null) {
            getContext().getContentResolver().unregisterContentObserver(mAccessibilityObserver);
            mAccessibilityObserver = null;
        }
        super.onDetach();
    }

    @Override
    protected int getPreferenceScreenResId() {
        return R.xml.color_mode_settings;
    }

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.COLOR_MODE_SETTINGS;
    }

    @Override
    public void onCreatePreferences(Bundle savedInstanceState, String rootKey) {
        super.onCreatePreferences(savedInstanceState, rootKey);
        final Context context = getContext();
        final boolean expressive = SettingsThemeHelper.isExpressiveTheme(context);
        bindPreview(context, findPreference(KEY_PREVIEW), expressive);
        bindGamut(context, findPreference(KEY_GAMUT), expressive);
        bindWhite(context, findPreference(KEY_WHITE), expressive);
        bindAdjustments(context, findPreference(KEY_ADJUST), expressive);
    }

    @Override
    public void onResume() {
        super.onResume();
        mResumed = true;
        loadState();
        updateModeButtons();
        updateGamut(false /* animate */);
        updateWhiteBalance();
        updateAdjustments();
        loadWallpaper();
    }

    @Override
    public void onPause() {
        mResumed = false;
        flushWrites();
        if (mDiagram != null) {
            // Never leave the screen without the user's calibration.
            mDiagram.stopComparing();
        }
        if (mComparing) {
            onCompareChanged(false);
        }
        super.onPause();
    }

    /** Where the settings list insets its items itself, the cards do not. */
    private static void dropSidePadding(View root, boolean expressive) {
        if (expressive && root != null) {
            root.setPaddingRelative(0, root.getPaddingTop(), 0, root.getPaddingBottom());
        }
    }

    // Reference images.

    private void bindPreview(Context context, LayoutPreference preference, boolean expressive) {
        mPreviewContainer = preference.findViewById(R.id.pe_color_lab_previews);
        dropSidePadding(mPreviewContainer, expressive);
        final int[] frames = {R.id.pe_color_lab_preview_citrus, R.id.pe_color_lab_preview_dusk,
                R.id.pe_color_lab_preview_wallpaper};
        final int[] scenes = {R.id.pe_color_lab_scene_citrus, R.id.pe_color_lab_scene_dusk,
                R.id.pe_color_lab_scene_wallpaper};
        final int[] labels = {R.string.pe_color_lab_preview_citrus,
                R.string.pe_color_lab_preview_dusk, R.string.pe_color_lab_preview_wallpaper};
        for (int i = 0; i < SCENES.length; i++) {
            final int index = i;
            final PreviewSceneView scene = preference.findViewById(scenes[i]);
            scene.setScene(SCENES[i]);
            if (SCENES[i] == PreviewSceneView.SCENE_WALLPAPER) {
                mWallpaperScene = scene;
            }
            mPreviewFrames[i] = preference.findViewById(frames[i]);
            mPreviewFrames[i].setContentDescription(context.getString(labels[i]));
            mPreviewFrames[i].setOnClickListener(v -> selectScene(index, true /* animate */));
        }
        selectScene(Math.max(0, Math.min(SCENES.length - 1, mPrefs.getInt(PREF_SCENE, 0))),
                false /* animate */);
    }

    private void selectScene(int index, boolean animate) {
        if (animate && index == mScene) {
            return;
        }
        mScene = index;
        if (animate) {
            TransitionManager.beginDelayedTransition(mPreviewContainer,
                    new ChangeBounds().setDuration(PREVIEW_TRANSITION_MS));
            mPrefs.edit().putInt(PREF_SCENE, index).apply();
        }
        for (int i = 0; i < mPreviewFrames.length; i++) {
            final View frame = mPreviewFrames[i];
            final LinearLayout.LayoutParams lp = (LinearLayout.LayoutParams) frame.getLayoutParams();
            lp.weight = i == index ? PREVIEW_SELECTED_WEIGHT : 1f;
            frame.setLayoutParams(lp);
            frame.setSelected(i == index);
        }
    }

    /**
     * Loads the wallpaper, scaled down, as the third reference image. A live wallpaper has no
     * image: its colors make a gradient instead.
     */
    private void loadWallpaper() {
        final Context context = getContext().getApplicationContext();
        ThreadUtils.postOnBackgroundThread(() -> {
            final WallpaperManager wm = context.getSystemService(WallpaperManager.class);
            Bitmap scaled = null;
            int top = Color.TRANSPARENT;
            int bottom = Color.TRANSPARENT;
            if (wm != null && wm.isWallpaperSupported()) {
                try {
                    if (wm.getWallpaperInfo() == null) {
                        final Bitmap bitmap = wm.getBitmap(false /* hardware */);
                        if (bitmap != null && bitmap.getHeight() > 0) {
                            final float scale = Math.min(1f,
                                    WALLPAPER_PREVIEW_HEIGHT / (float) bitmap.getHeight());
                            scaled = Bitmap.createScaledBitmap(bitmap,
                                    Math.max(1, Math.round(bitmap.getWidth() * scale)),
                                    Math.max(1, Math.round(bitmap.getHeight() * scale)),
                                    true /* filter */);
                        }
                        // The full-size wallpaper is not needed any more.
                        wm.forgetLoadedWallpaper();
                    }
                    if (scaled == null) {
                        final WallpaperColors colors =
                                wm.getWallpaperColors(WallpaperManager.FLAG_SYSTEM);
                        if (colors != null) {
                            top = colors.getPrimaryColor().toArgb();
                            bottom = colors.getSecondaryColor() != null
                                    ? colors.getSecondaryColor().toArgb() : top;
                        }
                    }
                } catch (RuntimeException e) {
                    Log.w(TAG, "Cannot read the wallpaper", e);
                }
            }
            final Bitmap image = scaled;
            final int topColor = top;
            final int bottomColor = bottom;
            mHandler.post(() -> {
                if (mWallpaperScene == null || getContext() == null) {
                    return;
                }
                if (image != null) {
                    mWallpaperScene.setWallpaper(image);
                } else {
                    mWallpaperScene.setWallpaper(null);
                    if (topColor != Color.TRANSPARENT) {
                        mWallpaperScene.setFallbackColors(topColor, bottomColor);
                    }
                }
            });
        });
    }

    // Gamut and color modes.

    private void bindGamut(Context context, LayoutPreference preference, boolean expressive) {
        dropSidePadding(preference.findViewById(R.id.pe_color_lab_gamut_frame), expressive);
        mDiagram = preference.findViewById(R.id.pe_color_lab_diagram);
        mDiagram.setOnCompareListener(this);
        mGamutName = preference.findViewById(R.id.pe_color_lab_gamut_name);
        mGamutWhite = preference.findViewById(R.id.pe_color_lab_gamut_white);
        mLegendOther = preference.findViewById(R.id.pe_color_lab_legend_other);
        mModeContainer = preference.findViewById(R.id.pe_color_lab_modes);
        mModeSummary = preference.findViewById(R.id.pe_color_lab_mode_summary);

        final Map<Integer, String> names = ColorModeUtils.getColorModeMapping(getResources());
        final int gap = Math.round(4f * getResources().getDisplayMetrics().density);
        for (int mode : ColorModeUtils.getAvailableColorModes(context)) {
            final String name = names.get(mode);
            if (name == null || mModeButtons.containsKey(mode)) {
                continue;
            }
            final TextView button = new TextView(context, null, 0, R.style.PeColorLab_Segment);
            button.setText(getModeButtonLabel(mode, name));
            button.setFocusable(true);
            button.setOnClickListener(v -> onModeClicked(mode));
            button.setAccessibilityDelegate(new SelectableDelegate(RadioButton.class));
            final LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    0, ViewGroup.LayoutParams.MATCH_PARENT, 1f);
            if (!mModeButtons.isEmpty()) {
                lp.setMarginStart(gap);
            }
            mModeContainer.addView(button, lp);
            mModeButtons.put(mode, button);
        }
        SharedTextSize.apply(mModeContainer);
    }

    private String getModeButtonLabel(int mode, String name) {
        switch (mode) {
            case COLOR_MODE_NATURAL:
                return getString(R.string.pe_color_lab_mode_natural);
            case COLOR_MODE_BOOSTED:
                return getString(R.string.pe_color_lab_mode_boosted);
            case COLOR_MODE_AUTOMATIC:
                return getString(R.string.pe_color_lab_mode_automatic);
            default:
                return name;
        }
    }

    private void onModeClicked(int mode) {
        if (mode == mColorMode) {
            return;
        }
        setColorMode(mode);
        mColorMode = mode;
        updateModeButtons();
        updateGamut(true /* animate */);
    }

    private void updateModeButtons() {
        for (int i = 0; i < mModeButtons.size(); i++) {
            mModeButtons.valueAt(i).setSelected(mModeButtons.keyAt(i) == mColorMode);
        }
    }

    private void updateGamut(boolean animate) {
        final Context context = getContext();
        final ColorLabGamut.Kind kind = ColorLabGamut.getKind(context, mColorMode);
        final float[] active;
        final CharSequence activeLabel;
        float[] other = null;
        CharSequence otherLabel = null;
        if (kind == ColorLabGamut.Kind.NATIVE) {
            // The panel's own gamut, sRGB content stretched over it.
            final float[] panel = ColorLabGamut.getPanelPrimaries(context);
            if (panel != null) {
                active = panel;
                activeLabel = getString(R.string.pe_color_lab_gamut_panel);
            } else {
                active = ColorLabGamut.DISPLAY_P3;
                activeLabel = getString(R.string.pe_color_lab_gamut_p3);
            }
            other = ColorLabGamut.SRGB;
            otherLabel = getString(R.string.pe_color_lab_gamut_srgb);
        } else {
            // Content in sRGB, wide-gamut content in DCI-P3 where the screen shows it.
            active = ColorLabGamut.SRGB;
            activeLabel = getString(R.string.pe_color_lab_gamut_srgb);
            if (getResources().getConfiguration().isScreenWideColorGamut()) {
                other = ColorLabGamut.DISPLAY_P3;
                otherLabel = getString(R.string.pe_color_lab_gamut_p3);
            }
        }
        mDiagram.setGamuts(active, activeLabel, other, otherLabel, animate);
        mGamutName.setText(activeLabel);
        mLegendOther.setVisibility(other != null ? View.VISIBLE : View.GONE);

        final int summary;
        if (kind == ColorLabGamut.Kind.NATIVE) {
            summary = R.string.pe_color_lab_mode_native_summary;
        } else if (mColorMode == COLOR_MODE_NATURAL) {
            summary = R.string.pe_color_lab_mode_natural_summary;
        } else if (mColorMode == COLOR_MODE_BOOSTED) {
            summary = R.string.pe_color_lab_mode_boosted_summary;
        } else if (mColorMode == COLOR_MODE_AUTOMATIC) {
            summary = R.string.pe_color_lab_mode_automatic_summary;
        } else {
            summary = 0;
        }
        if (summary != 0) {
            mModeSummary.setText(summary);
            mModeSummary.setVisibility(View.VISIBLE);
        } else {
            mModeSummary.setVisibility(View.GONE);
        }
        updateDiagramWhitePoint();
    }

    private void updateDiagramWhitePoint() {
        // While comparing, the screen is at the standard white.
        final int cct = mComparing ? DisplayCalibration.CCT_DEFAULT : mCct;
        final int tint = mComparing ? DisplayCalibration.TINT_DEFAULT : mTint;
        final float[] xy = DisplayCalibration.whitePointXy(cct, tint);
        mDiagram.setWhitePoint(xy[0], xy[1]);
        mGamutWhite.setText(mComparing
                ? getString(R.string.pe_color_lab_comparing)
                : getString(R.string.pe_color_lab_white_point, cct));
    }

    @Override
    public void onCompareChanged(boolean comparing) {
        if (comparing) {
            // Compare against what is on screen, not what is still on its way.
            flushWrites();
        }
        mComparing = comparing;
        mColorDisplayManager.setDisplayCalibrationBypassed(comparing);
        if (mDiagram != null) {
            updateDiagramWhitePoint();
        }
    }

    // White balance.

    private void bindWhite(Context context, LayoutPreference preference, boolean expressive) {
        dropSidePadding(preference.findViewById(R.id.pe_color_lab_white_frame), expressive);
        mPad = preference.findViewById(R.id.pe_color_lab_pad);
        mPad.setOnWhitePointChangeListener(this);
        mKelvin = preference.findViewById(R.id.pe_color_lab_kelvin);
        mTintText = preference.findViewById(R.id.pe_color_lab_tint);
        mWhiteReset = preference.findViewById(R.id.pe_color_lab_white_reset);
        mWhiteReset.setOnClickListener(v -> setWhitePoint(
                DisplayCalibration.CCT_DEFAULT, DisplayCalibration.TINT_DEFAULT));

        final int[] chips = {R.id.pe_color_lab_preset_warm, R.id.pe_color_lab_preset_standard,
                R.id.pe_color_lab_preset_cool};
        for (int i = 0; i < PRESETS.length; i++) {
            final int[] preset = PRESETS[i];
            mPresetChips[i] = preference.findViewById(chips[i]);
            mPresetChips[i].setOnClickListener(v -> setWhitePoint(preset[0], preset[1]));
            mPresetChips[i].setAccessibilityDelegate(new SelectableDelegate(RadioButton.class));
        }
        mCustomChip = preference.findViewById(R.id.pe_color_lab_preset_custom);
        mCustomChip.setAccessibilityDelegate(new SelectableDelegate(RadioButton.class));
        SharedTextSize.apply(preference.findViewById(R.id.pe_color_lab_presets));
        mCustomChip.setOnClickListener(v -> {
            if (findPreset(mCct, mTint) >= 0 && hasCustomPoint()) {
                setWhitePoint(mPrefs.getInt(PREF_CUSTOM_CCT, DisplayCalibration.CCT_DEFAULT),
                        mPrefs.getInt(PREF_CUSTOM_TINT, DisplayCalibration.TINT_DEFAULT));
            }
        });

        mAdaptive = preference.findViewById(R.id.pe_color_lab_adaptive);
        mAdaptiveSwitch = preference.findViewById(R.id.pe_color_lab_adaptive_switch);
        final View adaptiveRow = preference.findViewById(R.id.pe_color_lab_adaptive_row);
        adaptiveRow.setAccessibilityDelegate(new SwitchRowDelegate(mAdaptiveSwitch));
        adaptiveRow.setOnClickListener(v -> {
            final boolean enabled = !mColorDisplayManager.isDisplayWhiteBalanceEnabled();
            mColorDisplayManager.setDisplayWhiteBalanceEnabled(enabled);
            mAdaptiveSwitch.setChecked(enabled);
        });
    }

    /** Returns the preset at this white point, or -1. */
    private static int findPreset(int cct, int tint) {
        for (int i = 0; i < PRESETS.length; i++) {
            if (PRESETS[i][0] == cct && PRESETS[i][1] == tint) {
                return i;
            }
        }
        return -1;
    }

    private boolean hasCustomPoint() {
        return mPrefs.contains(PREF_CUSTOM_CCT) && mPrefs.contains(PREF_CUSTOM_TINT);
    }

    /** Sets and saves the white point at once, as a button does. */
    private void setWhitePoint(int cct, int tint) {
        mCct = DisplayCalibration.clampCct(cct);
        mTint = DisplayCalibration.clampTint(tint);
        queueWrite(Secure.DISPLAY_CALIBRATION_CCT, mCct);
        queueWrite(Secure.DISPLAY_CALIBRATION_TINT, mTint);
        flushWrites();
        updateWhiteBalance();
    }

    @Override
    public void onWhitePointChanged(int cct, int tint) {
        mCct = cct;
        mTint = tint;
        queueWrite(Secure.DISPLAY_CALIBRATION_CCT, cct);
        queueWrite(Secure.DISPLAY_CALIBRATION_TINT, tint);
        updateWhiteBalance();
    }

    @Override
    public void onTrackingStopped() {
        flushWrites();
        if (findPreset(mCct, mTint) < 0) {
            // Remember the user's own white point for the Custom button.
            mPrefs.edit()
                    .putInt(PREF_CUSTOM_CCT, mCct)
                    .putInt(PREF_CUSTOM_TINT, mTint)
                    .apply();
            updateWhiteBalance();
        }
    }

    private void updateWhiteBalance() {
        mPad.setWhitePoint(mCct, mTint);
        mKelvin.setText(getString(R.string.pe_color_lab_kelvin, mCct));
        mTintText.setText(getString(R.string.pe_color_lab_tint,
                WhitePointPadView.formatSigned(mTint)));
        final boolean atDefault = mCct == DisplayCalibration.CCT_DEFAULT
                && mTint == DisplayCalibration.TINT_DEFAULT;
        setEnabledWithAlpha(mWhiteReset, !atDefault);

        final int preset = findPreset(mCct, mTint);
        for (int i = 0; i < mPresetChips.length; i++) {
            mPresetChips[i].setSelected(i == preset);
        }
        mCustomChip.setSelected(preset < 0);
        setEnabledWithAlpha(mCustomChip, preset < 0 || hasCustomPoint());

        final boolean adaptiveAvailable =
                ColorDisplayManager.isDisplayWhiteBalanceAvailable(getContext());
        mAdaptive.setVisibility(adaptiveAvailable ? View.VISIBLE : View.GONE);
        if (adaptiveAvailable) {
            mAdaptiveSwitch.setChecked(mColorDisplayManager.isDisplayWhiteBalanceEnabled());
        }
        updateDiagramWhitePoint();
    }

    // Adjustments.

    private void bindAdjustments(Context context, LayoutPreference preference,
            boolean expressive) {
        dropSidePadding(preference.findViewById(R.id.pe_color_lab_adjust_frame), expressive);
        mAdjustSwitch = preference.findViewById(R.id.pe_color_lab_adjust_switch);
        final View row = preference.findViewById(R.id.pe_color_lab_adjust_row);
        row.setAccessibilityDelegate(new SwitchRowDelegate(mAdjustSwitch));
        row.setOnClickListener(v -> {
            mAdjustEnabled = !mAdjustEnabled;
            queueWrite(Secure.DISPLAY_CALIBRATION_ADJUSTMENTS_ENABLED, mAdjustEnabled ? 1 : 0);
            flushWrites();
            updateAdjustments();
        });

        final int[] ids = {R.id.pe_color_lab_red, R.id.pe_color_lab_green,
                R.id.pe_color_lab_blue};
        final int[] labels = {R.string.pe_color_lab_red, R.string.pe_color_lab_green,
                R.string.pe_color_lab_blue};
        final int[] colors = {R.color.pe_lab_red, R.color.pe_lab_green, R.color.pe_lab_blue};
        for (int i = 0; i < mChannels.length; i++) {
            final ChannelGainView channel = preference.findViewById(ids[i]);
            channel.setRange(DisplayCalibration.GAIN_MIN, DisplayCalibration.GAIN_MAX,
                    DisplayCalibration.GAIN_DEFAULT);
            channel.setAccessibilityStep(5);
            channel.setChannel(context.getString(labels[i]), context.getColor(colors[i]));
            channel.setOnValueChangeListener(this);
            mChannels[i] = channel;
        }

        mHue = preference.findViewById(R.id.pe_color_lab_hue);
        mHue.setRange(DisplayCalibration.HUE_MIN, DisplayCalibration.HUE_MAX,
                DisplayCalibration.HUE_DEFAULT);
        mHue.setAccessibilityStep(2);
        mHue.setGradient(createHueGradient());
        mHue.setContentDescription(context.getString(R.string.pe_color_lab_hue));
        mHue.setOnValueChangeListener(this);
        mHueValue = preference.findViewById(R.id.pe_color_lab_hue_value);

        mSaturation = preference.findViewById(R.id.pe_color_lab_saturation);
        mSaturation.setRange(DisplayCalibration.SATURATION_MIN, DisplayCalibration.SATURATION_MAX,
                DisplayCalibration.SATURATION_DEFAULT);
        mSaturation.setAccessibilityStep(5);
        mSaturation.setContentDescription(context.getString(R.string.pe_color_lab_saturation));
        mSaturation.setOnValueChangeListener(this);
        mSaturationValue = preference.findViewById(R.id.pe_color_lab_saturation_value);

        mAdjustLabels.add(preference.findViewById(R.id.pe_color_lab_hue_label));
        mAdjustLabels.add(preference.findViewById(R.id.pe_color_lab_saturation_label));

        mAdjustReset = preference.findViewById(R.id.pe_color_lab_adjust_reset);
        mAdjustReset.setOnClickListener(v -> {
            for (int i = 0; i < mGains.length; i++) {
                mGains[i] = DisplayCalibration.GAIN_DEFAULT;
                queueWrite(GAIN_KEYS[i], mGains[i]);
            }
            mHueValueDegrees = DisplayCalibration.HUE_DEFAULT;
            mSaturationPercent = DisplayCalibration.SATURATION_DEFAULT;
            queueWrite(Secure.DISPLAY_CALIBRATION_HUE, mHueValueDegrees);
            queueWrite(Secure.DISPLAY_CALIBRATION_SATURATION, mSaturationPercent);
            flushWrites();
            updateAdjustments();
        });
    }

    /**
     * The hue slider shows where red goes, exaggerated twice for visibility: towards magenta
     * on the left, towards yellow on the right.
     */
    private static int[] createHueGradient() {
        final float[] hues = {300f, 330f, 0f, 30f, 60f};
        final int[] colors = new int[hues.length];
        for (int i = 0; i < hues.length; i++) {
            colors[i] = Color.HSVToColor(new float[] {hues[i], 0.72f, 0.95f});
        }
        return colors;
    }

    @Override
    public void onValueChanged(LabRangeView view, int value, boolean fromUser) {
        for (int i = 0; i < mChannels.length; i++) {
            if (view == mChannels[i]) {
                mGains[i] = value;
                queueWrite(GAIN_KEYS[i], value);
            }
        }
        if (view == mHue) {
            mHueValueDegrees = value;
            queueWrite(Secure.DISPLAY_CALIBRATION_HUE, value);
        } else if (view == mSaturation) {
            mSaturationPercent = value;
            queueWrite(Secure.DISPLAY_CALIBRATION_SATURATION, value);
        }
        updateAdjustmentValues();
    }

    @Override
    public void onTrackingStopped(LabRangeView view) {
        flushWrites();
    }

    private void updateAdjustments() {
        mAdjustSwitch.setChecked(mAdjustEnabled);
        for (ChannelGainView channel : mChannels) {
            channel.setEnabled(mAdjustEnabled);
        }
        mHue.setEnabled(mAdjustEnabled);
        mSaturation.setEnabled(mAdjustEnabled);
        for (View label : mAdjustLabels) {
            label.setAlpha(mAdjustEnabled ? 1f : DISABLED_ALPHA);
        }
        updateAdjustmentValues();
    }

    private void updateAdjustmentValues() {
        for (int i = 0; i < mChannels.length; i++) {
            mChannels[i].setValue(mGains[i]);
            mChannels[i].setStateDescription(getString(R.string.pe_color_lab_percent, mGains[i]));
        }
        mHue.setValue(mHueValueDegrees);
        final String hue = getString(R.string.pe_color_lab_degrees,
                WhitePointPadView.formatSigned(mHueValueDegrees));
        mHueValue.setText(hue);
        mHue.setStateDescription(hue);
        mSaturation.setValue(mSaturationPercent);
        final String saturation = getString(R.string.pe_color_lab_percent, mSaturationPercent);
        mSaturationValue.setText(saturation);
        mSaturation.setStateDescription(saturation);

        boolean atDefault = mHueValueDegrees == DisplayCalibration.HUE_DEFAULT
                && mSaturationPercent == DisplayCalibration.SATURATION_DEFAULT;
        for (int gain : mGains) {
            atDefault &= gain == DisplayCalibration.GAIN_DEFAULT;
        }
        setEnabledWithAlpha(mAdjustReset, mAdjustEnabled && !atDefault);
    }

    // State.

    private void loadState() {
        final ContentResolver cr = getContext().getContentResolver();
        mColorMode = getColorMode();
        mCct = DisplayCalibration.clampCct(Secure.getInt(cr, Secure.DISPLAY_CALIBRATION_CCT,
                DisplayCalibration.CCT_DEFAULT));
        mTint = DisplayCalibration.clampTint(Secure.getInt(cr, Secure.DISPLAY_CALIBRATION_TINT,
                DisplayCalibration.TINT_DEFAULT));
        mAdjustEnabled = Secure.getInt(cr, Secure.DISPLAY_CALIBRATION_ADJUSTMENTS_ENABLED, 0) == 1;
        for (int i = 0; i < mGains.length; i++) {
            mGains[i] = DisplayCalibration.clampGain(
                    Secure.getInt(cr, GAIN_KEYS[i], DisplayCalibration.GAIN_DEFAULT));
        }
        mHueValueDegrees = DisplayCalibration.clampHue(Secure.getInt(cr,
                Secure.DISPLAY_CALIBRATION_HUE, DisplayCalibration.HUE_DEFAULT));
        mSaturationPercent = DisplayCalibration.clampSaturation(Secure.getInt(cr,
                Secure.DISPLAY_CALIBRATION_SATURATION, DisplayCalibration.SATURATION_DEFAULT));
    }

    private void queueWrite(String key, int value) {
        mPendingWrites.put(key, value);
        if (!mHandler.hasCallbacks(mFlushWrites)) {
            mHandler.postDelayed(mFlushWrites, WRITE_DELAY_MS);
        }
    }

    private void flushWrites() {
        mHandler.removeCallbacks(mFlushWrites);
        final Context context = getContext();
        if (context == null || mPendingWrites.isEmpty()) {
            mPendingWrites.clear();
            return;
        }
        final ContentResolver cr = context.getContentResolver();
        for (int i = 0; i < mPendingWrites.size(); i++) {
            Secure.putInt(cr, mPendingWrites.keyAt(i), mPendingWrites.valueAt(i));
        }
        mPendingWrites.clear();
    }

    private static void setEnabledWithAlpha(View view, boolean enabled) {
        view.setEnabled(enabled);
        view.setAlpha(enabled ? 1f : DISABLED_ALPHA);
    }

    /**
     * Wraps ColorDisplayManager#getColorMode for substitution in testing.
     */
    @VisibleForTesting
    public int getColorMode() {
        return mColorDisplayManager.getColorMode();
    }

    /**
     * Wraps ColorDisplayManager#setColorMode for substitution in testing.
     */
    @VisibleForTesting
    public void setColorMode(int colorMode) {
        mColorDisplayManager.setColorMode(colorMode);
    }

    /** Reads a button that shows its choice by being selected as a radio button. */
    private static class SelectableDelegate extends View.AccessibilityDelegate {
        private final Class<?> mClass;

        SelectableDelegate(Class<?> clazz) {
            mClass = clazz;
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setClassName(mClass.getName());
            info.setCheckable(true);
            info.setChecked(host.isSelected());
            info.setSelected(false);
        }
    }

    /** Reads a row with a switch as the switch. */
    private static class SwitchRowDelegate extends View.AccessibilityDelegate {
        private final MaterialSwitch mSwitch;

        SwitchRowDelegate(MaterialSwitch toggle) {
            mSwitch = toggle;
        }

        @Override
        public void onInitializeAccessibilityNodeInfo(View host, AccessibilityNodeInfo info) {
            super.onInitializeAccessibilityNodeInfo(host, info);
            info.setClassName(Switch.class.getName());
            info.setCheckable(true);
            info.setChecked(mSwitch.isChecked());
        }
    }

    public static final BaseSearchIndexProvider SEARCH_INDEX_DATA_PROVIDER =
            new BaseSearchIndexProvider(R.xml.color_mode_settings) {

                @Override
                protected boolean isPageSearchEnabled(Context context) {
                    final int[] availableColorModes =
                            ColorModeUtils.getAvailableColorModes(context);
                    return availableColorModes != null && availableColorModes.length > 0
                            && !ColorDisplayManager.areAccessibilityTransformsEnabled(context);
                }

                @Override
                public List<SearchIndexableRaw> getRawDataToIndex(
                        Context context, boolean enabled) {
                    if (!isPageSearchEnabled(context)) {
                        return Collections.emptyList();
                    }

                    final List<SearchIndexableRaw> rawData = new ArrayList<>();
                    final String screenTitle = context.getString(R.string.color_mode_title);

                    final Map<Integer, String> colorModesToSummaries =
                            ColorModeUtils.getColorModeMapping(context.getResources());

                    for (int colorMode : ColorModeUtils.getAvailableColorModes(context)) {
                        String modeName = colorModesToSummaries.get(colorMode);
                        if (modeName != null) {
                            SearchIndexableRaw raw = new SearchIndexableRaw(context);
                            raw.key = KEY_COLOR_MODE_PREFIX + colorMode;
                            raw.title = modeName;
                            raw.screenTitle = screenTitle;
                            raw.className = ColorModePreferenceFragment.class.getName();
                            rawData.add(raw);
                        }
                    }

                    final SearchIndexableRaw white = new SearchIndexableRaw(context);
                    white.key = KEY_WHITE;
                    white.title = context.getString(R.string.pe_color_lab_white_title);
                    white.screenTitle = screenTitle;
                    white.className = ColorModePreferenceFragment.class.getName();
                    rawData.add(white);

                    final SearchIndexableRaw adjust = new SearchIndexableRaw(context);
                    adjust.key = KEY_ADJUST;
                    adjust.title = context.getString(R.string.pe_color_lab_adjust_title);
                    adjust.screenTitle = screenTitle;
                    adjust.className = ColorModePreferenceFragment.class.getName();
                    rawData.add(adjust);
                    return rawData;
                }
            };
}
// LINT.ThenChange(ColorModeScreen.kt, ColorModeApiScreen.kt)
