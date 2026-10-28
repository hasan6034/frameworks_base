/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.dagger

import com.android.systemui.qs.QsEventLogger
import com.android.systemui.qs.pipeline.shared.TileSpec
import com.android.systemui.qs.shared.model.TileCategory
import com.android.systemui.qs.tileimpl.QSTileImpl
import com.android.systemui.qs.tiles.AlphaStylesTile
import com.android.systemui.qs.tiles.base.shared.model.QSTileConfig
import com.android.systemui.qs.tiles.base.shared.model.QSTileUIConfig
import com.android.systemui.res.R
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.multibindings.IntoMap
import dagger.multibindings.StringKey

@Module
interface AlphaStylesModule {
    @Binds
    @IntoMap
    @StringKey(AlphaStylesTile.TILE_SPEC)
    fun bindAlphaStylesTile(tile: AlphaStylesTile): QSTileImpl<*>

    // Existing device catalogs and restored tile lists may still use the A16 tile spec.
    @Binds
    @IntoMap
    @StringKey(LEGACY_TILE_SPEC)
    fun bindLegacyAlphaStylesTile(tile: AlphaStylesTile): QSTileImpl<*>

    companion object {
        const val LEGACY_TILE_SPEC = "ui_style"

        @Provides
        @IntoMap
        @StringKey(AlphaStylesTile.TILE_SPEC)
        fun provideAlphaStylesTileConfig(logger: QsEventLogger) =
            tileConfig(logger, AlphaStylesTile.TILE_SPEC)

        @Provides
        @IntoMap
        @StringKey(LEGACY_TILE_SPEC)
        fun provideLegacyAlphaStylesTileConfig(logger: QsEventLogger) =
            tileConfig(logger, LEGACY_TILE_SPEC)

        private fun tileConfig(logger: QsEventLogger, spec: String) =
            QSTileConfig(
                tileSpec = TileSpec.create(spec),
                uiConfig =
                    QSTileUIConfig.Resource(
                        iconRes = R.drawable.ic_qs_alpha_styles,
                        labelRes = R.string.quick_settings_alpha_styles_label,
                    ),
                instanceId = logger.getNewInstanceId(),
                category = TileCategory.DISPLAY,
            )
    }
}
