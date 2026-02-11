/*
 * Copyright (C) 2026 The Android Open Source Project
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

package com.android.eyedropper.ui.utils

import android.graphics.Bitmap
import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.hardware.display.DisplayTopology
import android.util.DisplayMetrics
import android.util.SparseArray
import android.view.Display
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.DisplayComponents
import com.android.eyedropper.ui.touchscreen.TouchscreenViewModel
import com.android.eyedropper.ui.utils.ReticleDirectionButton.LEFT
import com.android.eyedropper.ui.utils.ReticleDirectionButton.RIGHT
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DisplayTopologyHelperTest {

    @get:Rule val hiltRule = HiltAndroidRule(this)

    private val mockDisplayManager = mock<DisplayManager>()
    private val mockDisplayTopology = mock<DisplayTopology>()
    private lateinit var helper: DisplayTopologyHelper

    private val display1 = createMockDisplay(1, 1f)
    private val display2 = createMockDisplay(2, 1f)

    private val componentMap = mapOf(
        1 to createDisplayComponent(),
        2 to createDisplayComponent()
    )

    @Before
    fun setup() {
        hiltRule.inject()
        helper = DisplayTopologyHelper(mockDisplayManager)

        whenever(mockDisplayManager.getDisplay(1)).thenReturn(display1)
        whenever(mockDisplayManager.getDisplay(2)).thenReturn(display2)
    }

    @Test
    fun findAdjacentDisplay_topologyNull_returnsUnavailable() {
        whenever(mockDisplayManager.displayTopology).thenReturn(null)
        val result = helper.findAdjacentDisplay(1, RIGHT, Offset.Zero, componentMap)
        assertThat(result).isEqualTo(TopologyResult.Unavailable)
    }

    @Test
    fun findAdjacentDisplay_validTopology_findsRightNeighbor() {
        whenever(mockDisplayManager.displayTopology).thenReturn(mockDisplayTopology)
        val bounds = SparseArray<RectF>()
        bounds.put(1, RectF(0f, 0f, 100f, 100f))
        bounds.put(2, RectF(100f, 0f, 200f, 100f))
        whenever(mockDisplayTopology.absoluteBounds).thenReturn(bounds)

        // Cursor at right edge of Display 1
        val result = helper.findAdjacentDisplay(1, RIGHT, Offset(99f, 50f), componentMap)

        assertThat(result).isInstanceOf(TopologyResult.Found::class.java)
        val found = result as TopologyResult.Found
        assertThat(found.displayId).isEqualTo(2)
        // Should enter at x=0
        assertThat(found.position.x).isEqualTo(0f)
        // Y should be preserved (density is 1f)
        assertThat(found.position.y).isEqualTo(50f)
    }

    @Test
    fun findAdjacentDisplay_validTopology_hitWall() {
        whenever(mockDisplayManager.displayTopology).thenReturn(mockDisplayTopology)
        val bounds = SparseArray<RectF>()
        bounds.put(1, RectF(0f, 0f, 100f, 100f))
        // Display 2 is to the right, but we look LEFT
        bounds.put(2, RectF(100f, 0f, 200f, 100f))
        whenever(mockDisplayTopology.absoluteBounds).thenReturn(bounds)

        val result = helper.findAdjacentDisplay(1, LEFT, Offset(0f, 50f), componentMap)

        assertThat(result).isEqualTo(TopologyResult.WallHit)
    }

    private fun createMockDisplay(id: Int, density: Float): Display {
        val display = mock<Display>()
        val metrics = DisplayMetrics()
        metrics.density = density
        whenever(display.getRealMetrics(any())).thenAnswer {
            val arg = it.arguments[0] as DisplayMetrics
            arg.density = density
            null
        }
        return display
    }

    private fun createDisplayComponent(): DisplayComponents {
        val viewModel = mock<TouchscreenViewModel>()
        val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
        whenever(viewModel.androidBitmap).thenReturn(bitmap)
        return DisplayComponents(mock(), mock(), viewModel)
    }
}
