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
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.SavedStateHandle
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.ui.TestData
import com.android.eyedropper.ui.utils.ReticleDirection
import com.android.eyedropper.ui.utils.ReticleDirectionButton
import com.android.eyedropper.ui.utils.ReticleDirectionButton.DOWN
import com.android.eyedropper.ui.utils.ReticleDirectionButton.LEFT
import com.android.eyedropper.ui.utils.ReticleDirectionButton.RIGHT
import com.android.eyedropper.ui.utils.ReticleDirectionButton.UP
import com.android.eyedropper.ui.utils.getReticleTotalBounds
import com.android.eyedropper.util.InputMode
import com.google.common.truth.Truth
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

@RunWith(Enclosed::class)
class TouchscreenViewModelTest {

    @RunWith(Parameterized::class)
    class GetReticleDirectionTest(private val data: TestParams) {
        data class TestParams(
            val position: Offset,
            val expectedDirection: ReticleDirection
        )

        private lateinit var viewModel: TouchscreenViewModel

        @Before
        fun setUp() {
            viewModel = TouchscreenViewModel(SavedStateHandle())
            val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mock(),
                mock(),
                mock(),
                mock(),
                mock()
            )
            viewModel.setReticleDimensions(TestData.reticleDimensions)
            viewModel.activate(Offset(500f, 500f), InputMode.TOUCHSCREEN)
        }

