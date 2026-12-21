/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.settings.SettingsEnums;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Outline;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextUtils;
import android.text.TextWatcher;
import android.util.Log;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewOutlineProvider;
import android.view.WindowInsets;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.window.OnBackInvokedDispatcher;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.android.settings.R;
import com.android.settings.core.SubSettingLauncher;
import com.android.settingslib.utils.ThreadUtils;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * The pause point: the screen the system shows instead of an app the user picked, before it
 * opens. One of the pause points the user chose shows at random, with the time already spent
 * in the app today. The user either opens the app or leaves; opening lets the app open without
 * a pause for a few minutes, or for the planned time.
 *
 * <p>The same screen comes back over the app when a planned time is up.
 */
public class PePausePointActivity extends Activity {
    private static final String TAG = "PePausePointActivity";

    /** Shows the screen for when the planned time in the app is up. */
    static final String EXTRA_TIME_UP_MINUTES = "com.android.settings.pausepoint.TIME_UP_MINUTES";

    private static final String STATE_TYPE = "type";
    private static final String STATE_PLAN = "plan";
    private static final String STATE_FEELINGS = "feelings";
    private static final String STATE_BREATH_DONE = "breath_done";

    private static final int BREATHS = 2;
    private static final long BREATH_WAIT_MILLIS = 8000;

    /** The feelings to pick from, as string resources, with the names they are saved under. */
    static final String[] FEELINGS = {"curious", "tired", "social", "lonely", "inspired",
            "stressed", "productive"};
    static final int[] FEELING_LABELS = {R.string.pe_pause_point_feeling_curious,
            R.string.pe_pause_point_feeling_tired, R.string.pe_pause_point_feeling_social,
            R.string.pe_pause_point_feeling_lonely, R.string.pe_pause_point_feeling_inspired,
            R.string.pe_pause_point_feeling_stressed, R.string.pe_pause_point_feeling_productive};

    private final Handler mHandler = new Handler(Looper.getMainLooper());

    private String mPackageName;
    private CharSequence mAppLabel;
    private String mType;
    private int mTimeUpMinutes;

    private TextView mTitle;
    private TextView mSubtitle;
    private FrameLayout mContent;
    private MaterialButton mPrimary;
    private MaterialButton mSecondary;

    private int mPlanMinutes;
    private final ArrayList<String> mFeelings = new ArrayList<>();
    @Nullable private EditText mNote;
    private boolean mBreathDone;
    @Nullable private PeBreathView mBreathView;
    private boolean mLeaving;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        mPackageName = getIntent().getStringExtra(Intent.EXTRA_PACKAGE_NAME);
        if (TextUtils.isEmpty(mPackageName)
                || PePausePoint.getLaunchIntent(this, mPackageName) == null) {
            Log.w(TAG, "Nothing to open: " + mPackageName);
            finishAndRemoveTask();
            return;
        }
        mTimeUpMinutes = getIntent().getIntExtra(EXTRA_TIME_UP_MINUTES, 0);
        mAppLabel = PePausePoint.getAppLabel(this, mPackageName);

        setContentView(R.layout.pe_pause_point_activity);
        final View root = findViewById(R.id.pe_pause_point_root);
        root.setOnApplyWindowInsetsListener((view, insets) -> {
            final android.graphics.Insets bars = insets.getInsets(WindowInsets.Type.systemBars()
                    | WindowInsets.Type.displayCutout() | WindowInsets.Type.ime());
            view.setPadding(view.getPaddingStart(), bars.top, view.getPaddingEnd(), bars.bottom);
            return WindowInsets.CONSUMED;
        });
        mTitle = findViewById(R.id.pe_pause_point_title);
        mSubtitle = findViewById(R.id.pe_pause_point_subtitle);
        mContent = findViewById(R.id.pe_pause_point_content);
        mPrimary = findViewById(R.id.pe_pause_point_primary);
        mSecondary = findViewById(R.id.pe_pause_point_secondary);

        bindApp();
        findViewById(R.id.pe_pause_point_settings).setOnClickListener(v -> openSettings());
        getOnBackInvokedDispatcher().registerOnBackInvokedCallback(
                OnBackInvokedDispatcher.PRIORITY_DEFAULT, this::leave);

