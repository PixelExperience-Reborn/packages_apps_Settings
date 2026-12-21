/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.app.settings.SettingsEnums;
import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.CheckBox;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settings.core.SubSettingLauncher;
import com.android.settingslib.widget.FooterPreference;

import java.util.Set;

/**
 * Chooses the pause points to show. Each row has a box to choose it; Remind and Divert also
 * open a page to pick their photo or apps, and only show once that is done.
 */
public class PePausePointTypesFragment extends SettingsPreferenceFragment {

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.MANAGE_APPLICATIONS;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState,
            @Nullable String rootKey) {
        final Context context = getPrefContext();
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);
        int order = 0;
        for (String type : PePausePoint.TYPES) {
            final TypePreference preference = new TypePreference(context, type, this);
            preference.setOrder(order++);
            screen.addPreference(preference);
        }
        final FooterPreference footer = new FooterPreference(context);
        footer.setKey("footer");
        footer.setTitle(R.string.pe_pause_point_types_footer);
        footer.setOrder(order);
        screen.addPreference(footer);
        setPreferenceScreen(screen);
    }

    @Override
    public void onResume() {
        super.onResume();
        final PreferenceScreen screen = getPreferenceScreen();
        for (int i = 0; i < screen.getPreferenceCount(); i++) {
            if (screen.getPreference(i) instanceof TypePreference) {
                ((TypePreference) screen.getPreference(i)).refresh();
            }
        }
    }

    @Nullable
    static String getSetupFragment(@NonNull String type) {
        switch (type) {
            case PePausePoint.REMIND:
                return PePausePointRemindFragment.class.getName();
            case PePausePoint.DIVERT:
                return PePausePointDivertFragment.class.getName();
            default:
                return null;
        }
    }

    void openSetup(@NonNull String type) {
        final String fragment = getSetupFragment(type);
        if (fragment == null) {
            return;
        }
        new SubSettingLauncher(getPrefContext())
                .setDestination(fragment)
                .setTitleRes(PePausePoint.getTitleRes(type))
                .setSourceMetricsCategory(getMetricsCategory())
                .launch();
    }

    /** A pause point: its name, what it does or still needs, a chevron and a box. */
    static final class TypePreference extends Preference {
        private final String mType;
        private final PePausePointTypesFragment mFragment;
        private boolean mChosen;

        TypePreference(@NonNull Context context, @NonNull String type,
                @NonNull PePausePointTypesFragment fragment) {
            super(context);
            mType = type;
            mFragment = fragment;
            setKey("pe_pause_point_type_" + type);
            setTitle(PePausePoint.getTitleRes(type));
            setPersistent(false);
            setWidgetLayoutResource(R.layout.pe_pause_point_type_widget);
            refresh();
        }

        void refresh() {
            final Context context = getContext();
            mChosen = PePausePoint.getChosenTypes(context).contains(mType);
            if (!PePausePoint.isReady(context, mType)) {
                setSummary(PePausePoint.REMIND.equals(mType)
                        ? R.string.pe_pause_point_remind_needs_photo
                        : R.string.pe_pause_point_divert_needs_apps);
            } else {
                setSummary(PePausePoint.getSummaryRes(mType));
            }
            notifyChanged();
        }

        private boolean hasSetup() {
            return getSetupFragment(mType) != null;
        }

        private void setChosen(boolean chosen) {
            if (chosen == mChosen) {
                return;
            }
            final Set<String> chosenTypes = PePausePoint.getChosenTypes(getContext());
            if (!chosen && chosenTypes.size() == 1 && chosenTypes.contains(mType)) {
                // Keep at least one pause point.
                notifyChanged();
                return;
            }
            PePausePoint.setTypeChosen(getContext(), mType, chosen);
            mChosen = chosen;
            notifyChanged();
            if (chosen && !PePausePoint.isReady(getContext(), mType)) {
                mFragment.openSetup(mType);
            }
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            final boolean setup = hasSetup();
            holder.findViewById(R.id.pe_pause_point_type_chevron)
                    .setVisibility(setup ? View.VISIBLE : View.GONE);
            holder.findViewById(R.id.pe_pause_point_type_divider)
                    .setVisibility(setup ? View.VISIBLE : View.GONE);
            final CheckBox box = (CheckBox) holder.findViewById(R.id.pe_pause_point_type_check);
            box.setOnCheckedChangeListener(null);
            box.setChecked(mChosen);
            box.setContentDescription(getTitle());
            box.setOnCheckedChangeListener((button, checked) -> setChosen(checked));
            // With a page to open, the row opens it and only the box chooses.
            box.setClickable(setup);
            box.setFocusable(setup);
            box.setImportantForAccessibility(setup ? View.IMPORTANT_FOR_ACCESSIBILITY_YES
                    : View.IMPORTANT_FOR_ACCESSIBILITY_NO);
            holder.itemView.setAccessibilityDelegate(setup ? null
                    : new View.AccessibilityDelegate() {
                        @Override
                        public void onInitializeAccessibilityNodeInfo(View host,
                                AccessibilityNodeInfo info) {
                            super.onInitializeAccessibilityNodeInfo(host, info);
                            info.setClassName(CheckBox.class.getName());
                            info.setCheckable(true);
                            info.setChecked(mChosen);
                        }
                    });
        }

        @Override
        protected void onClick() {
            if (hasSetup()) {
                mFragment.openSetup(mType);
            } else {
                setChosen(!mChosen);
            }
        }
    }
}
