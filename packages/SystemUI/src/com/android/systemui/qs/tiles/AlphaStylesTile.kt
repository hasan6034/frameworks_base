/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles

import android.content.Intent
import android.database.ContentObserver
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.service.quicksettings.Tile
import android.widget.Button
import com.android.internal.graphics.alpha.AlphaThemeSettings
import com.android.internal.logging.MetricsLogger
import com.android.systemui.animation.Expandable
import com.android.systemui.dagger.qualifiers.Background
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.plugins.ActivityStarter
import com.android.systemui.plugins.FalsingManager
import com.android.systemui.plugins.qs.QSTile
import com.android.systemui.plugins.statusbar.StatusBarStateController
import com.android.systemui.qs.QSHost
import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.logging.QSLogger
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.tiles.dialog.AlphaStylesDialog
import com.android.systemui.qs.tiles.dialog.visibleAlphaStyle
import com.android.systemui.res.R
import com.android.systemui.settings.UserTracker
import com.android.systemui.statusbar.policy.KeyguardStateController
import javax.inject.Inject

class AlphaStylesTile
@Inject
constructor(
    host: QSHost,
    uiEventLogger: QsEventLogger,
    @Background backgroundLooper: Looper,
    @Main private val mainHandler: Handler,
    falsingManager: FalsingManager,
    metricsLogger: MetricsLogger,
    statusBarStateController: StatusBarStateController,
    activityStarter: ActivityStarter,
    qsLogger: QSLogger,
    private val userTracker: UserTracker,
    private val keyguardStateController: KeyguardStateController,
    private val picker: AlphaStylesDialog,
) :
    QSTileImpl<QSTile.State>(
        host,
        uiEventLogger,
        backgroundLooper,
        mainHandler,
        falsingManager,
        metricsLogger,
        statusBarStateController,
        activityStarter,
        qsLogger,
    ) {

    private var listening = false
    private val observer =
        object : ContentObserver(mHandler) {
            override fun onChange(selfChange: Boolean) {
                refreshState()
            }
        }

    override fun newTileState() = QSTile.State()

    override fun handleClick(expandable: Expandable?) {
        val userId = userTracker.userId
        mainHandler.post {
            if (isDestroyed) return@post
            val locked = keyguardStateController.isShowing
            val show = Runnable {
                if (isDestroyed || userId != userTracker.userId || userTracker.isUserSwitching)
                    return@Runnable
                // The bouncer stands between the tap and the dialog, so the tile may be gone.
                picker.show(expandable.takeUnless { locked })
            }
            if (locked) mActivityStarter.postQSRunnableDismissingKeyguard(show) else show.run()
        }
    }

    override fun handleUpdateState(state: QSTile.State, arg: Any?) {
        val selection = AlphaThemeSettings.read(mContext.contentResolver, userTracker.userId)
        val values = mContext.resources.getStringArray(R.array.alpha_style_values)
        val names = mContext.resources.getStringArray(R.array.alpha_style_entries)
        val style = visibleAlphaStyle(selection.styleOverlay)
        state.label = tileLabel
        state.secondaryLabel = names[values.indexOf(style).coerceAtLeast(0)]
        state.state = Tile.STATE_INACTIVE
        state.icon = maybeLoadResourceIcon(R.drawable.ic_qs_alpha_styles)
        state.contentDescription = state.label
        state.stateDescription = state.secondaryLabel
        state.expandedAccessibilityClassName = Button::class.java.name
        state.handlesLongClick = true
    }

    override fun handleSetListening(listening: Boolean) {
        super.handleSetListening(listening)
        this.listening = listening
        mContext.contentResolver.unregisterContentObserver(observer)
        if (listening) {
            mContext.contentResolver.registerContentObserver(
                Settings.Secure.getUriFor(Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES),
                false,
                observer,
                userTracker.userId,
            )
        }
    }

    override fun handleUserSwitch(newUserId: Int) {
        handleSetListening(listening)
        super.handleUserSwitch(newUserId)
    }

    override fun handleDestroy() {
        mContext.contentResolver.unregisterContentObserver(observer)
        mainHandler.post { picker.dismiss() }
        super.handleDestroy()
    }

    /** Alpha Visuals' Theme page, where the style's shape, palette and component choices live. */
    override fun getLongClickIntent() =
        Intent(ACTION_ALPHA_VISUALS)
            .setPackage(ALPHA_VISUALS_PACKAGE)
            .putExtra(SPA_DESTINATION, THEME_PAGE)

    override fun getTileLabel(): CharSequence =
        mContext.getString(R.string.quick_settings_alpha_styles_label)

    companion object {
        const val TILE_SPEC = "alpha_styles"
        private const val ALPHA_VISUALS_PACKAGE = "com.alpha.visuals"
        private const val ACTION_ALPHA_VISUALS = "com.alpha.visuals.action.VISUALS"
        // SettingsLib SPA's start-page extra and the route of Alpha Visuals' ThemePageProvider.
        private const val SPA_DESTINATION = "spaActivityDestination"
        private const val THEME_PAGE = "Theme"
    }
}