        if (mTimeUpMinutes > 0) {
            bindTimeUp();
            return;
        }
        if (savedInstanceState != null) {
            mType = savedInstanceState.getString(STATE_TYPE);
            mPlanMinutes = savedInstanceState.getInt(STATE_PLAN);
            final ArrayList<String> feelings =
                    savedInstanceState.getStringArrayList(STATE_FEELINGS);
            if (feelings != null) {
                mFeelings.addAll(feelings);
            }
            mBreathDone = savedInstanceState.getBoolean(STATE_BREATH_DONE);
        }
        if (mType == null || !PePausePoint.TYPES.contains(mType)) {
            final List<String> types = PePausePoint.getUsableTypes(this);
            mType = types.get(new Random().nextInt(types.size()));
        }
        mPrimary.setOnClickListener(v -> leave());
        mSecondary.setOnClickListener(v -> open());
        switch (mType) {
            case PePausePoint.REMIND:
                bindRemind();
                break;
            case PePausePoint.DIVERT:
                bindDivert();
                break;
            case PePausePoint.PLAN:
                bindPlan();
                break;
            case PePausePoint.REFLECT:
                bindReflect();
                break;
            default:
                bindBreathe();
                break;
        }
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putString(STATE_TYPE, mType);
        outState.putInt(STATE_PLAN, mPlanMinutes);
        outState.putStringArrayList(STATE_FEELINGS, mFeelings);
        outState.putBoolean(STATE_BREATH_DONE, mBreathDone);
    }

    @Override
    protected void onDestroy() {
        mHandler.removeCallbacksAndMessages(null);
        if (mBreathView != null) {
            mBreathView.stop();
        }
        super.onDestroy();
    }

    private void bindApp() {
        final ImageView icon = findViewById(R.id.pe_pause_point_app_icon);
        try {
            icon.setImageDrawable(getPackageManager().getApplicationIcon(mPackageName));
        } catch (PackageManager.NameNotFoundException e) {
            icon.setVisibility(View.GONE);
        }
        final Chip usage = findViewById(R.id.pe_pause_point_usage);
        final String packageName = mPackageName;
        final android.content.Context appContext = getApplicationContext();
        ThreadUtils.postOnBackgroundThread(() -> {
            final long millis = PePausePoint.getForegroundMillisToday(appContext, packageName);
            final int minutes = (int) (millis / 60_000);
            final String text = minutes < 1
                    ? getString(R.string.pe_pause_point_usage_under_minute)
                    : getResources().getQuantityString(R.plurals.pe_pause_point_usage_minutes,
                            minutes, minutes);
            ThreadUtils.postOnMainThread(() -> {
                if (!isDestroyed()) {
                    usage.setText(text);
                    usage.setContentDescription(text);
                    usage.setVisibility(View.VISIBLE);
                }
            });
        });
    }

    // The pause points.

    private void bindBreathe() {
        mTitle.setText(R.string.pe_pause_point_breathe_title);
        mBreathView = new PeBreathView(this);
        final int size = dp(240);
        final FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(size, size);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        mContent.addView(mBreathView, params);
        if (mBreathDone) {
            onBreathDone();
            return;
        }
        mSecondary.setEnabled(false);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            mSubtitle.setText(R.string.pe_pause_point_breathe_slowly);
            mBreathView.start(BREATHS, null);
            mHandler.postDelayed(this::onBreathDone, BREATH_WAIT_MILLIS);
            return;
        }
        mBreathView.start(BREATHS, new PeBreathView.Listener() {
            @Override
            public void onBreathIn() {
                mSubtitle.setText(R.string.pe_pause_point_breathe_in);
            }

            @Override
            public void onBreathOut() {
                mSubtitle.setText(R.string.pe_pause_point_breathe_out);
            }

            @Override
            public void onDone() {
                onBreathDone();
            }
        });
    }

    private void onBreathDone() {
        mBreathDone = true;
        mSubtitle.setText(R.string.pe_pause_point_breathe_done);
        mSecondary.setEnabled(true);
    }

    private void bindRemind() {
        mTitle.setText(PePausePoint.getRemindMessage(this));
        final ImageView photo = new ImageView(this);
        photo.setScaleType(ImageView.ScaleType.CENTER_CROP);
        photo.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        final float radius = dp(28);
        photo.setOutlineProvider(new ViewOutlineProvider() {
            @Override
            public void getOutline(View view, Outline outline) {
                outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
            }
        });
        photo.setClipToOutline(true);
        final FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(320));
        mContent.addView(photo, params);
        final File file = PePausePoint.getRemindPhoto(this);
        final int width = getResources().getDisplayMetrics().widthPixels;
        ThreadUtils.postOnBackgroundThread(() -> {
            final Bitmap bitmap = decode(file, width);
            ThreadUtils.postOnMainThread(() -> {
                if (!isDestroyed() && bitmap != null) {
                    photo.setImageBitmap(bitmap);
                }
            });
        });
    }

    /** Decodes the photo at about {@code width} pixels wide. */
    @Nullable
    static Bitmap decode(@NonNull File file, int width) {
        final BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getPath(), bounds);
        if (bounds.outWidth <= 0) {
            return null;
        }
        final BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = 1;
        while (bounds.outWidth / (options.inSampleSize * 2) >= width) {
            options.inSampleSize *= 2;
        }
        return BitmapFactory.decodeFile(file.getPath(), options);
    }

    private void bindDivert() {
        mTitle.setText(R.string.pe_pause_point_divert_title);
        mSubtitle.setText(getString(R.string.pe_pause_point_divert_subtitle, mAppLabel));
        final LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_HORIZONTAL);
        final PackageManager pm = getPackageManager();
        for (String packageName : PePausePoint.getDivertPackages(this)) {
            if (packageName.equals(mPackageName)) {
                continue;
            }
            row.addView(createAppTile(pm, packageName),
                    new LinearLayout.LayoutParams(dp(84), ViewGroup.LayoutParams.WRAP_CONTENT));
        }
        mContent.addView(row, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT));
    }

    @NonNull
    private View createAppTile(@NonNull PackageManager pm, @NonNull String packageName) {
        final LinearLayout tile = new LinearLayout(this);
        tile.setOrientation(LinearLayout.VERTICAL);
        tile.setGravity(Gravity.CENTER_HORIZONTAL);
        tile.setPadding(dp(4), dp(8), dp(4), dp(8));
        final TypedValue ripple = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, ripple,
                true);
        tile.setBackgroundResource(ripple.resourceId);
        final ImageView icon = new ImageView(this);
        final TextView label = new TextView(this);
        Drawable drawable = null;
        CharSequence name = packageName;
        try {
            drawable = pm.getApplicationIcon(packageName);
            name = pm.getApplicationInfo(packageName, 0).loadLabel(pm);
        } catch (PackageManager.NameNotFoundException e) {
            Log.w(TAG, "Gone: " + packageName);
        }
        icon.setImageDrawable(drawable);
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        tile.addView(icon, new LinearLayout.LayoutParams(dp(56), dp(56)));
        label.setText(name);
        label.setGravity(Gravity.CENTER);
        label.setMaxLines(2);
        label.setEllipsize(TextUtils.TruncateAt.END);
        label.setTextAppearance(com.google.android.material.R.style
                .TextAppearance_Material3_LabelLarge);
        final LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        labelParams.topMargin = dp(8);
        tile.addView(label, labelParams);
        tile.setContentDescription(getString(R.string.pe_pause_point_divert_open, name));
        tile.setOnClickListener(v -> divertTo(packageName));
        return tile;
    }

    private void bindPlan() {
        mTitle.setText(getString(R.string.pe_pause_point_plan_title, mAppLabel));
        mSubtitle.setText(R.string.pe_pause_point_plan_subtitle);
        final ChipGroup group = new ChipGroup(this);
        group.setSingleSelection(true);
        group.setSelectionRequired(true);
        group.setChipSpacingHorizontal(dp(12));
        final LayoutInflater inflater = LayoutInflater.from(this);
        for (int minutes : PePausePoint.PLAN_MINUTES) {
            final Chip chip = (Chip) inflater.inflate(R.layout.pe_pause_point_chip, group,
                    false);
            chip.setId(View.generateViewId());
            chip.setText(getResources().getQuantityString(R.plurals.pe_pause_point_minutes,
                    minutes, minutes));
            chip.setChecked(minutes == mPlanMinutes);
            chip.setOnCheckedChangeListener((button, checked) -> {
                if (checked) {
                    mPlanMinutes = minutes;
                    updatePlanButton();
                }
            });
            group.addView(chip);
        }
        final FrameLayout.LayoutParams params = new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        params.gravity = Gravity.CENTER_HORIZONTAL;
        mContent.addView(group, params);
        updatePlanButton();
    }

    private void updatePlanButton() {
        mSecondary.setEnabled(mPlanMinutes > 0);
        mSecondary.setText(mPlanMinutes > 0
                ? getResources().getQuantityString(R.plurals.pe_pause_point_plan_open,
                        mPlanMinutes, mPlanMinutes)
                : getString(R.string.pe_pause_point_open));
    }

    private void bindReflect() {
        mTitle.setText(R.string.pe_pause_point_reflect_title);
        mSubtitle.setText(getString(R.string.pe_pause_point_reflect_subtitle, mAppLabel));
        final LinearLayout column = new LinearLayout(this);
        column.setOrientation(LinearLayout.VERTICAL);
        final ChipGroup group = new ChipGroup(this);
        group.setChipSpacingHorizontal(dp(8));
        final LayoutInflater inflater = LayoutInflater.from(this);
        for (int i = 0; i < FEELINGS.length; i++) {
            final String feeling = FEELINGS[i];
            final Chip chip = (Chip) inflater.inflate(R.layout.pe_pause_point_chip, group,
                    false);
            chip.setId(View.generateViewId());
            chip.setText(FEELING_LABELS[i]);
            chip.setChecked(mFeelings.contains(feeling));
            chip.setOnCheckedChangeListener((button, checked) -> {
                mFeelings.remove(feeling);
                if (checked) {
                    mFeelings.add(feeling);
                }
                updateReflectButton();
            });
            group.addView(chip);
        }
        column.addView(group);
        final View noteLayout = inflater.inflate(R.layout.pe_pause_point_note, column, false);
        mNote = noteLayout.findViewById(R.id.pe_pause_point_note);
        mNote.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {}

            @Override
            public void afterTextChanged(Editable s) {
                updateReflectButton();
            }
        });
        column.addView(noteLayout);
        mContent.addView(column, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        updateReflectButton();
    }

    private boolean hasReflection() {
        return !mFeelings.isEmpty() || (mNote != null && !TextUtils.isEmpty(
                mNote.getText().toString().trim()));
    }

    private void updateReflectButton() {
        mSecondary.setEnabled(hasReflection());
    }

    private void saveReflection(boolean opened) {
        if (!PePausePoint.REFLECT.equals(mType) || !hasReflection()) {
            return;
        }
        final String note = mNote != null ? mNote.getText().toString() : "";
        final List<String> feelings = new ArrayList<>(mFeelings);
        final String packageName = mPackageName;
        ThreadUtils.postOnBackgroundThread(() -> PePausePoint.addReflection(
                getApplicationContext(), packageName, feelings, note, opened));
    }

    // When a planned time is up.

    private void bindTimeUp() {
        mTitle.setText(getResources().getQuantityString(R.plurals.pe_pause_point_time_up_title,
                mTimeUpMinutes, mTimeUpMinutes));
        mSubtitle.setText(getResources().getQuantityString(
                R.plurals.pe_pause_point_time_up_subtitle, mTimeUpMinutes, mTimeUpMinutes,
                mAppLabel));
        mPrimary.setText(getString(R.string.pe_pause_point_close_app, mAppLabel));
        mPrimary.setOnClickListener(v -> {
            PePausePoint.disallow(this, mPackageName);
            leave();
        });
        mSecondary.setText(getResources().getQuantityString(R.plurals.pe_pause_point_more_time,
                PePausePoint.EXTRA_MINUTES, PePausePoint.EXTRA_MINUTES));
        mSecondary.setOnClickListener(v -> {
            allowFor(PePausePoint.EXTRA_MINUTES);
            // The app is right below this screen.
            finishAndRemoveTask();
        });
    }

    // Leaving.

    private void allowFor(int minutes) {
        final long now = System.currentTimeMillis();
        PePausePoint.allow(this, mPackageName, now + minutes * 60_000L);
        PePausePointTimeUpReceiver.schedule(this, mPackageName, minutes, now);
    }

    /** Opens the app the user wanted. */
    private void open() {
        if (mLeaving) {
            return;
        }
        mLeaving = true;
        saveReflection(true);
        if (PePausePoint.PLAN.equals(mType) && mPlanMinutes > 0) {
            allowFor(mPlanMinutes);
        } else {
            PePausePointTimeUpReceiver.cancel(this, mPackageName);
            PePausePoint.allow(this, mPackageName,
                    System.currentTimeMillis() + PePausePoint.GRACE_MILLIS);
        }
        start(PePausePoint.getLaunchIntent(this, mPackageName));
        finishAndRemoveTask();
    }

    /** Opens another app instead. */
    private void divertTo(@NonNull String packageName) {
        if (mLeaving) {
            return;
        }
        mLeaving = true;
        final Intent intent = PePausePoint.getLaunchIntent(this, packageName);
        start(intent != null ? intent : homeIntent());
        finishAndRemoveTask();
    }

    /** Leaves without opening the app. */
    private void leave() {
        if (mLeaving) {
            return;
        }
        mLeaving = true;
        saveReflection(false);
        start(homeIntent());
        finishAndRemoveTask();
    }

    private void openSettings() {
        if (mLeaving) {
            return;
        }
        mLeaving = true;
        new SubSettingLauncher(this)
                .setDestination(PePausePointSettings.class.getName())
                .setTitleRes(R.string.pe_pause_point_title)
                .setSourceMetricsCategory(SettingsEnums.MANAGE_APPLICATIONS)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                .launch();
        finishAndRemoveTask();
    }

    private void start(@Nullable Intent intent) {
        if (intent == null) {
            return;
        }
        try {
            startActivity(intent);
        } catch (RuntimeException e) {
            Log.w(TAG, "Cannot start " + intent, e);
        }
    }

    @NonNull
    private static Intent homeIntent() {
        return new Intent(Intent.ACTION_MAIN)
                .addCategory(Intent.CATEGORY_HOME)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}
