/*
 * SPDX-FileCopyrightText: 2026 AlphaDroid
 * SPDX-License-Identifier: Apache-2.0
 */

package com.android.systemui.qs.layout

import com.android.systemui.kosmos.Kosmos
import kotlinx.coroutines.flow.MutableStateFlow
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`

/** For AOSP's grid: Default with nothing saved, so its sizes are the resources'. */
val Kosmos.qsLayoutRepositoryForGrid by
    Kosmos.Fixture {
        mock(QsLayoutRepository::class.java).also {
            `when`(it.defaultGrid).thenReturn(MutableStateFlow<QsPresentation?>(null))
        }
    }
