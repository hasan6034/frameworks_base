/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.alpha.udfpsIndex

fun main() {
    check(udfpsIndex(6, 10) == 6) { "A16's stored icon 6 stays 6" }
    check(udfpsIndex(0, 10) == 0) { "0 is the default" }
    check(udfpsIndex(9, 10) == 9) { "last entry" }
    check(udfpsIndex(10, 10) == 0) { "one past the end falls back to the default" }
    check(udfpsIndex(99, 10) == 0) { "out of range falls back to the default" }
    check(udfpsIndex(-1, 10) == 0) { "negative falls back to the default" }
    check(udfpsIndex(3, 0) == 0) { "no entries (package missing): default" }
    println("AlphaUdfps: in range, default, last, past end, negative, empty passed")
}
