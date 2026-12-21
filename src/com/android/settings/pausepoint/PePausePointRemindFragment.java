/*
 * SPDX-FileCopyrightText: PixelExperience-Reborn
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settings.pausepoint;

import android.app.Activity;
import android.app.settings.SettingsEnums;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.ImageDecoder;
import android.graphics.Outline;
import android.net.Uri;
import android.os.Bundle;
import android.provider.MediaStore;
import android.util.Log;
import android.view.View;
import android.view.ViewOutlineProvider;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.preference.EditTextPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceScreen;
import androidx.preference.PreferenceViewHolder;

import com.android.settings.R;
import com.android.settings.SettingsPreferenceFragment;
import com.android.settingslib.utils.ThreadUtils;
import com.android.settingslib.widget.FooterPreference;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;

/**
 * Sets up Remind: the photo it shows and the message above it. The photo is copied, scaled
 * down, into the private storage of Settings, so it stays even if the original goes.
 */
public class PePausePointRemindFragment extends SettingsPreferenceFragment {
    private static final String TAG = "PePausePointRemind";
    private static final int REQUEST_PHOTO = 1;
    private static final int MAX_PHOTO_SIDE = 1600;

    private PhotoPreference mPhoto;
    private Preference mChoose;
    private Preference mRemove;
    private EditTextPreference mMessage;

