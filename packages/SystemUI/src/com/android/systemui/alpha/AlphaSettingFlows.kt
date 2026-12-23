/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.systemui.alpha

import android.content.Context
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.UserHandle
import android.provider.Settings
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Whether an AlphaDroid switch is on for the stored [raw] value: unset or unparsable means
 * [default], any other number means on unless it is 0, as `Settings.*.getInt(...) != 0` reads it.
 */
fun isOn(raw: String?, default: Boolean): Boolean {
    val value = raw?.trim()?.toIntOrNull() ?: return default
    return value != 0
}

/** A stored integer, or [default] when it is unset or unparsable. */
fun intOr(raw: String?, default: Int): Int = raw?.trim()?.toIntOrNull() ?: default

// ---- Android-only below ----

/** Which settings table a key lives in. */
enum class AlphaSettingsTable {
    SYSTEM,
    SECURE;

    fun uri(key: String): Uri =
        when (this) {
            SYSTEM -> Settings.System.getUriFor(key)
            SECURE -> Settings.Secure.getUriFor(key)
        }

    /** The current user's stored value, or null when it is unset. */
    fun read(context: Context, key: String): String? =
        when (this) {
            SYSTEM ->
                Settings.System.getStringForUser(
                    context.contentResolver,
                    key,
                    UserHandle.USER_CURRENT,
                )
            SECURE ->
                Settings.Secure.getStringForUser(
                    context.contentResolver,
                    key,
                    UserHandle.USER_CURRENT,
                )
        }
}

/** The current user's raw value of [key], again whenever any user changes it. */
fun alphaSettingFlow(context: Context, table: AlphaSettingsTable, key: String): Flow<String?> =
    callbackFlow {
            val observer =
                object : ContentObserver(Handler(Looper.getMainLooper())) {
                    override fun onChange(selfChange: Boolean) {
                        trySend(table.read(context, key))
                    }
                }
            context.contentResolver.registerContentObserver(
                table.uri(key),
                false,
                observer,
                UserHandle.USER_ALL,
            )
            trySend(table.read(context, key))
            awaitClose { context.contentResolver.unregisterContentObserver(observer) }
        }
        .distinctUntilChanged()

/** Whether an AlphaDroid switch is on, see [isOn]. */
fun alphaSwitchFlow(
    context: Context,
    table: AlphaSettingsTable,
    key: String,
    default: Boolean,
): Flow<Boolean> = alphaSwitchFlowOf(alphaSettingFlow(context, table, key), default)

private fun alphaSwitchFlowOf(raw: Flow<String?>, default: Boolean): Flow<Boolean> =
    kotlinx.coroutines.flow.flow { raw.collect { emit(isOn(it, default)) } }.distinctUntilChanged()

/** Reads an AlphaDroid switch once, see [isOn]. */
fun alphaSwitch(context: Context, table: AlphaSettingsTable, key: String, default: Boolean) =
    isOn(table.read(context, key), default)
