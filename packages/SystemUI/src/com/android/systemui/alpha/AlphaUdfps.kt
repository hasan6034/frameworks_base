/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
@file:JvmName("AlphaUdfps")

package com.android.systemui.alpha

/**
 * The entry of the UDFPS icon or animation list that Settings.System.UDFPS_ICON or
 * UDFPS_ANIM_STYLE selects, or 0 (the default) when the stored [stored] is outside the [count]
 * entries the resource package has, so that a bad value never crashes SystemUI.
 */
fun udfpsIndex(stored: Int, count: Int): Int = if (stored in 0 until count) stored else 0

// ---- Android-only below ----

/** The resource package with the UDFPS icons (array "udfps_icons"). */
const val UDFPS_ICONS_PACKAGE = "com.alpha.udfps.icons"

/** The resource package with the UDFPS press animations (array "udfps_animation_styles"). */
const val UDFPS_ANIMATIONS_PACKAGE = "com.alpha.udfps.animations"

/** Whether [packageName] is installed for this user. */
fun isPackageInstalled(context: android.content.Context, packageName: String): Boolean =
    try {
        context.packageManager.getPackageInfo(packageName, 0)
        true
    } catch (e: android.content.pm.PackageManager.NameNotFoundException) {
        false
    }
