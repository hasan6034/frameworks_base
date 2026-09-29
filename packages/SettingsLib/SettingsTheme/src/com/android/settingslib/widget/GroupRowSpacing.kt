/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */
package com.android.settingslib.widget

/**
 * An adapter that can say when a row continues the same preference group.
 * The list then uses settingslib_preference_group_row_gap for that row.
 */
interface GroupRowSpacing {
    fun joinsNextRow(position: Int): Boolean
}
