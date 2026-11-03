/* Copyright (C) 2026 The AlphaDroid Project. SPDX-License-Identifier: Apache-2.0 */
package com.android.systemui.qs.layout

/** Package and originating profile are one value, so observers cannot see a mixed pair. */
internal data class QsMediaHistoryEntry(val userId: Int, val packageName: String) {
    fun encode(): String = "v1:$userId:$packageName"

    companion object {
        fun decode(value: String?, ownerId: Int): QsMediaHistoryEntry? {
            val raw = value?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val parts = raw.split(':')
            val userId: Int
            val packageName: String
            if (parts.size == 1) {
                // Before profiles were recorded, history belonged to the selected user.
                userId = ownerId
                packageName = raw
            } else {
                if (parts.size != 3 || parts[0] != "v1") return null
                userId = parts[1].toIntOrNull() ?: return null
                packageName = parts[2]
            }
            if (userId < 0 || !PACKAGE.matches(packageName)) return null
            return QsMediaHistoryEntry(userId, packageName)
        }

        private val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)*")
    }
}
