/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.alpha.QS_PANEL_BLUR_INTENSITY_DEFAULT
import com.android.systemui.alpha.qsBlurRadius

fun main() {
    check(QS_PANEL_BLUR_INTENSITY_DEFAULT == 100) { "A16 default is full blur" }
    check(qsBlurRadius(100, 40) == 40) { "40% of 100px" }
    check(qsBlurRadius(75, 40) == 30) { "40% of 75px" }
    check(qsBlurRadius(100, 100) == 100) { "100% leaves the radius alone" }
    check(qsBlurRadius(100, 0) == 0) { "0% removes the blur" }
    check(qsBlurRadius(100, -5) == 0) { "negative clamps to 0" }
    check(qsBlurRadius(100, 150) == 100) { "over 100 clamps to 100" }
    check(qsBlurRadius(0, 40) == 0) { "no blur stays none" }
    println("AlphaShadeTuning: scale, clamp low/high, default, zero radius passed")
}
