/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.util.alpha;

import java.util.Map;
import java.util.Set;

/**
 * What Google Photos sees when its spoof is on: a Pixel XL, so that it offers unlimited
 * original-quality backup. Pure data with no Android dependencies, so that it can be checked on
 * the host; {@code android.app.Instrumentation} and {@code ApplicationPackageManager} apply it.
 *
 * @hide
 */
public final class PhotosSpoof {
    public static final String PHOTOS_PACKAGE = "com.google.android.apps.photos";

    private static final Map<String, String> PIXEL_XL_PROPS = Map.of(
            "BRAND", "google",
            "MANUFACTURER", "Google",
            "DEVICE", "marlin",
            "PRODUCT", "marlin",
            "HARDWARE", "marlin",
            "ID", "QP1A.191005.007.A3",
            "MODEL", "Pixel XL",
            "FINGERPRINT",
                    "google/marlin/marlin:10/QP1A.191005.007.A3/5972272:user/release-keys");

    /**
     * Pixel and Tensor era features a Pixel XL lacks: Photos must not see them. This wins over
     * {@link #SHOWN}, as A16 checked its Pixel list first.
     */
    private static final Set<String> HIDDEN = Set.of(
            "com.google.android.feature.PIXEL_EXPERIENCE",
            "com.google.android.feature.GOOGLE_BUILD",
            "com.google.android.feature.GOOGLE_EXPERIENCE",
            "com.google.android.apps.photos.PIXEL_2019_PRELOAD",
            "com.google.android.apps.photos.PIXEL_2019_MIDYEAR_PRELOAD",
            "com.google.android.apps.photos.PIXEL_2018_PRELOAD",
            "com.google.android.apps.photos.PIXEL_2017_PRELOAD",
            "com.google.android.feature.PIXEL_2021_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2020_EXPERIENCE",
            "com.google.android.feature.PIXEL_2020_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2019_EXPERIENCE",
            "com.google.android.feature.PIXEL_2019_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2018_EXPERIENCE",
            "com.google.android.feature.PIXEL_2017_EXPERIENCE",
            "com.google.android.feature.PIXEL_2026_EXPERIENCE",
            "com.google.android.feature.PIXEL_2026_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2025_EXPERIENCE",
            "com.google.android.feature.PIXEL_2025_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2024_EXPERIENCE",
            "com.google.android.feature.PIXEL_2024_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2023_EXPERIENCE",
            "com.google.android.feature.PIXEL_2023_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2022_EXPERIENCE",
            "com.google.android.feature.PIXEL_2022_MIDYEAR_EXPERIENCE",
            "com.google.android.feature.PIXEL_2021_EXPERIENCE");

    /** Nexus-era and general Google features a Pixel XL has: Photos must see them. */
    private static final Set<String> SHOWN = Set.of(
            "com.google.android.apps.photos.NEXUS_PRELOAD",
            "com.google.android.apps.photos.nexus_preload",
            "com.google.android.feature.ASI",
            "com.google.android.feature.ANDROID_ONE_EXPERIENCE",
            "com.google.android.feature.GOOGLE_FI_BUNDLED",
            "com.google.android.feature.LILY_EXPERIENCE",
            "com.google.android.feature.TURBO_PRELOAD",
            "com.google.android.feature.WELLBEING",
            "com.google.lens.feature.IMAGE_INTEGRATION",
            "com.google.lens.feature.CAMERA_INTEGRATION",
            "com.google.photos.trust_debug_certs",
            "com.google.android.feature.AER_OPTIMIZED",
            "com.google.android.feature.NEXT_GENERATION_ASSISTANT",
            "android.software.game_service",
            "com.google.android.feature.EXCHANGE_6_2",
            "com.google.android.apps.dialer.call_recording_audio",
            "com.google.android.apps.dialer.SUPPORTED");

    /** Set once per process by Instrumentation when it applied the spoof to this app. */
    private static volatile boolean sActive;

    private PhotosSpoof() {}

    /** Records that this process is Photos with the spoof applied. */
    public static void setActive(boolean active) {
        sActive = active;
    }

    /** Whether this process is Photos with the spoof applied. */
    public static boolean isActive() {
        return sActive;
    }

    private static boolean applies(String packageName, boolean enabled) {
        return enabled && PHOTOS_PACKAGE.equals(packageName);
    }

    /** The Build fields to overwrite, by field name; empty unless it is Photos with the spoof on. */
    public static Map<String, String> propsFor(String packageName, boolean enabled) {
        return applies(packageName, enabled) ? PIXEL_XL_PROPS : Map.of();
    }

    /**
     * Whether Photos should be told it has {@code feature}: {@code TRUE} or {@code FALSE} to
     * override the device's answer, {@code null} to leave it alone.
     */
    public static Boolean featureOverride(String packageName, boolean enabled, String feature) {
        if (feature == null || !applies(packageName, enabled)) return null;
        if (HIDDEN.contains(feature)) return Boolean.FALSE;
        if (SHOWN.contains(feature)) return Boolean.TRUE;
        return null;
    }
}
