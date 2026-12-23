/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
import com.android.systemui.alpha.isOn

/** Host checks for how AlphaDroid switches read stored values; boundary types come from run.py. */
fun main() {
    check(isOn(null, default = true)) { "unset uses the default (on)" }
    check(!isOn(null, default = false)) { "unset uses the default (off)" }
    check(isOn("1", default = false)) { "1 is on" }
    check(!isOn("0", default = true)) { "0 is off" }
    check(isOn("2", default = false)) { "any other number is on, as Settings.getInt != 0" }
    check(isOn("garbage", default = true)) { "unparsable falls back to the default" }
    check(!isOn("garbage", default = false)) { "unparsable falls back to the default (off)" }
    println("AlphaSettingFlows: unset, on, off, other number, unparsable passed")
}
