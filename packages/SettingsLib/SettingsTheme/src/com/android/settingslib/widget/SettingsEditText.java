/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.settingslib.widget;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.util.AttributeSet;
import android.widget.EditText;

import com.android.settingslib.widget.theme.R;

/**
 * The editor in a SettingsLib preference dialog. Editing, IME, selection and error messages
 * remain the platform EditText's; an applied style supplies only the field's paint and spacing.
 * The default, disabled style gate (Stock) leaves the native widget untouched.
 */
public class SettingsEditText extends EditText {
    private Drawable mFieldBackground;
    private Drawable mErrorBackground;

    public SettingsEditText(Context context) {
        this(context, null);
    }

    public SettingsEditText(Context context, AttributeSet attrs) {
        this(context, attrs, android.R.attr.editTextStyle);
    }

    public SettingsEditText(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        if (!getResources().getBoolean(R.bool.settingslib_edit_text_style)) {
            return;
        }
        mFieldBackground = context.getDrawable(R.drawable.settingslib_edit_text_background);
        mErrorBackground = context.getDrawable(R.drawable.settingslib_edit_text_error_background);
        // Clearing the drawable's filter alone is insufficient: View reapplies its saved tint.
        // This is a platform EditText, so there is no AppCompat background-tint helper to clear.
        setBackgroundTintList(null);
        updateFieldBackground();
        setMinHeight(getResources().getDimensionPixelSize(R.dimen.settingslib_edit_text_min_height));
        setTextColor(context.getColorStateList(R.color.settingslib_edit_text_color));
        setHintTextColor(context.getColorStateList(R.color.settingslib_edit_text_hint_color));
    }

    @Override
    public void setError(CharSequence error, Drawable icon) {
        // The one-argument overload and native IME error clearing also enter here. Preserve
        // the platform error popup, caller-supplied icon and accessibility announcement.
        super.setError(error, icon);
        updateFieldBackground();
    }

    private void updateFieldBackground() {
        // TextView may call virtual methods during construction, before these are initialized.
        if (mFieldBackground == null) {
            return;
        }
        final Drawable background = getError() == null ? mFieldBackground : mErrorBackground;
        if (getBackground() != background) {
            setBackground(background);
        }
    }
}
