/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.tiles.dialog

import android.app.UiModeManager
import android.content.ContentResolver
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.database.ContentObserver
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.graphics.drawable.LayerDrawable
import android.os.Handler
import android.os.UserHandle
import android.provider.Settings
import android.view.ContextThemeWrapper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.isInvisible
import com.android.internal.R as InternalR
import com.android.internal.graphics.alpha.AlphaPalette
import com.android.internal.graphics.alpha.AlphaThemeSettings
import com.android.internal.jank.Cuj
import com.android.systemui.animation.DialogCuj
import com.android.systemui.animation.DialogTransitionAnimator
import com.android.systemui.animation.Expandable
import com.android.systemui.animation.TransitionAnimator
import com.android.systemui.dagger.qualifiers.Main
import com.android.systemui.res.R
import com.android.systemui.settings.UserTracker
import com.android.systemui.shade.domain.interactor.ShadeDialogContextInteractor
import com.android.systemui.statusbar.phone.DialogDelegate
import com.android.systemui.statusbar.phone.SystemUIDialog
import javax.inject.Inject

/** A view onto the same appearance record used by Display settings. */
class AlphaStylesDialog
@Inject
constructor(
    private val dialogFactory: SystemUIDialog.Factory,
    private val dialogTransitionAnimator: DialogTransitionAnimator,
    private val shadeContext: ShadeDialogContextInteractor,
    private val userTracker: UserTracker,
    @Main private val handler: Handler,
) {
    private var userId = UserHandle.USER_NULL
    private var currentDialog: SystemUIDialog? = null
    private var content: View? = null
    private var resolver: ContentResolver? = null
    private val rebuild = Runnable { if (currentDialog?.isShowing == true) render() }
    private val observer =
        object : ContentObserver(handler) {
            override fun onChange(selfChange: Boolean) {
                bind()
            }
        }
    private val userCallback =
        object : UserTracker.Callback {
            override fun onBeforeUserSwitching(newUser: Int) {
                dismiss()
            }
        }

    /** Shows the dialog over the panel, from [expandable] when it is given. */
    fun show(expandable: Expandable? = null) {
        if (currentDialog != null || userTracker.isUserSwitching) return
        userId = userTracker.userId
        resolver = userTracker.userContext.contentResolver
        resolver!!.registerContentObserver(
            Settings.Secure.getUriFor(Settings.Secure.THEME_CUSTOMIZATION_OVERLAY_PACKAGES),
            false,
            observer,
            userId,
        )
        userTracker.addCallback(userCallback, { handler.post(it) })
        render(expandable)
    }

    fun dismiss() {
        handler.removeCallbacks(rebuild)
        resolver?.unregisterContentObserver(observer)
        resolver = null
        userTracker.removeCallback(userCallback)
        userId = UserHandle.USER_NULL
        val previous = currentDialog
        currentDialog = null
        content = null
        previous?.dismiss()
    }

    private fun scheduleRebuild() {
        handler.removeCallbacks(rebuild)
        // Overlay application can deliver several configurations in the same transaction.
        handler.postDelayed(rebuild, 100)
    }

    private fun isCurrentUser() =
        userId != UserHandle.USER_NULL &&
            userId == userTracker.userId &&
            !userTracker.isUserSwitching

    private fun render(expandable: Expandable? = null) {
        if (!isCurrentUser()) {
            dismiss()
            return
        }
        val previous = currentDialog
        currentDialog = null
        content = null
        if (previous != null) {
            // A rebuild replaces the dialog in place instead of closing it into the tile.
            dialogTransitionAnimator.disableAllCurrentDialogsExitAnimations()
            previous.dismiss()
        }

        // A fresh theme also refreshes cached native dialog and button drawables after an RRO.
        val context = ContextThemeWrapper(shadeContext.context, SystemUIDialog.DEFAULT_THEME)
        val initialConfiguration = Configuration(context.resources.configuration)
        val delegate =
            object : DialogDelegate<SystemUIDialog> {
                override fun onConfigurationChanged(
                    dialog: SystemUIDialog,
                    configuration: Configuration,
                ) {
                    if (currentDialog === dialog && initialConfiguration != configuration)
                        scheduleRebuild()
                }
            }
        val dialog =
            dialogFactory.create(delegate, context, SystemUIDialog.DEFAULT_THEME, true, true)
        val view = LayoutInflater.from(dialog.context).inflate(R.layout.alpha_styles_dialog, null)
        currentDialog = dialog
        content = view
        dialog.setTitle(R.string.quick_settings_alpha_styles_label)
        dialog.setMessage(R.string.alpha_styles_scope)
        dialog.setPositiveButton(R.string.alpha_styles_done, { _, _ -> dismiss() })
        dialog.setView(view)
        dialog.setOnDismissListener { if (currentDialog === dialog) dismiss() }
        bind()
        val controller =
            expandable?.dialogTransitionController(
                DialogCuj(Cuj.CUJ_SHADE_DIALOG_OPEN, INTERACTION_JANK_TAG)
            )
        when {
            controller == null -> dialog.show()
            TransitionAnimator.dynamicTargetResolutionEnabled() ->
                dialogTransitionAnimator.show(
                    dialog,
                    expandable::dialogTransitionController,
                    controller.cuj,
                    animateBackgroundBoundsChange = true,
                )
            else ->
                dialogTransitionAnimator.show(
                    dialog,
                    controller,
                    animateBackgroundBoundsChange = true,
                )
        }
    }

    /** Shows the stored choices. Applied choices also rebuild the dialog for their resources. */
    private fun bind() {
        val view = content ?: return
        if (!isCurrentUser()) {
            dismiss()
            return
        }
        val selection = AlphaThemeSettings.read(resolver!!, userId)
        bindField(
            view.requireViewById(R.id.alpha_styles_style),
            R.array.alpha_style_values,
            R.array.alpha_style_entries,
            visibleAlphaStyle(selection.styleOverlay),
        ) {
            AlphaThemeSettings.setStyle(resolver!!, userId, it)
        }
        bindField(
            view.requireViewById(R.id.alpha_styles_palette),
            R.array.alpha_palette_values,
            R.array.alpha_palette_entries,
            selection.activePalette(),
        ) {
            AlphaThemeSettings.setPalette(resolver!!, userId, it)
        }
        bindField(
            view.requireViewById(R.id.alpha_styles_shape),
            R.array.alpha_shape_values,
            R.array.alpha_shape_entries,
            selection.shapePolicy,
        ) {
            AlphaThemeSettings.setShape(resolver!!, userId, it)
        }
        bindSwatches(view, selection)
    }

    private fun bindField(
        field: Spinner,
        values: Int,
        entries: Int,
        current: String,
        apply: (String) -> Boolean,
    ) {
        val keys = field.resources.getStringArray(values)
        if (field.adapter == null) {
            field.adapter =
                ArrayAdapter(
                        field.context,
                        R.layout.alpha_styles_field_item,
                        field.resources.getStringArray(entries),
                    )
                    .apply { setDropDownViewResource(R.layout.alpha_styles_menu_item) }
        }
        field.onItemSelectedListener = null
        field.setSelection(keys.indexOf(current).coerceAtLeast(0), false)
        // A Spinner reports its initial selection after layout, so only a different key applies.
        field.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {
                override fun onItemSelected(
                    parent: AdapterView<*>,
                    item: View?,
                    position: Int,
                    id: Long,
                ) {
                    if (keys[position] != current) choose { apply(keys[position]) }
                }

                override fun onNothingSelected(parent: AdapterView<*>) {}
            }
    }

    private fun bindSwatches(view: View, selection: AlphaThemeSettings.Selection) {
        val accents = view.requireViewById<LinearLayout>(R.id.alpha_styles_accents)
        val backgrounds = view.requireViewById<LinearLayout>(R.id.alpha_styles_backgrounds)
        val alpha = selection.alphaPalette
        val context = accents.context
        val density = context.resources.displayMetrics.density
        val size = (SWATCH_DP * density).toInt()
        val gap = (SWATCH_GAP_DP * density).toInt()
        // The accents fill one row of three; the backgrounds two, so both groups are as wide.
        // Under Monet the notes take the rows' space, wrapping within it, so neither the dialog
        // nor the shared row changes.
        val width = COLUMNS * size + (COLUMNS - 1) * gap
        val rows = (AlphaPalette.BACKGROUNDS + COLUMNS - 1) / COLUMNS
        val notes =
            listOf(R.id.alpha_styles_accent_wallpaper, R.id.alpha_styles_background_wallpaper)
                .map { view.requireViewById<TextView>(it) }
        for ((row, note) in listOf(accents, backgrounds).zip(notes)) {
            row.removeAllViews()
            row.minimumWidth = width
            row.minimumHeight = if (row === backgrounds) rows * size + (rows - 1) * gap else size
            row.isInvisible = !alpha
            note.maxWidth = width
            note.isInvisible = alpha
        }
        if (!alpha) return

        val night = context.resources.configuration.isNightModeActive
        val contrast = context.getSystemService(UiModeManager::class.java).contrast
        val chosen = selectedAccent(selection)
        fun tokens(accent: Int, background: Int) =
            AlphaPalette.resolve(
                selection.palette,
                accent,
                background,
                night,
                contrast,
                selection.styleOverlay,
            )
        // An external palette change can arrive before its observer callback.
        fun current(): Boolean {
            val latest = AlphaThemeSettings.read(resolver!!, userId)
            if (latest.alphaPalette && latest.palette == selection.palette) return true
            bind()
            return false
        }

        AlphaPalette.accentTones(selection.palette).forEachIndexed { index, accent ->
            val colors = tokens(accent, selection.background)
            addSwatch(
                accents,
                colors.primary,
                colors.onStrong,
                edge = null,
                selected = accent == chosen,
                label = context.getString(R.string.alpha_styles_accent_number, index + 1),
            ) {
                if (current()) choose { AlphaThemeSettings.setAccent(resolver!!, userId, accent) }
            }
        }
        // The chosen background is the dialog's own panel, so every swatch keeps an edge. Each
        // is its page with a surface on it.
        val edge = context.getColor(InternalR.color.alpha_role_line)
        BACKGROUND_NAMES.forEachIndexed { background, name ->
            if (background % COLUMNS == 0) {
                backgrounds.addView(
                    LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL },
                    LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                        if (background > 0) topMargin = gap
                    },
                )
            }
            val colors = tokens(chosen, background)
            addSwatch(
                backgrounds.getChildAt(backgrounds.childCount - 1) as LinearLayout,
                colors.page,
                colors.text,
                edge,
                selected = background == selection.background,
                label = context.getString(name),
                surface = colors.panel,
            ) {
                if (current()) {
                    choose { AlphaThemeSettings.setBackground(resolver!!, userId, background) }
                }
            }
        }
    }

    private fun addSwatch(
        row: LinearLayout,
        fill: Int,
        ink: Int,
        edge: Int?,
        selected: Boolean,
        label: String,
        surface: Int? = null,
        onChoose: () -> Unit,
    ) {
        val context = row.context
        val res = context.resources
        val density = res.displayMetrics.density
        val ring = context.getColor(InternalR.color.alpha_role_text)
        val corner = res.getDimension(InternalR.dimen.alpha_shape_control)
        val swatch =
            ImageView(context).apply {
                background =
                    swatch(fill, edge, corner, if (selected) ring else null, density, surface)
                if (selected) {
                    setImageResource(R.drawable.ic_check)
                    imageTintList = ColorStateList.valueOf(ink)
                    scaleType = ImageView.ScaleType.CENTER
                }
                contentDescription = label
                isSelected = selected
                setOnClickListener { if (!selected) onChoose() }
            }
        val size = (SWATCH_DP * density).toInt()
        row.addView(
            swatch,
            LinearLayout.LayoutParams(size, size).apply {
                if (row.childCount > 0) marginStart = (SWATCH_GAP_DP * density).toInt()
            },
        )
    }

    /** Writes one choice; a failed write puts the stored choice back on screen. */
    private fun choose(write: () -> Boolean) {
        val dialog = currentDialog ?: return
        if (!isCurrentUser()) return
        if (!write()) {
            Toast.makeText(dialog.context, R.string.alpha_styles_failed, Toast.LENGTH_SHORT).show()
            bind()
        }
    }

    private fun selectedAccent(selection: AlphaThemeSettings.Selection) =
        if (AlphaPalette.isAccentTone(selection.palette, selection.primary)) selection.primary
        else AlphaPalette.defaultPrimaryTone(selection.palette)

    /**
     * A colour at the shape's control corner, inset inside the touch area, with a [surface] on
     * it where it is a background's page. The chosen one is ringed in the text colour, its curve
     * concentric with the swatch's.
     */
    private fun swatch(
        color: Int,
        edge: Int?,
        corner: Float,
        ring: Int?,
        density: Float,
        surface: Int?,
    ): LayerDrawable {
        val face = GradientDrawable().apply {
            setColor(color)
            if (edge != null) setStroke(density.toInt().coerceAtLeast(1), edge)
            cornerRadius = corner
        }
        val outline = GradientDrawable().apply {
            setColor(Color.TRANSPARENT)
            setStroke((RING_DP * density).toInt(), ring ?: Color.TRANSPARENT)
            cornerRadius = corner + (FACE_INSET_DP - RING_INSET_DP - RING_DP / 2) * density
        }
        val layers = mutableListOf<GradientDrawable>(outline, face)
        if (surface != null) {
            layers += GradientDrawable().apply {
                setColor(surface)
                cornerRadius = (corner - SURFACE_INSET_DP * density).coerceAtLeast(2 * density)
            }
        }
        return LayerDrawable(layers.toTypedArray()).apply {
            val ringInset = (RING_INSET_DP * density).toInt()
            val faceInset = (FACE_INSET_DP * density).toInt()
            val surfaceInset = ((FACE_INSET_DP + SURFACE_INSET_DP) * density).toInt()
            setLayerInset(0, ringInset, ringInset, ringInset, ringInset)
            setLayerInset(1, faceInset, faceInset, faceInset, faceInset)
            if (surface != null) {
                setLayerInset(2, surfaceInset, surfaceInset, surfaceInset, surfaceInset)
            }
        }
    }

    private companion object {
        val BACKGROUND_NAMES =
            intArrayOf(
                R.string.alpha_styles_background_black_soft,
                R.string.alpha_styles_background_black_tinted,
                R.string.alpha_styles_background_dark_soft,
                R.string.alpha_styles_background_dark_tinted,
                R.string.alpha_styles_background_soft_dark,
                R.string.alpha_styles_background_tinted,
            )
        const val INTERACTION_JANK_TAG = "alpha_styles"
        const val SWATCH_DP = 52f
        /** Swatches in a row: the three accents, and each row of backgrounds. */
        const val COLUMNS = 3
        /** How far a background's surface sits inside its page. */
        const val SURFACE_INSET_DP = 8f
        const val SWATCH_GAP_DP = 8f
        const val FACE_INSET_DP = 6f
        const val RING_INSET_DP = 1f
        const val RING_DP = 2f
    }
}

internal fun visibleAlphaStyle(style: String?): String =
    when (style) {
        null -> AlphaThemeSettings.STYLE_STOCK
        AlphaThemeSettings.STYLE_ATMOS_SOLID -> AlphaThemeSettings.STYLE_ATMOS
        else -> style
    }
