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

package com.android.eyedropper.ui.touchscreen

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.IntSize
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.ui.TestData
import com.android.eyedropper.ui.utils.ReticleDirection
import com.google.common.truth.Truth.assertThat
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(AndroidJUnit4::class)
class ScreenshotWithReticleTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val mockSendColorResult = mock<() -> Unit>()
    private val mockSendAbortResult = mock<() -> Unit>()
    private val testBitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
    private val testImageBitmap = testBitmap.asImageBitmap()
    private val imageBitmapStateFlow = MutableStateFlow<ImageBitmap?>(testImageBitmap)
    private val pointerPositionStateFlow = MutableStateFlow(Offset(500f, 500f))
    private val uiStateStateFlow = MutableStateFlow(TouchscreenReticleState())
    private val mockViewModel = mock<TouchscreenViewModel> {
        on { imageBitmap } doReturn imageBitmapStateFlow.asStateFlow()
        on { uiState } doReturn uiStateStateFlow.asStateFlow()
        on { bitmapPointerPosition } doReturn pointerPositionStateFlow.asStateFlow()
        on { sendColorResult } doReturn mockSendColorResult
        on { sendAbortResult } doReturn mockSendAbortResult
    }

    @Before
    fun setup() {
        val mockOnColorSelected = mock<(Int) -> Unit>()
        val mockOnAbort = mock<() -> Unit>()
        mockViewModel.initialize(
            bitmap = testBitmap,
            onColorSelected = mockOnColorSelected,
            onSelectionCanceled = mockOnAbort,
        )
    }

    @Test
    fun screenshotWithReticle_controlBar_selectClicked() {
        composeTestRule.setContent {
            ScreenshotWithReticle(viewModel = mockViewModel)
        }
        composeTestRule.onNodeWithContentDescription("Apply").performClick()
        verify(mockViewModel.sendColorResult)?.invoke()
    }

    @Test
    fun screenshotWithReticle_controlBar_cancelClicked() {
        composeTestRule.setContent {
            ScreenshotWithReticle(viewModel = mockViewModel)
        }
        composeTestRule.onNodeWithContentDescription("Cancel").performClick()
        verify(mockViewModel.sendAbortResult)?.invoke()
    }

    @Test
    fun testCalculateControlsOffset() {
        val dimensions = TestData.reticleDimensions
        val reticleInnerCircleCenter = Offset(500f, 500f)
        val controlsSize = IntSize(100, 40)

        // Scenario 1: Reticle direction is BOTTOM_LEFT (controls should be positioned BELOW)
        val offsetBelow = calculateControlsOffset(
            reticleDirection = ReticleDirection.BOTTOM_LEFT,
            reticleInnerCircleCenter = reticleInnerCircleCenter,
            controlsSize = controlsSize,
            dimensions = dimensions
        )
        val expectedYBelow = reticleInnerCircleCenter.y +
                (dimensions.reticleInnerCircleSizePx / 2) +
                dimensions.controlPanelVerticalOffsetPx
        assertThat(offsetBelow.y).isAtLeast(expectedYBelow.roundToInt())

        // Scenario 2: Reticle direction is TOP (controls should be positioned ABOVE)
        val offsetAbove = calculateControlsOffset(
            reticleDirection = ReticleDirection.TOP,
            reticleInnerCircleCenter = reticleInnerCircleCenter,
            controlsSize = controlsSize,
            dimensions = dimensions
        )
        val expectedYAbove = reticleInnerCircleCenter.y -
                (dimensions.reticleInnerCircleSizePx / 2) -
                controlsSize.height -
                dimensions.controlPanelVerticalOffsetPx
        assertThat(offsetAbove.y).isAtMost(expectedYAbove.roundToInt())
    }

    @Test
    fun testCalculateShortestAngleDifference() {
        // Positive rotation
        assertThat(calculateShortestAngleDifference(0f, 90f)).isWithin(0.01f).of(90f)
        // Negative rotation
        assertThat(calculateShortestAngleDifference(90f, 0f)).isWithin(0.01f).of(-90f)
        // Wrapping around 360
        assertThat(calculateShortestAngleDifference(350f, 10f)).isWithin(0.01f).of(20f)
        // Wrapping around 0
        assertThat(calculateShortestAngleDifference(10f, 350f)).isWithin(0.01f).of(-20f)
        // No rotation
        assertThat(calculateShortestAngleDifference(45f, 45f)).isWithin(0.01f).of(0f)
        // 180 degree rotation
        assertThat(calculateShortestAngleDifference(0f, 180f)).isWithin(0.01f).of(-180f)
        assertThat(calculateShortestAngleDifference(180f, 0f)).isWithin(0.01f).of(-180f)
    }

    @Test
    fun testGetReticleInnerCircleCenter() {
        val dimensions = TestData.reticleDimensions
        val center = Offset(500f, 500f)
        val tolerance = 0.01f

        // Test with 0 degree angle (RIGHT)
        var angle = 0f
        var expectedCenter = Offset(735f, 500f)
        var actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)

        // Test with 45 degree angle (BOTTOM_RIGHT)
        angle = 45f
        expectedCenter = Offset(666.17f, 666.17f)
        actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)

        // Test with 90 degree angle (BOTTOM)
        angle = 90f
        expectedCenter = Offset(500f, 735f)
        actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)

        // Test with 135 degree angle (BOTTOM_LEFT)
        angle = 135f
        expectedCenter = Offset(333.83f, 666.17f)
        actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)

        // Test with -180 degree angle (LEFT)
        angle = -180f
        expectedCenter = Offset(265f, 500f)
        actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)

        // Test with -135 degree angle (TOP_LEFT)
        angle = -135f
        expectedCenter = Offset(333.83f, 333.83f)
        actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)

        // Test with -90 degree angle (TOP)
        angle = -90f
        expectedCenter = Offset(500f, 265f)
        actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)

        // Test with -45 degree angle (TOP_RIGHT)
        angle = -45f
        expectedCenter = Offset(666.17f, 333.83f)
        actualCenter = getReticleInnerCircleCenter(center, dimensions, angle)
        assertThat(actualCenter.x).isWithin(tolerance).of(expectedCenter.x)
        assertThat(actualCenter.y).isWithin(tolerance).of(expectedCenter.y)
    }

    @Test
    fun testGetReticleDirection() {
        val dimensions = TestData.reticleDimensions
        val referenceBounds = Rect(0f, 0f, 1000f, 1000f) // 1000x1000 screen

        // Test corners
        assertThat(getReticleDirection(Offset(100f, 100f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.BOTTOM_RIGHT)
        assertThat(getReticleDirection(Offset(900f, 100f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.BOTTOM_LEFT)
        assertThat(getReticleDirection(Offset(100f, 900f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.TOP_RIGHT)
        assertThat(getReticleDirection(Offset(900f, 900f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.TOP_LEFT)

        // Test sides
        assertThat(getReticleDirection(Offset(500f, 100f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.BOTTOM_LEFT)
        assertThat(getReticleDirection(Offset(100f, 500f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.TOP_RIGHT)
        assertThat(getReticleDirection(Offset(900f, 500f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.TOP_LEFT)
        assertThat(getReticleDirection(Offset(500f, 900f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.TOP)

        // Test center
        assertThat(getReticleDirection(Offset(500f, 500f), referenceBounds, dimensions))
            .isEqualTo(ReticleDirection.TOP)
    }
}
