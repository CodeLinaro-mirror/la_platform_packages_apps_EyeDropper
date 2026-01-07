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
import androidx.compose.ui.geometry.Rect
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.ui.TestData
import com.android.eyedropper.ui.touchscreen.ReticleStyle
import com.google.common.truth.Truth.assertThat
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Enclosed::class)
class ScreenshotWithReticleConfigTest {

    @RunWith(Parameterized::class)
    class ReticleDirectionTest(private val data: TestParams) {
        data class TestParams(
            val reticleDirection: ReticleDirection,
            val expectedAngle: Float,
            val expectedAngleInRadians: Double
        )

        @Test
        fun testReticleDirection_toAngle() {
            assertThat(data.reticleDirection.toAngle()).isEqualTo(data.expectedAngle)
        }

        @Test
        fun testReticleDirection_toAngleInRadians() {
            assertThat(data.reticleDirection.toAngleInRadians())
                .isWithin(0.0001)
                .of(data.expectedAngleInRadians)
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): List<TestParams> {
                return listOf(
                    TestParams(ReticleDirection.TOP, -90f, -1.5708),
                    TestParams(ReticleDirection.TOP_RIGHT, -45f, -0.7854),
                    TestParams(ReticleDirection.RIGHT, 0f, 0.0),
                    TestParams(ReticleDirection.BOTTOM_RIGHT, 45f, 0.7854),
                    TestParams(ReticleDirection.BOTTOM, 90f, 1.5708),
                    TestParams(ReticleDirection.BOTTOM_LEFT, 135f, 2.3562),
                    TestParams(ReticleDirection.LEFT, -180f, -3.1416),
                    TestParams(ReticleDirection.TOP_LEFT, -135f, -2.3562)
                )
            }
        }
    }

    @RunWith(Parameterized::class)
    class GetReticleTotalBoundsTest(private val data: TestParams) {
        data class TestParams(
            val direction: ReticleDirection,
            val center: Offset,
            val expectedBounds: Rect
        )

        private val dimensions = TestData.reticleDimensions
        private val tolerance = 0.01f

        @Test
        fun testGetReticleTotalBounds() {
            val bounds = getReticleTotalBounds(data.center, dimensions, data.direction)
            assertThat(bounds.left).isWithin(tolerance).of(data.expectedBounds.left)
            assertThat(bounds.top).isWithin(tolerance).of(data.expectedBounds.top)
            assertThat(bounds.right).isWithin(tolerance).of(data.expectedBounds.right)
            assertThat(bounds.bottom).isWithin(tolerance).of(data.expectedBounds.bottom)
        }

        companion object {
            private val center = Offset(500f, 500f)

            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): List<TestParams> {
                return listOf(
                    TestParams(ReticleDirection.TOP, center, Rect(400f, 230f, 600f, 550f)),
                    TestParams(
                        ReticleDirection.TOP_RIGHT,
                        center,
                        Rect(450f, 279.79f, 720.21f, 550f)
                    ),
                    TestParams(ReticleDirection.RIGHT, center, Rect(450f, 400f, 770f, 600f)),
                    TestParams(
                        ReticleDirection.BOTTOM_RIGHT,
                        center,
                        Rect(450f, 450f, 720.21f, 720.21f)
                    ),
                    TestParams(ReticleDirection.BOTTOM, center, Rect(400f, 450f, 600f, 770f)),
                    TestParams(
                        ReticleDirection.BOTTOM_LEFT,
                        center,
                        Rect(279.79f, 450f, 550f, 720.21f)
                    ),
                    TestParams(ReticleDirection.LEFT, center, Rect(230f, 400f, 550f, 600f)),
                    TestParams(
                        ReticleDirection.TOP_LEFT,
                        center,
                        Rect(279.79f, 279.79f, 550f, 550f)
                    ),
                    TestParams(
                        ReticleDirection.TOP,
                        Offset(0f, 0f),
                        Rect(-100f, -270f, 100f, 50f)
                    )
                )
            }
        }
    }

    @RunWith(Parameterized::class)
    class CalculateShortestAngleDifferenceTest(private val data: TestParams) {
        data class TestParams(
            val currentAngle: Float,
            val targetAngle: Float,
            val expectedDifference: Float
        )

        @Test
        fun testCalculateShortestAngleDifference() {
            val difference = calculateShortestAngleDifference(data.currentAngle, data.targetAngle)
            assertThat(difference).isWithin(0.01f).of(data.expectedDifference)
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "from {0} to {1}")
            fun data(): List<TestParams> {
                return listOf(
                    // Positive rotation
                    TestParams(0f, 90f, 90f),
                    // Negative rotation
                    TestParams(90f, 0f, -90f),
                    // Wrapping around 360
                    TestParams(350f, 10f, 20f),
                    // Wrapping around 0
                    TestParams(10f, 350f, -20f),
                    // No rotation
                    TestParams(45f, 45f, 0f),
                    // 180 degree rotation
                    TestParams(0f, 180f, -180f),
                    TestParams(180f, 0f, -180f)
                )
            }
        }
    }

    @RunWith(AndroidJUnit4::class)
    class GetHandleCenterOffsetTest {
        @Test
        fun getHandleCenterOffset_handleStyle_returnsZero() {
            val style = ReticleStyle.Handle
            val iconSizePx = 50f

            val offset = style.getHandleCenterOffset(iconSizePx)

            assertThat(offset).isEqualTo(Offset.Zero)
        }

        @Test
        fun getHandleCenterOffset_iconStyle_returnsOffset() {
            val style = ReticleStyle.Icon
            val iconSizePx = 50f

            val offset = style.getHandleCenterOffset(iconSizePx)

            // Should be offset by half the icon size in X, and 0 in Y
            assertThat(offset).isEqualTo(Offset(25f, 0f))
        }
    }
}
