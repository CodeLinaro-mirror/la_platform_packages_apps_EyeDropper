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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.ui.utils.ReticleDimensions
import com.android.eyedropper.ui.utils.ReticleDirection
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotWithReticleTest {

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
        val dimensions = ReticleDimensions(
            handleHeightPx = 100f,
            handleMarginTopPx = 20f,
            reticleBackgroundHeightPx = 200f,
            reticleRingWidthPx = 10f,
            reticleInnerCircleSizePx = 50f,
            // Dummy values for unused properties
            reticleBackgroundWidthPx = 0f,
            handleMarginBottomPx = 0f,
            handleWidthPx = 0f,
            reticleInnerOutlineStrokeWidthPx = 0f,
            reticleToScreenBorderMinPadding = 0f,
        )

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
        val dimensions = ReticleDimensions(
            handleHeightPx = 100f,
            handleMarginTopPx = 20f,
            reticleBackgroundHeightPx = 200f,
            handleWidthPx = 100f,
            reticleBackgroundWidthPx = 200f,
            // Dummy values for unused properties
            reticleRingWidthPx = 0f,
            reticleInnerCircleSizePx = 0f,
            handleMarginBottomPx = 0f,
            reticleInnerOutlineStrokeWidthPx = 0f,
            reticleToScreenBorderMinPadding = 0f,
        )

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
