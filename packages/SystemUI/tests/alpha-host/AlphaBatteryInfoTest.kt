/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.alpha.chargingDetails

fun main() {
    check(chargingDetails(1_500_000, 7_500_000, 5_000_000, 362) == "1.5A · 7.5W · 5.0V · 36.2°C") {
        "all four values, A16 format"
    }
    check(chargingDetails(850_000, 0, 0, 0) == "850mA") { "under 1A shows mA, zeroes are left out" }
    check(chargingDetails(999_999, 0, 0, 0) == "1000mA") { "rounds to whole mA below 1A" }
    check(chargingDetails(1_000_000, 0, 0, 0) == "1.0A") { "1A boundary" }
    check(chargingDetails(0, 0, 9_000_000, 0) == "9.0V") { "voltage only" }
    check(chargingDetails(-1, -1, -1, -1) == "") { "unknown values: nothing" }
    check(chargingDetails(0, 0, 0, 0) == "") { "nothing to show" }
    println("AlphaBatteryInfo: all values, mA/A boundary, rounding, unknown, empty passed")
}
