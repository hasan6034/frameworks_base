/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.alpha

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

/** An AlphaDroid switch as Compose state, updated when the user changes it. */
@Composable
fun rememberAlphaSwitch(table: AlphaSettingsTable, key: String, default: Boolean): Boolean {
    val context = LocalContext.current.applicationContext
    val flow = remember(table, key, default) { alphaSwitchFlow(context, table, key, default) }
    val initial = remember(table, key, default) { alphaSwitch(context, table, key, default) }
    return flow.collectAsState(initial).value
}

/** An AlphaDroid integer setting as Compose state, [default] when unset or unparsable. */
@Composable
fun rememberAlphaInt(table: AlphaSettingsTable, key: String, default: Int): Int {
    val context = LocalContext.current.applicationContext
    val flow = remember(table, key) { alphaSettingFlow(context, table, key) }
    val initial = remember(table, key) { table.read(context, key) }
    return intOr(flow.collectAsState(initial).value, default)
}