        @Test
        fun testGetReticleDirection() {
            viewModel.updateReticleDirection(data.position)
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isEqualTo(data.expectedDirection)
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): List<TestParams> {
                return listOf(
                    TestParams(Offset(100f, 100f), ReticleDirection.BOTTOM_RIGHT),
                    TestParams(Offset(900f, 100f), ReticleDirection.BOTTOM_LEFT),
                    TestParams(Offset(100f, 900f), ReticleDirection.TOP_RIGHT),
                    TestParams(Offset(900f, 900f), ReticleDirection.TOP_LEFT),
                    TestParams(Offset(500f, 100f), ReticleDirection.BOTTOM_LEFT),
                    TestParams(Offset(100f, 500f), ReticleDirection.TOP_RIGHT),
                    TestParams(Offset(900f, 500f), ReticleDirection.TOP_LEFT),
                    TestParams(Offset(500f, 900f), ReticleDirection.TOP),
                    TestParams(Offset(500f, 500f), ReticleDirection.TOP)
                )
            }
        }
    }

    @RunWith(AndroidJUnit4::class)
    class OtherTests {
        private lateinit var viewModel: TouchscreenViewModel
        private val savedStateHandle = SavedStateHandle()
        private val mockOnInputModeChange = mock<(InputMode) -> Unit>()
        private val mockOnHasCursorChange = mock<(Boolean, Offset) -> Unit>()
        private val mockOnBoundaryHit = mock<(ReticleDirectionButton) -> Unit>()
        private val mockOnColorSelected: (Int) -> Unit = mock()
        private val mockOnSelectionCanceled: () -> Unit = mock()

        @Before
        fun setUp() {
            viewModel = TouchscreenViewModel(savedStateHandle)
        }

        @Test
        fun testReticleHiddenByDefault() {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )

            Truth.assertThat(viewModel.uiState.value.showReticle).isFalse()
        }

        @Test
        fun testActivate_showReticle() {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(3f, 3f), InputMode.TOUCHSCREEN)

            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
        }

        @Test
        fun testDeactivate_hideReticle() {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(3f, 3f), InputMode.TOUCHSCREEN)
            viewModel.deactivate()

            Truth.assertThat(viewModel.uiState.value.showReticle).isFalse()
        }

        @Test
        fun updateHoveredColor_validCoordinates_updatesColor() {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            val testColor = Color.RED
            bitmap.setPixel(5, 5, testColor)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(5f, 5f), InputMode.TOUCHSCREEN)

            viewModel.updateHoveredColor(5f, 5f)

            Truth.assertThat(viewModel.uiState.value.hoveredColor).isEqualTo(testColor)
        }

        @Test
        fun updateHoveredColor_outOfBoundsCoordinates_doesNotCrash() {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(5f, 5f), InputMode.TOUCHSCREEN)

            // These coordinates are out of bounds
            viewModel.updateHoveredColor(15f, 15f)

            // If we reach here, the test has passed because no crash occurred.
            // We can also assert that the color is the default color.
            Truth.assertThat(viewModel.uiState.value.hoveredColor).isEqualTo(Color.WHITE)
        }

        @Test
        fun setReticleDimensions_initializesAndEnablesDirectionUpdates() {
            val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(500f, 500f), InputMode.TOUCHSCREEN)

            // Given the pointer is moved to a corner BEFORE dimensions are set
            viewModel.updateBitmapPointerPosition(Offset(100f, 100f), InputMode.TOUCHSCREEN)

            // The direction is NOT updated because dimensions are null
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isEqualTo(ReticleDirection.TOP)

            // When setReticleDimensions is called
            viewModel.setReticleDimensions(TestData.reticleDimensions)

            // Then the reticle direction is immediately updated with the current position
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isEqualTo(ReticleDirection.BOTTOM_RIGHT)

            // When the pointer is moved to another corner
            viewModel.updateBitmapPointerPosition(Offset(900f, 100f), InputMode.TOUCHSCREEN)

            // Then the reticle direction is updated again
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isEqualTo(ReticleDirection.BOTTOM_LEFT)
        }

        @Test
        fun activate_setPositionAndInputMode_pointer() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)

            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(40f, 40f), InputMode.POINTER)

            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
            Truth.assertThat(viewModel.bitmapPointerPosition.value)
                .isEqualTo(Offset(40f, 40f))
            Truth.assertThat(viewModel.uiState.value.inputMode).isEqualTo(InputMode.POINTER)
        }

        @Test
        fun activate_setPositionAndInputMode_touchscreen() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)

            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(30f, 30f), InputMode.TOUCHSCREEN)

            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
            Truth.assertThat(viewModel.bitmapPointerPosition.value)
                .isEqualTo(Offset(30f, 30f))
            Truth.assertThat(viewModel.uiState.value.inputMode).isEqualTo(InputMode.TOUCHSCREEN)
        }

        @Test
        fun updateInputMode_pointer_updatesState() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.POINTER)

            Truth.assertThat(viewModel.uiState.value.showControls).isFalse()
            Truth.assertThat(viewModel.uiState.value.reticleStyle).isEqualTo(ReticleStyle.Icon)
        }

        @Test
        fun updateInputMode_keyboard_updatesState() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.TOUCHSCREEN)

            viewModel.updateInputMode(InputMode.KEYBOARD)

            Truth.assertThat(viewModel.uiState.value.showControls).isTrue()
            Truth.assertThat(viewModel.uiState.value.reticleStyle).isEqualTo(ReticleStyle.Icon)
            verify(mockOnInputModeChange).invoke(InputMode.KEYBOARD)
        }

        @Test
        fun updateInputMode_touchscreen_updatesState() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.POINTER)

            viewModel.updateInputMode(InputMode.TOUCHSCREEN)

            Truth.assertThat(viewModel.uiState.value.showControls).isTrue()
            Truth.assertThat(viewModel.uiState.value.reticleStyle).isEqualTo(ReticleStyle.Handle)
            verify(mockOnInputModeChange).invoke(InputMode.TOUCHSCREEN)
        }

        @Test
        fun updateDragging_touchscreen_hidesControls() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.TOUCHSCREEN)

            viewModel.updateDragging(true)
            Truth.assertThat(viewModel.uiState.value.showControls).isFalse()

            viewModel.updateDragging(false)
            Truth.assertThat(viewModel.uiState.value.showControls).isTrue()
        }

        @Test
        fun updateDragging_keyboard_hideControls() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.KEYBOARD)

            Truth.assertThat(viewModel.uiState.value.showControls).isTrue()

            viewModel.updateDragging(true)
            Truth.assertThat(viewModel.uiState.value.showControls).isFalse()
        }

        @Test
        fun updateHasCursor_updateCallback() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.TOUCHSCREEN)

            val newPos = Offset(30f, 30f)
            viewModel.updateHasCursor(false, InputMode.POINTER, newPos)
            verify(mockOnHasCursorChange).invoke(false, newPos)

            val newPos2 = Offset(40f, 40f)
            viewModel.updateHasCursor(true, InputMode.POINTER, newPos2)
            verify(mockOnHasCursorChange).invoke(true, newPos2)
        }

        @Test
        fun updateBitmapPointerPosition_updatesAllState() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            val testColor = Color.BLUE
            val x = 20
            val y = 20
            bitmap.setPixel(x, y, testColor)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.TOUCHSCREEN)
            viewModel.setReticleDimensions(TestData.reticleDimensions)

            val newPos = Offset(x.toFloat(), y.toFloat())
            viewModel.updateBitmapPointerPosition(newPos, InputMode.KEYBOARD)

            Truth.assertThat(viewModel.bitmapPointerPosition.value).isEqualTo(newPos)
            Truth.assertThat(viewModel.uiState.value.hoveredColor).isEqualTo(testColor)
            // Direction should update (assuming 20,20 is top left area)
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isNotEqualTo(ReticleDirection.TOP)
            // Input mode update check
            Truth.assertThat(viewModel.uiState.value.reticleStyle).isEqualTo(ReticleStyle.Icon)
        }

        @Test
        fun updateBitmapPointerPosition_triggersBoundaryHit() {
            val width = 100
            val height = 100
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(50f, 50f), InputMode.TOUCHSCREEN)

            // Move left out of bounds
            viewModel.updateBitmapPointerPosition(Offset(-1f, 50f), InputMode.KEYBOARD)
            verify(mockOnBoundaryHit).invoke(LEFT)

            // Move right out of bounds
            viewModel.updateBitmapPointerPosition(Offset(width.toFloat(), 50f), InputMode.KEYBOARD)
            verify(mockOnBoundaryHit).invoke(RIGHT)

            // Move up out of bounds
            viewModel.updateBitmapPointerPosition(Offset(50f, -1f), InputMode.KEYBOARD)
            verify(mockOnBoundaryHit).invoke(UP)

            // Move down out of bounds
            viewModel.updateBitmapPointerPosition(Offset(50f, height.toFloat()), InputMode.KEYBOARD)
            verify(mockOnBoundaryHit).invoke(DOWN)
        }

        @Test
        fun updateReticleDirection_considersControlsHeight() {
            val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                mockOnInputModeChange,
                mockOnHasCursorChange,
                mockOnBoundaryHit,
                mockOnColorSelected,
                mockOnSelectionCanceled
            )
            viewModel.activate(Offset(500f, 500f), InputMode.TOUCHSCREEN)
            viewModel.setReticleDimensions(TestData.reticleDimensions)

            // Calculate the height of the reticle itself
            val verticalBounds = getReticleTotalBounds(
                Offset.Zero,
                TestData.reticleDimensions,
                ReticleDirection.TOP
            )
            val reticleHeight = verticalBounds.height

            // Position just below the reticle height (would be safe if controls weren't considered)
            // But with controls, this should trigger a rotation.
            val testY = reticleHeight + 10f

            // Ensure our test point is actually within the controls trigger zone
            // Trigger = reticleHeight + controlsHeight + offset
            // 10f should be < controlsHeight (which is 100f in TestData)
            val controlsHeight = TestData.reticleDimensions.controlsHeightPx
            Truth.assertThat(testY).isLessThan(reticleHeight + controlsHeight)

            // Place it in the horizontal center to avoid left/right triggers
            val testX = 500f

            viewModel.updateReticleDirection(Offset(testX, testY))

            // It should rotate away from TOP because of the controls
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isEqualTo(ReticleDirection.BOTTOM_LEFT)
        }
    }
}
