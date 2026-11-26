/*
 * Copyright (C) 2025 The Android Open Source Project
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package com.android.systemui.shade.ui

import android.content.Context
import android.content.res.Configuration
import android.graphics.Color
import android.os.UserHandle
import com.android.internal.graphics.ColorUtils
import com.android.internal.graphics.alpha.AlphaThemeSettings
import com.android.systemui.res.R

object ShadeColors {
    /**
     * Calculate notification shade panel color.
     *
     * @param context Context to resolve colors.
     * @param blurSupported Whether blur is enabled (can be off due to battery saver)
     * @param withScrim Whether to composite a scrim when blur is enabled (used by legacy shade).
     * @return color for the shade panel.
     */
    @JvmStatic
    fun shadePanel(context: Context, blurSupported: Boolean, withScrim: Boolean): Int {
        return if (blurSupported) {
            if (withScrim) {
                ColorUtils.compositeColors(
                    shadePanelStandard(context),
                    shadePanelScrimBehind(context),
                )
            } else {
                shadePanelStandard(context)
            }
        } else {
            shadePanelFallback(context)
        }
    }

    @JvmStatic
    fun notificationScrim(context: Context, blurSupported: Boolean): Int {
        return if (blurSupported) {
            notificationScrimStandard(context)
        } else {
            notificationScrimFallback(context)
        }
    }

    /**
     * The scrim behind Quick Settings, cut around the notifications' (ScrimController), in the
     * page's colour under every style, at the user's opacity for the style when one is chosen
     * ([ShadeSurfaceColors.scrims]) and the style's own otherwise ([ShadeSurfaceColors.own]).
     *
     * @param shadeBlurs Whether the shade blurs what lies behind it: the user's opacity can go
     *   lower when it does ([ShadeSurfaceColors.level]).
     */
    @JvmStatic
    fun scrimBehind(context: Context, blurSupported: Boolean, shadeBlurs: Boolean): Int =
        scrims(context, blurSupported, shadeBlurs)[0]

    /** The scrim behind the notifications, the page's tone, beside [scrimBehind]. */
    @JvmStatic
    fun scrimNotifications(context: Context, blurSupported: Boolean, shadeBlurs: Boolean): Int =
        scrims(context, blurSupported, shadeBlurs)[1]

    /**
     * The two scrims under the Control Deck, as [scrimBehind] and [scrimNotifications] are
     * otherwise: the deck's own tone ([ShadeSurfaceColors.controlDeck]) behind Quick Settings, and
     * the page around it, as in Settings.
     */
    @JvmStatic
    fun deckScrims(context: Context, blurSupported: Boolean, shadeBlurs: Boolean): IntArray {
        val page = context.getColor(com.android.internal.R.color.alpha_role_page)
        return scrims(
            context,
            blurSupported,
            shadeBlurs,
            ShadeSurfaceColors.controlDeck(
                page,
                context.getColor(com.android.internal.R.color.alpha_role_panel),
            ),
            ShadeSurfaceColors.quickSettings(page),
        )
    }

    /** Whether the shade takes the user's opacity for the current style rather than its own. */
    @JvmStatic
    fun followsUserOpacity(context: Context): Boolean = shadeLevel(context) != null

    /** The user's shade opacity for the current style, 0.5 to 1, or null for the style's own. */
    @JvmStatic
    fun shadeLevel(context: Context): Float? {
        val shade =
            AlphaThemeSettings.read(context.contentResolver, UserHandle.USER_CURRENT).shade
        return if (shade == AlphaThemeSettings.SHADE_OWN) null else shade / 100f
    }

    private fun scrims(context: Context, blurSupported: Boolean, shadeBlurs: Boolean): IntArray =
        scrims(
            context,
            blurSupported,
            shadeBlurs,
            shadePanelFallback(context),
            notificationScrimFallback(context),
        )

    private fun scrims(
        context: Context,
        blurSupported: Boolean,
        shadeBlurs: Boolean,
        behindColor: Int,
        notificationsColor: Int,
    ): IntArray {
        // A style that blurs keeps its own scrims' opacity, not their colours.
        val behind =
            ColorUtils.setAlphaComponent(
                behindColor,
                Color.alpha(shadePanel(context, blurSupported, withScrim = true)),
            )
        val notifications =
            ColorUtils.setAlphaComponent(
                notificationsColor,
                Color.alpha(notificationScrim(context, blurSupported)),
            )
        val level = shadeLevel(context) ?: return ShadeSurfaceColors.own(behind, notifications)
        return ShadeSurfaceColors.scrims(
            behind,
            notifications,
            ShadeSurfaceColors.level(level, shadeBlurs, isNight(context)),
            context.getColor(com.android.internal.R.color.alpha_role_text),
            context.getColor(com.android.internal.R.color.alpha_role_sub),
        )
    }

    @JvmStatic
    fun shadePanelScrimBehind(context: Context): Int {
        return context.resources.getColor(
            com.android.internal.R.color.shade_panel_scrim,
            context.theme,
        )
    }

    /**
     * Background color of the rounded cornered rect behind Notifications in Single- or SplitShade.
     */
    @JvmStatic
    fun classicShadeNotificationScrimBg(
        context: Context,
        blurSupported: Boolean,
        composited: Boolean,
    ): Int {
        if (!blurSupported) return notificationScrimFallback(context)
        val surfaceEffect0Color =
            context.resources.getColor(
                com.android.internal.R.color.customColorSurfaceEffect0,
                context.theme,
            )
        if (!composited) {
            // SplitShade (avoid adding the shade panel with scrim)
            return surfaceEffect0Color
        }
        // SingleShade
        val shadePanelWithScrim = shadePanel(context, blurSupported, withScrim = true)
        return ColorUtils.compositeColors(surfaceEffect0Color, shadePanelWithScrim)
    }

    @JvmStatic
    private fun shadePanelStandard(context: Context): Int {
        val layerAbove =
            context.resources.getColor(com.android.internal.R.color.shade_panel_fg, context.theme)
        val layerBelow =
            context.resources.getColor(com.android.internal.R.color.shade_panel_bg, context.theme)
        return ColorUtils.compositeColors(layerAbove, layerBelow)
    }

    @JvmStatic
    private fun shadePanelFallback(context: Context): Int {
        return ShadeSurfaceColors.quickSettings(
            context.getColor(com.android.internal.R.color.alpha_role_page)
        )
    }

    @JvmStatic
    private fun notificationScrimStandard(context: Context): Int {
        return ColorUtils.setAlphaComponent(
            context.getColor(R.color.notification_scrim_base),
            (0.5f * 255).toInt(),
        )
    }

    @JvmStatic
    private fun notificationScrimFallback(context: Context): Int {
        return ShadeSurfaceColors.notifications(
            context.getColor(com.android.internal.R.color.alpha_role_page),
            context.getColor(com.android.internal.R.color.alpha_role_panel),
            isNight(context),
        )
    }

    private fun isNight(context: Context): Boolean =
        context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK ==
            Configuration.UI_MODE_NIGHT_YES
}
