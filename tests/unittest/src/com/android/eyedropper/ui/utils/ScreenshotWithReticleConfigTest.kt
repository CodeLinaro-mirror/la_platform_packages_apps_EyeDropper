/*
 * Copyright (C) 2023 The Android Open Source Project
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

import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ScreenshotWithReticleConfigTest {

    @Test
    fun reticleDirection_toAngle() {
        assertThat(ReticleDirection.TOP.toAngle()).isEqualTo(-90f)
        assertThat(ReticleDirection.TOP_RIGHT.toAngle()).isEqualTo(-45f)
        assertThat(ReticleDirection.RIGHT.toAngle()).isEqualTo(0f)
        assertThat(ReticleDirection.BOTTOM_RIGHT.toAngle()).isEqualTo(45f)
        assertThat(ReticleDirection.BOTTOM.toAngle()).isEqualTo(90f)
        assertThat(ReticleDirection.BOTTOM_LEFT.toAngle()).isEqualTo(135f)
        assertThat(ReticleDirection.LEFT.toAngle()).isEqualTo(-180f)
        assertThat(ReticleDirection.TOP_LEFT.toAngle()).isEqualTo(-135f)
    }

    @Test
    fun reticleDirection_toAngleInRadians() {
        val tolerance = 0.0001
        assertThat(ReticleDirection.TOP.toAngleInRadians()).isWithin(tolerance).of(-1.5708)
        assertThat(ReticleDirection.TOP_RIGHT.toAngleInRadians()).isWithin(tolerance).of(-0.7854)
        assertThat(ReticleDirection.RIGHT.toAngleInRadians()).isWithin(tolerance).of(0.0)
        assertThat(ReticleDirection.BOTTOM_RIGHT.toAngleInRadians()).isWithin(tolerance).of(0.7854)
        assertThat(ReticleDirection.BOTTOM.toAngleInRadians()).isWithin(tolerance).of(1.5708)
        assertThat(ReticleDirection.BOTTOM_LEFT.toAngleInRadians()).isWithin(tolerance).of(2.3562)
        assertThat(ReticleDirection.LEFT.toAngleInRadians()).isWithin(tolerance).of(-3.1416)
        assertThat(ReticleDirection.TOP_LEFT.toAngleInRadians()).isWithin(tolerance).of(-2.3562)
    }

    @Test
    fun testGetReticleTotalBounds() {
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

        val center = Offset(500f, 500f)
        val tolerance = 0.01f

        var direction = ReticleDirection.TOP
        var bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(400f)
        assertThat(bounds.top).isWithin(tolerance).of(230f)
        assertThat(bounds.right).isWithin(tolerance).of(600f)
        assertThat(bounds.bottom).isWithin(tolerance).of(550f)

        direction = ReticleDirection.TOP_RIGHT
        bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(450f)
        assertThat(bounds.top).isWithin(tolerance).of(279.79f)
        assertThat(bounds.right).isWithin(tolerance).of(720.21f)
        assertThat(bounds.bottom).isWithin(tolerance).of(550f)

        direction = ReticleDirection.RIGHT
        bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(450f)
        assertThat(bounds.top).isWithin(tolerance).of(400f)
        assertThat(bounds.right).isWithin(tolerance).of(770f)
        assertThat(bounds.bottom).isWithin(tolerance).of(600f)

        direction = ReticleDirection.BOTTOM_RIGHT
        bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(450f)
        assertThat(bounds.top).isWithin(tolerance).of(450f)
        assertThat(bounds.right).isWithin(tolerance).of(720.21f)
        assertThat(bounds.bottom).isWithin(tolerance).of(720.21f)

        direction = ReticleDirection.BOTTOM
        bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(400f)
        assertThat(bounds.top).isWithin(tolerance).of(450f)
        assertThat(bounds.right).isWithin(tolerance).of(600f)
        assertThat(bounds.bottom).isWithin(tolerance).of(770f)

        direction = ReticleDirection.BOTTOM_LEFT
        bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(279.79f)
        assertThat(bounds.top).isWithin(tolerance).of(450f)
        assertThat(bounds.right).isWithin(tolerance).of(550f)
        assertThat(bounds.bottom).isWithin(tolerance).of(720.21f)

        direction = ReticleDirection.LEFT
        bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(230f)
        assertThat(bounds.top).isWithin(tolerance).of(400f)
        assertThat(bounds.right).isWithin(tolerance).of(550f)
        assertThat(bounds.bottom).isWithin(tolerance).of(600f)

        direction = ReticleDirection.TOP_LEFT
        bounds = getReticleTotalBounds(center, dimensions, direction)
        assertThat(bounds.left).isWithin(tolerance).of(279.79f)
        assertThat(bounds.top).isWithin(tolerance).of(279.79f)
        assertThat(bounds.right).isWithin(tolerance).of(550f)
        assertThat(bounds.bottom).isWithin(tolerance).of(550f)
    }
}
