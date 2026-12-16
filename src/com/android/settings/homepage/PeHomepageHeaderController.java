/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.homepage;

import android.app.settings.SettingsEnums;
import android.bluetooth.BluetoothAdapter;
import android.bluetooth.BluetoothDevice;
import android.bluetooth.BluetoothManager;
import android.content.ActivityNotFoundException;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.hardware.display.DisplayManager;
import android.media.AudioManager;
import android.net.wifi.WifiInfo;
import android.net.wifi.WifiManager;
import android.os.PowerManager;
import android.os.UserHandle;
import android.os.UserManager;
import android.text.TextUtils;
import android.util.Log;
import android.view.Display;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;

import com.android.settings.DisplaySettings;
import com.android.settings.R;
import com.android.settings.activityembedding.ActivityEmbeddingUtils;
import com.android.settings.connecteddevice.BluetoothDashboardFragment;
import com.android.settings.core.BasePreferenceController;
import com.android.settings.core.SubSettingLauncher;
import com.android.settings.display.TopLevelWallpaperPreferenceController;
import com.android.settings.network.NetworkProviderSettings;
import com.android.settings.notification.SoundSettings;
import com.android.settingslib.RestrictedLockUtils;
import com.android.settingslib.RestrictedLockUtilsInternal;
import com.android.settingslib.core.lifecycle.LifecycleObserver;
import com.android.settingslib.core.lifecycle.events.OnStart;
import com.android.settingslib.core.lifecycle.events.OnStop;
import com.android.settingslib.widget.LayoutPreference;

/**
 * Top of the Settings homepage (PixelExperience): the Wallpaper & style banner with its
 * breathing background (PeBreathingHeroDrawable), the connections card (Wi-Fi and Bluetooth
 * with their states) and the display and sound tiles. It replaces the homepage entries it
 * leads to, so they are hidden from the list, and each part opens the page of what it shows:
 * <ul>
 * <li>the banner: Wallpaper &amp; style, as the homepage entry does
 *     (TopLevelWallpaperPreferenceController);
 * <li>the title of the card: Connections (PeConnectionsFragment), which leads to Network &amp;
 *     internet and Connected devices, the two homepage entries the card replaces;
 * <li>Wi-Fi: Internet (NetworkProviderSettings), the page of ACTION_WIFI_SETTINGS;
 * <li>Bluetooth: the Bluetooth page with its switch (BluetoothDashboardFragment);
 * <li>the tiles: Display and Sound &amp; vibration.
 * </ul>
 */
