/* SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0 */
package com.android.settingslib.spa.widget.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.settingslib.spa.framework.theme.LocalSettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsStyle
import com.android.settingslib.spa.framework.theme.SettingsTheme
import com.android.settingslib.spa.widget.preference.Preference
import com.android.settingslib.spa.widget.preference.PreferenceModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ChannelCategoryTest {
    @get:Rule val rule = createComposeRule()

    @Test
    fun mixedRowsAlignAndRemovingLastIconCollapsesLane() {
        val visible = mutableStateOf(true)
        rule.setContent {
            Theme {
                Category("Group") {
                    Row("Plain")
                    if (visible.value) Row("Icon", hasIcon = true)
                }
            }
        }
        val plain =
            rule
                .onNodeWithText("Plain", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
                .left
        val icon =
            rule
                .onNodeWithText("Icon", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
                .left
        assertEquals(plain, icon, 1f)
        rule.runOnIdle { visible.value = false }
        val collapsed =
            rule
                .onNodeWithText("Plain", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
                .left
        assertTrue("Removing the group's only icon must reclaim its column", collapsed < plain)
    }

    @Test
    fun lazyOffscreenIconReservesLaneBeforeItIsComposed() {
        rule.setContent {
            Theme {
                Box(Modifier.height(200.dp)) {
                    LazyCategory(count = 100, key = { it }, hasIcon = { it == 99 }) {
                        Row("Row $it", hasIcon = it == 99)
                    }
                }
            }
        }
        val mixed =
            rule
                .onNodeWithText("Row 0", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
                .left
        // 16dp page margin + 56dp icon lane + 16dp gap, even though row 99 is offscreen.
        with(rule.density) { assertEquals(88.dp.toPx(), mixed, 1f) }
    }

    @Test
    fun mixedRtlRowsAlignAtTheirLeadingTextEdge() {
        rule.setContent {
            Theme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    Category("Group") {
                        Row("Plain")
                        Row("Icon", hasIcon = true)
                    }
                }
            }
        }
        val plain =
            rule
                .onNodeWithText("Plain", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
                .right
        val icon =
            rule
                .onNodeWithText("Icon", useUnmergedTree = true)
                .fetchSemanticsNode()
                .boundsInRoot
                .right
        assertEquals(plain, icon, 1f)
    }

    @Composable
    private fun Theme(content: @Composable () -> Unit) {
        SettingsTheme {
            CompositionLocalProvider(
                LocalSettingsStyle provides
                    SettingsStyle(
                        channel = true,
                        filament = true,
                        groupFill = Color.White,
                        groupLine = Color.Gray,
                        control = Color.Blue,
                        summary = Color.Black,
                        text = Color.Black,
                    ),
                content = content,
            )
        }
    }

    @Composable
    private fun Row(title: String, hasIcon: Boolean = false) {
        Preference(
            object : PreferenceModel {
                override val title = title
                override val icon: (@Composable () -> Unit)? =
                    if (hasIcon) {
                        { Icon(Icons.Outlined.Settings, null, Modifier.size(24.dp)) }
                    } else null
            }
        )
    }
}
