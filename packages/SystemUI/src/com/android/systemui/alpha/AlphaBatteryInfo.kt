/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.alpha

import java.util.Locale

/**
 * The lock screen's charging details as A16 showed them under the charging text, such as
 * "1.5A · 7.5W · 5.0V · 36.2°C". Values that are unknown (0 or less) are left out.
 *
 * @param currentMicroAmps BatteryManager.EXTRA_MAX_CHARGING_CURRENT
 * @param wattageMicroWatts BatteryStatus.maxChargingWattage
 * @param voltageMicroVolts BatteryManager.EXTRA_MAX_CHARGING_VOLTAGE
 * @param temperatureTenthsC BatteryManager.EXTRA_TEMPERATURE
 */
fun chargingDetails(
    currentMicroAmps: Int,
    wattageMicroWatts: Int,
    voltageMicroVolts: Int,
    temperatureTenthsC: Int,
): String {
    val details = mutableListOf<String>()
    if (currentMicroAmps >= 1_000_000) {
        details += String.format(Locale.US, "%.1f", currentMicroAmps / 1_000_000f) + "A"
    } else if (currentMicroAmps > 0) {
        details += String.format(Locale.US, "%.0f", currentMicroAmps / 1_000f) + "mA"
    }
    if (wattageMicroWatts > 0) {
        details += String.format(Locale.US, "%.1f", wattageMicroWatts / 1_000_000f) + "W"
    }
    if (voltageMicroVolts > 0) {
        details += String.format(Locale.US, "%.1f", voltageMicroVolts / 1_000_000f) + "V"
    }
    if (temperatureTenthsC > 0) {
        details += String.format(Locale.US, "%.1f", temperatureTenthsC / 10f) + "°C"
    }
    return details.joinToString(" · ")
}