    @Override
    public int getMetricsCategory() {
        return SettingsEnums.MANAGE_APPLICATIONS;
    }

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState,
            @Nullable String rootKey) {
        final Context context = getPrefContext();
        final PreferenceScreen screen = getPreferenceManager().createPreferenceScreen(context);

        mPhoto = new PhotoPreference(context);
        mPhoto.setKey("photo");
        mPhoto.setOrder(0);
        screen.addPreference(mPhoto);

        mChoose = new Preference(context);
        mChoose.setKey("choose");
        mChoose.setOrder(1);
        mChoose.setOnPreferenceClickListener(preference -> {
            choosePhoto();
            return true;
        });
        screen.addPreference(mChoose);

        mRemove = new Preference(context);
        mRemove.setKey("remove");
        mRemove.setTitle(R.string.pe_pause_point_remind_remove);
        mRemove.setOrder(2);
        mRemove.setOnPreferenceClickListener(preference -> {
            removePhoto();
            return true;
        });
        screen.addPreference(mRemove);

        mMessage = new EditTextPreference(context);
        mMessage.setKey("message");
        mMessage.setTitle(R.string.pe_pause_point_remind_message);
        mMessage.setDialogTitle(R.string.pe_pause_point_remind_message);
        mMessage.setPersistent(false);
        mMessage.setOrder(3);
        mMessage.setOnBindEditTextListener(editText -> {
            editText.setHint(R.string.pe_pause_point_remind_default_message);
            editText.setSingleLine(false);
            editText.setMaxLines(3);
            editText.setFilters(new android.text.InputFilter[] {
                    new android.text.InputFilter.LengthFilter(120)});
        });
        mMessage.setOnPreferenceChangeListener((preference, value) -> {
            PePausePoint.setRemindMessage(getPrefContext(), (String) value);
            refresh();
            return false;
        });
        screen.addPreference(mMessage);

        final FooterPreference footer = new FooterPreference(context);
        footer.setKey("footer");
        footer.setTitle(R.string.pe_pause_point_remind_footer);
        footer.setOrder(4);
        screen.addPreference(footer);
        setPreferenceScreen(screen);
    }

    @Override
    public void onResume() {
        super.onResume();
        refresh();
    }

    private void refresh() {
        final Context context = getPrefContext();
        final boolean hasPhoto = PePausePoint.getRemindPhoto(context).isFile();
        mPhoto.setVisible(hasPhoto);
        mPhoto.reload();
        mRemove.setVisible(hasPhoto);
        mChoose.setTitle(hasPhoto ? R.string.pe_pause_point_remind_change
                : R.string.pe_pause_point_remind_choose);
        final String custom = PePausePoint.getCustomRemindMessage(context);
        mMessage.setText(custom);
        mMessage.setSummary(PePausePoint.getRemindMessage(context));
    }

    private void choosePhoto() {
        try {
            startActivityForResult(new Intent(MediaStore.ACTION_PICK_IMAGES), REQUEST_PHOTO);
        } catch (ActivityNotFoundException e) {
            try {
                startActivityForResult(new Intent(Intent.ACTION_GET_CONTENT)
                        .setType("image/*")
                        .addCategory(Intent.CATEGORY_OPENABLE), REQUEST_PHOTO);
            } catch (ActivityNotFoundException e2) {
                Log.w(TAG, "No photo picker", e2);
            }
        }
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (requestCode != REQUEST_PHOTO) {
            super.onActivityResult(requestCode, resultCode, data);
            return;
        }
        final Uri uri = data != null ? data.getData() : null;
        if (resultCode != Activity.RESULT_OK || uri == null) {
            return;
        }
        final Context context = getPrefContext().getApplicationContext();
        ThreadUtils.postOnBackgroundThread(() -> {
            final boolean saved = savePhoto(context, uri);
            ThreadUtils.postOnMainThread(() -> {
                if (!saved) {
                    Toast.makeText(context, R.string.pe_pause_point_remind_failed,
                            Toast.LENGTH_SHORT).show();
                }
                if (getActivity() != null) {
                    refresh();
                }
            });
        });
    }

    /** Decodes the picked photo, scales it down and stores it as the Remind photo. */
    private static boolean savePhoto(@NonNull Context context, @NonNull Uri uri) {
        final File target = PePausePoint.getRemindPhoto(context);
        final File temp = new File(target.getParentFile(), target.getName() + ".tmp");
        try {
            final Bitmap bitmap = ImageDecoder.decodeBitmap(
                    ImageDecoder.createSource(context.getContentResolver(), uri),
                    (decoder, info, source) -> {
                        final int width = info.getSize().getWidth();
                        final int height = info.getSize().getHeight();
                        final float scale = Math.min(1f,
                                (float) MAX_PHOTO_SIDE / Math.max(width, height));
                        decoder.setTargetSize(Math.max(1, Math.round(width * scale)),
                                Math.max(1, Math.round(height * scale)));
                        decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    });
            try (FileOutputStream out = new FileOutputStream(temp)) {
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 90, out)) {
                    throw new IOException("Cannot compress");
                }
                out.getFD().sync();
            }
            bitmap.recycle();
            if (!temp.renameTo(target)) {
                throw new IOException("Cannot move " + temp);
            }
            return true;
        } catch (IOException | RuntimeException e) {
            Log.w(TAG, "Cannot save the photo", e);
            temp.delete();
            return false;
        }
    }

    private void removePhoto() {
        final File photo = PePausePoint.getRemindPhoto(getPrefContext());
        if (photo.exists() && !photo.delete()) {
            Log.w(TAG, "Cannot delete " + photo);
        }
        refresh();
    }

    /** The photo, with rounded corners. */
    private static final class PhotoPreference extends Preference {
        private int mGeneration;

        PhotoPreference(@NonNull Context context) {
            super(context);
            setLayoutResource(R.layout.pe_pause_point_photo_preview);
            setSelectable(false);
            setPersistent(false);
        }

        void reload() {
            mGeneration++;
            notifyChanged();
        }

        @Override
        public void onBindViewHolder(@NonNull PreferenceViewHolder holder) {
            super.onBindViewHolder(holder);
            final ImageView image = (ImageView) holder.findViewById(R.id.pe_pause_point_photo);
            final float radius = 24 * getContext().getResources().getDisplayMetrics().density;
            image.setOutlineProvider(new ViewOutlineProvider() {
                @Override
                public void getOutline(View view, Outline outline) {
                    outline.setRoundRect(0, 0, view.getWidth(), view.getHeight(), radius);
                }
            });
            image.setClipToOutline(true);
            final File file = PePausePoint.getRemindPhoto(getContext());
            final int width = getContext().getResources().getDisplayMetrics().widthPixels;
            final int generation = mGeneration;
            image.setTag(generation);
            ThreadUtils.postOnBackgroundThread(() -> {
                final Bitmap bitmap = PePausePointActivity.decode(file, width);
                ThreadUtils.postOnMainThread(() -> {
                    if (Integer.valueOf(generation).equals(image.getTag())) {
                        image.setImageBitmap(bitmap);
                    }
                });
            });
        }
    }
}