public class PeHomepageHeaderController extends BasePreferenceController
        implements LifecycleObserver, OnStart, OnStop {
    private static final String TAG = "PeHomepageHeader";
    private static final String THEME_PICKER = "com.android.wallpaper";
    /** As the homepage entry, for the wallpaper picker to know where it was opened from. */
    private static final String WALLPAPER_KEY = "top_level_wallpaper";
    private static final String LAUNCHED_SETTINGS = "app_launched_settings";
    private static final String VOLUME_CHANGED_ACTION = "android.media.VOLUME_CHANGED_ACTION";

    /** Homepage entries the header leads to; the connectivity category is then empty. */
    @VisibleForTesting
    static final String[] REPLACED = {
        "top_level_network", "top_level_connected_devices", "top_level_display",
        "top_level_sound", "top_level_wallpaper", "top_level_connectivity_category",
    };

    @Nullable private View mRoot;
    @Nullable private PreferenceScreen mScreen;
    @Nullable private PeBreathingHeroDrawable mHero;
    private boolean mRegistered;

    private final BroadcastReceiver mReceiver = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            if (PowerManager.ACTION_POWER_SAVE_MODE_CHANGED.equals(intent.getAction())) {
                refreshHero();
            } else {
                updateStates();
            }
        }
    };

    public PeHomepageHeaderController(Context context, String key) {
        super(context, key);
    }

    @Override
    public int getAvailabilityStatus() {
        return AVAILABLE_UNSEARCHABLE;
    }

    @Override
    public void displayPreference(PreferenceScreen screen) {
        super.displayPreference(screen);
        mScreen = screen;
        LayoutPreference preference = screen.findPreference(getPreferenceKey());
        if (preference == null) {
            return;
        }
        mRoot = preference.findViewById(R.id.pe_home_header);
        setUpHero();
        bindClicks();
        hideReplaced();
        updateStates();
    }

    @Override
    public void updateState(Preference preference) {
        super.updateState(preference);
        // The other homepage controllers run before; keep their entries hidden.
        hideReplaced();
        updateStates();
    }

    @Override
    public void onStart() {
        if (mRegistered) {
            return;
        }
        IntentFilter filter = new IntentFilter();
        filter.addAction(WifiManager.WIFI_STATE_CHANGED_ACTION);
        filter.addAction(WifiManager.NETWORK_STATE_CHANGED_ACTION);
        filter.addAction(BluetoothAdapter.ACTION_STATE_CHANGED);
        filter.addAction(BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED);
        filter.addAction(VOLUME_CHANGED_ACTION);
        filter.addAction(AudioManager.RINGER_MODE_CHANGED_ACTION);
        filter.addAction(PowerManager.ACTION_POWER_SAVE_MODE_CHANGED);
        // Protected system broadcasts only (Wi-Fi, Bluetooth, audio, battery saver); they
        // refresh the UI.
        mContext.registerReceiver(mReceiver, filter, Context.RECEIVER_EXPORTED);
        mRegistered = true;
        updateStates();
        refreshHero();
    }

    @Override
    public void onStop() {
        if (mRegistered) {
            mContext.unregisterReceiver(mReceiver);
            mRegistered = false;
        }
    }

    private void hideReplaced() {
        if (mScreen == null) {
            return;
        }
        for (String key : REPLACED) {
            Preference preference = mScreen.findPreference(key);
            if (preference != null) {
                preference.setVisible(false);
            }
        }
    }

    /** The breathing background of the banner, in the Monet colors of this theme. */
    private void setUpHero() {
        View hero = mRoot != null ? mRoot.findViewById(R.id.pe_home_personalize) : null;
        if (hero == null) {
            return;
        }
        if (!(hero.getBackground() instanceof PeBreathingHeroDrawable)) {
            hero.setBackground(new PeBreathingHeroDrawable(hero.getContext()));
        }
        mHero = (PeBreathingHeroDrawable) hero.getBackground();
    }

    private void refreshHero() {
        if (mHero != null) {
            mHero.refresh();
        }
    }

    private void bindClicks() {
        if (mRoot == null) {
            return;
        }
        mRoot.findViewById(R.id.pe_home_personalize).setOnClickListener(
                v -> openWallpaper(v.getContext()));
        mRoot.findViewById(R.id.pe_home_connections).setOnClickListener(
                v -> open(PeConnectionsFragment.class.getName(), R.string.pe_home_connections));
        mRoot.findViewById(R.id.pe_home_wifi).setOnClickListener(
                v -> open(NetworkProviderSettings.class.getName(),
                        R.string.provider_internet_settings));
        mRoot.findViewById(R.id.pe_home_bluetooth).setOnClickListener(
                v -> open(BluetoothDashboardFragment.class.getName(),
                        R.string.bluetooth_settings_title));
        mRoot.findViewById(R.id.pe_home_display).setOnClickListener(
                v -> open(DisplaySettings.class.getName(), R.string.pe_home_display));
        mRoot.findViewById(R.id.pe_home_sound).setOnClickListener(
                v -> open(SoundSettings.class.getName(), R.string.pe_home_sound));
    }

    private void open(String fragment, int title) {
        new SubSettingLauncher(mContext)
                .setDestination(fragment)
                .setTitleRes(title)
                .setSourceMetricsCategory(SettingsEnums.DASHBOARD_SUMMARY)
                .launch();
    }

    /**
     * Wallpaper & style, as the homepage entry opens it (TopLevelWallpaperPreferenceController):
     * the picker the Settings configuration names, unless an admin forbids changing the
     * wallpaper. Without that picker, ThemePicker or any wallpaper picker. Started from the
     * context of the banner, the activity, as the homepage entry starts it from its own.
     */
    private void openWallpaper(Context context) {
        RestrictedLockUtils.EnforcedAdmin admin =
                RestrictedLockUtilsInternal.checkIfRestrictionEnforced(context,
                        UserManager.DISALLOW_SET_WALLPAPER, UserHandle.myUserId());
        if (admin != null) {
            RestrictedLockUtils.sendShowAdminSupportDetailsIntent(context, admin);
            return;
        }
        TopLevelWallpaperPreferenceController wallpaper =
                new TopLevelWallpaperPreferenceController(context, WALLPAPER_KEY);
        if (wallpaper.getAvailabilityStatus() == AVAILABLE_UNSEARCHABLE) {
            Intent intent = new Intent().setComponent(wallpaper.getComponentName()).putExtra(
                    context.getString(R.string.config_wallpaper_picker_launch_extra),
                    LAUNCHED_SETTINGS);
            if (wallpaper.areStylesAvailable()
                    && !ActivityEmbeddingUtils.isEmbeddingActivityEnabled(context)) {
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
            }
            try {
                context.startActivity(intent);
                return;
            } catch (ActivityNotFoundException e) {
                Log.w(TAG, "Cannot open " + wallpaper.getComponentName(), e);
            }
        }
        Intent intent = new Intent(Intent.ACTION_SET_WALLPAPER)
                .setPackage(THEME_PICKER)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        try {
            context.startActivity(intent);
        } catch (ActivityNotFoundException e) {
            try {
                context.startActivity(intent.setPackage(null));
            } catch (ActivityNotFoundException e2) {
                Log.w(TAG, "No wallpaper picker", e2);
            }
        }
    }

    private void updateStates() {
        if (mRoot == null) {
            return;
        }
        updateWifi();
        updateBluetooth();
        ((TextView) mRoot.findViewById(R.id.pe_home_display_summary)).setText(displaySummary());
        ((TextView) mRoot.findViewById(R.id.pe_home_sound_summary)).setText(soundSummary());
    }

    private void updateWifi() {
        WifiManager wifi = mContext.getSystemService(WifiManager.class);
        boolean on = wifi != null && wifi.isWifiEnabled();
        String ssid = null;
        if (on) {
            WifiInfo info = wifi.getConnectionInfo();
            if (info != null && info.getNetworkId() != -1) {
                ssid = ssid(info.getSSID());
            }
        }
        setConnection(R.id.pe_home_wifi_icon, R.id.pe_home_wifi_status, ssid != null,
                !on ? mContext.getString(R.string.pe_home_off)
                        : ssid != null ? ssid : mContext.getString(R.string.pe_home_not_connected));
    }

    private void updateBluetooth() {
        BluetoothManager manager = mContext.getSystemService(BluetoothManager.class);
        BluetoothAdapter adapter = manager != null ? manager.getAdapter() : null;
        boolean on = adapter != null && adapter.isEnabled();
        String device = null;
        if (on) {
            try {
                for (BluetoothDevice d : adapter.getBondedDevices()) {
                    if (d.isConnected()) {
                        device = d.getAlias() != null ? d.getAlias() : d.getName();
                        break;
                    }
                }
            } catch (SecurityException e) {
                Log.w(TAG, "Cannot read the Bluetooth devices", e);
            }
        }
        setConnection(R.id.pe_home_bluetooth_icon, R.id.pe_home_bluetooth_status, on,
                !on ? mContext.getString(R.string.pe_home_off)
                        : device != null ? device : mContext.getString(R.string.pe_home_on));
    }

    /** Active: Monet primary icon and status; otherwise the neutral off look. */
    private void setConnection(int iconId, int statusId, boolean active, String status) {
        ImageView icon = mRoot.findViewById(iconId);
        TextView text = mRoot.findViewById(statusId);
        icon.setBackgroundResource(active ? R.drawable.pe_firmware_icon_bg : R.drawable.pe_home_off_bg);
        icon.setImageTintList(mContext.getColorStateList(active
                ? R.color.pe_firmware_on_primary_container : R.color.pe_firmware_on_surface_variant));
        text.setText(status);
        text.setTextColor(mContext.getColorStateList(active
                ? R.color.pe_firmware_primary : R.color.pe_firmware_on_surface_variant));
    }

    /** "WQHD+ · 120 Hz": the resolution class and the highest refresh rate. */
    private String displaySummary() {
        DisplayManager dm = mContext.getSystemService(DisplayManager.class);
        Display display = dm != null ? dm.getDisplay(Display.DEFAULT_DISPLAY) : null;
        if (display == null) {
            return "";
        }
        int shortSide = 0;
        float refreshRate = 0;
        for (Display.Mode mode : display.getSupportedModes()) {
            shortSide = Math.max(shortSide,
                    Math.min(mode.getPhysicalWidth(), mode.getPhysicalHeight()));
            refreshRate = Math.max(refreshRate, mode.getRefreshRate());
        }
        return mContext.getString(R.string.pe_home_display_value, resolutionClass(shortSide),
                Math.round(refreshRate));
    }

    @VisibleForTesting
    static String resolutionClass(int shortSide) {
        if (shortSide >= 1440) {
            return "WQHD+";
        }
        if (shortSide >= 1080) {
            return "FHD+";
        }
        if (shortSide >= 720) {
            return "HD+";
        }
        return shortSide + "p";
    }

    /** Ring volume in percent, or silent / vibrate. */
    private String soundSummary() {
        AudioManager audio = mContext.getSystemService(AudioManager.class);
        if (audio == null) {
            return "";
        }
        switch (audio.getRingerMode()) {
            case AudioManager.RINGER_MODE_SILENT:
                return mContext.getString(R.string.pe_home_silent);
            case AudioManager.RINGER_MODE_VIBRATE:
                return mContext.getString(R.string.pe_home_vibrate);
            default:
                int max = audio.getStreamMaxVolume(AudioManager.STREAM_RING);
                int volume = audio.getStreamVolume(AudioManager.STREAM_RING);
                return mContext.getString(R.string.pe_home_ring,
                        max > 0 ? Math.round(volume * 100f / max) : 0);
        }
    }

    /** The SSID without its quotes, or null when it is unknown. */
    @VisibleForTesting
    static String ssid(@Nullable String raw) {
        if (TextUtils.isEmpty(raw) || WifiManager.UNKNOWN_SSID.equals(raw)) {
            return null;
        }
        if (raw.length() > 1 && raw.startsWith("\"") && raw.endsWith("\"")) {
            return raw.substring(1, raw.length() - 1);
        }
        return raw;
    }
}
