/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.internal.util.alpha;

/**
 * Overwrites a {@code String} field of {@link android.os.Build} in this process.
 *
 * <p>ART treats the Build fields as write-protected: reflection may not change them in apps that
 * target an SDK above 36, but JNI may, as Zygote does when it reloads them. This goes through JNI
 * for that reason.
 *
 * @hide
 */
public final class BuildFieldWriter {
    private BuildFieldWriter() {}

    /**
     * Sets {@code android.os.Build.<field>} to {@code value}.
     *
     * @return false when Build has no such {@code String} field.
     */
    public static native boolean nSetBuildString(String field, String value);
}
