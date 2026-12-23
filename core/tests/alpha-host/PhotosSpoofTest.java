/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.internal.util.alpha.PhotosSpoof;

import java.util.Map;

/** Host checks for the Google Photos spoof table; Android types are stubbed by run.py. */
public class PhotosSpoofTest {
    private static final String PHOTOS = "com.google.android.apps.photos";

    private static void check(boolean condition, String what) {
        if (!condition) throw new AssertionError(what);
    }

    public static void main(String[] args) {
        Map<String, String> props = PhotosSpoof.propsFor(PHOTOS, true);
        check("Pixel XL".equals(props.get("MODEL")), "MODEL is Pixel XL");
        check("marlin".equals(props.get("DEVICE")), "DEVICE is marlin");
        check("marlin".equals(props.get("PRODUCT")), "PRODUCT is marlin");
        check("google".equals(props.get("BRAND")), "BRAND is google");
        check("google/marlin/marlin:10/QP1A.191005.007.A3/5972272:user/release-keys"
                .equals(props.get("FINGERPRINT")), "FINGERPRINT matches A16");
        check(props.size() == 8, "eight Build fields as in A16");

        check(PhotosSpoof.propsFor(PHOTOS, false).isEmpty(), "disabled: no props");
        check(PhotosSpoof.propsFor("com.android.chrome", true).isEmpty(), "other app: no props");
        check(PhotosSpoof.propsFor(null, true).isEmpty(), "null package: no props");

        check(Boolean.FALSE.equals(PhotosSpoof.featureOverride(PHOTOS, true,
                "com.google.android.feature.PIXEL_2021_EXPERIENCE")), "tensor-era feature hidden");
        check(Boolean.FALSE.equals(PhotosSpoof.featureOverride(PHOTOS, true,
                "com.google.android.apps.photos.PIXEL_2019_PRELOAD")), "pixel preload hidden");
        check(Boolean.TRUE.equals(PhotosSpoof.featureOverride(PHOTOS, true,
                "com.google.android.apps.photos.NEXUS_PRELOAD")), "nexus preload shown");
        for (String both : new String[] {"com.google.android.feature.PIXEL_EXPERIENCE",
                "com.google.android.feature.GOOGLE_BUILD",
                "com.google.android.feature.GOOGLE_EXPERIENCE"}) {
            // In both A16 lists; the Pixel list was checked first, so Photos never saw them.
            check(Boolean.FALSE.equals(PhotosSpoof.featureOverride(PHOTOS, true, both)),
                    both + " hidden (pixel list wins, as in A16)");
        }
        check(Boolean.TRUE.equals(PhotosSpoof.featureOverride(PHOTOS, true,
                "com.google.android.feature.WELLBEING")), "other google feature shown");
        check(PhotosSpoof.featureOverride(PHOTOS, true, "android.hardware.camera") == null,
                "unrelated feature untouched");
        check(PhotosSpoof.featureOverride(PHOTOS, false,
                "com.google.android.feature.PIXEL_2021_EXPERIENCE") == null, "disabled: untouched");
        check(PhotosSpoof.featureOverride("com.android.chrome", true,
                "com.google.android.feature.PIXEL_2021_EXPERIENCE") == null, "other app: untouched");
        check(PhotosSpoof.featureOverride(PHOTOS, true, null) == null, "null feature: untouched");
        check(!PhotosSpoof.isActive(), "inactive until the process applies it");
        PhotosSpoof.setActive(true);
        check(PhotosSpoof.isActive(), "active once applied");
        System.out.println("PhotosSpoof: props, disabled/other/null package, feature overrides passed");
    }
}
