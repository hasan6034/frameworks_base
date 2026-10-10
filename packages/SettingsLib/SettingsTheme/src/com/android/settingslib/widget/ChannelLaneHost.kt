/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.widget

/**
 * A preference that lays out its own row, such as a Compose preference on a native page. In a
 * Channel group it takes the group's icon lane, so its icon and text line up with the native
 * rows', and the native row adds no inset of its own; null outside a Channel group.
 */
interface ChannelLaneHost {
    fun setChannelLane(lane: Boolean?)
}
