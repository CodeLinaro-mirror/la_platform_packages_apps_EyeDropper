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
import com.android.eyedropper.ui.utils.getReticleTotalBounds
import com.android.eyedropper.util.InputMode
import com.google.common.truth.Truth
import org.junit.Before
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.mockito.kotlin.mock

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
                null,
                InputMode.TOUCHSCREEN,
                mock(),
                mock()
            ) { false }
            viewModel.setReticleDimensions(TestData.reticleDimensions)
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
        private val mockOnColorSelected: (Int) -> Unit = mock()
        private val mockOnSelectionCanceled: () -> Unit = mock()

        @Before
        fun setUp() {
            viewModel = TouchscreenViewModel(savedStateHandle)
        }

        @Test
        fun updateHoveredColor_validCoordinates_updatesColor() {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            val testColor = Color.RED
            bitmap.setPixel(5, 5, testColor)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            viewModel.updateHoveredColor(5f, 5f)

            Truth.assertThat(viewModel.uiState.value.hoveredColor).isEqualTo(testColor)
        }

        @Test
        fun updateHoveredColor_outOfBoundsCoordinates_doesNotCrash() {
            val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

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
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }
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
        fun setReticleDimensions_withUnspecifiedPosition_doesNotUpdateDirection() {
            viewModel.updateBitmapPointerPosition(Offset(100f, 100f), InputMode.TOUCHSCREEN)
            // Given the view model is freshly created and not initialized
            Truth.assertThat(viewModel.bitmapPointerPosition.value)
                .isEqualTo(Offset.Unspecified)
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isEqualTo(ReticleDirection.TOP)

            viewModel.setReticleDimensions(TestData.reticleDimensions)

            // The reticle direction is NOT updated because the position is unspecified
            Truth.assertThat(viewModel.uiState.value.reticleDirection)
                .isEqualTo(ReticleDirection.TOP)
        }

        @Test
        fun initialize_withCursorPosition_setsPositionToCursor() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            val cursorPosition = Offset(50f, 50f)

            viewModel.initialize(
                bitmap,
                cursorPosition,
                InputMode.POINTER,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { true }

            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
            Truth.assertThat(viewModel.bitmapPointerPosition.value).isEqualTo(cursorPosition)
        }

        @Test
        fun initialize_withoutCursorPosition_setsPositionToCenter() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)

            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
            // Should default to center
            Truth.assertThat(viewModel.bitmapPointerPosition.value)
                .isEqualTo(Offset(50f, 50f))
        }

        @Test
        fun initialize_secondTime_doesNotResetPosition() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            val newPos = Offset(10f, 10f)
            viewModel.updateBitmapPointerPosition(newPos, InputMode.TOUCHSCREEN)

            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            Truth.assertThat(viewModel.bitmapPointerPosition.value).isEqualTo(newPos)
        }

        @Test
        fun updateInputMode_pointer_updatesState() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                Offset(50f, 50f),
                InputMode.POINTER,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { true }

            Truth.assertThat(viewModel.uiState.value.showControls).isFalse()
            Truth.assertThat(viewModel.uiState.value.reticleStyle).isEqualTo(ReticleStyle.Icon)
        }

        @Test
        fun updateInputMode_keyboard_updatesState() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            viewModel.updateInputMode(InputMode.KEYBOARD)

            Truth.assertThat(viewModel.uiState.value.showControls).isTrue()
            Truth.assertThat(viewModel.uiState.value.reticleStyle).isEqualTo(ReticleStyle.Icon)
        }

        @Test
        fun updateInputMode_touchscreen_updatesState() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.POINTER,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            viewModel.updateInputMode(InputMode.TOUCHSCREEN)

            Truth.assertThat(viewModel.uiState.value.showControls).isTrue()
            Truth.assertThat(viewModel.uiState.value.reticleStyle).isEqualTo(ReticleStyle.Handle)
        }

        @Test
        fun updateDragging_touchscreen_hidesControls() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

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
                null,
                InputMode.KEYBOARD,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            Truth.assertThat(viewModel.uiState.value.showControls).isTrue()

            viewModel.updateDragging(true)
            Truth.assertThat(viewModel.uiState.value.showControls).isFalse()
        }

        @Test
        fun updateHasCursor_pointerMode_togglesReticle() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                Offset(50f, 50f),
                InputMode.TOUCHSCREEN, // Start with TOUCHSCREEN to verify transition
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            viewModel.updateHasCursor(false, InputMode.POINTER)
            Truth.assertThat(viewModel.uiState.value.showReticle).isFalse()
            Truth.assertThat(viewModel.uiState.value.inputMode).isEqualTo(InputMode.POINTER)

            viewModel.updateHasCursor(true, InputMode.POINTER)
            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
            Truth.assertThat(viewModel.uiState.value.inputMode).isEqualTo(InputMode.POINTER)
        }

        @Test
        fun updateHasCursor_pointerMode_cursorOnDisplay_showsReticle() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                Offset(50f, 50f),
                InputMode.POINTER,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { true }

            // Verify initial state
            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()

            // Update hasCursor to false, but since isCursorOnDisplay is true,
            //it should still show reticle
            viewModel.updateHasCursor(false, InputMode.POINTER)
            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
        }

        @Test
        fun updateHasCursor_touchscreenMode_reticleAlwaysShown() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            viewModel.updateHasCursor(false, InputMode.TOUCHSCREEN)
            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
            Truth.assertThat(viewModel.uiState.value.inputMode).isEqualTo(InputMode.TOUCHSCREEN)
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
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }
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
        fun updateReticleDirection_considersControlsHeight() {
            val bitmap = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                null,
                InputMode.TOUCHSCREEN,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }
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

        @Test
        fun updateInputMode_pointerHiddenToTouchscreen_showsReticle() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                Offset(50f, 50f),
                InputMode.POINTER,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            // Simulate cursor exit
            viewModel.updateHasCursor(false, InputMode.POINTER)
            Truth.assertThat(viewModel.uiState.value.showReticle).isFalse()

            // Switch to touchscreen
            viewModel.updateInputMode(InputMode.TOUCHSCREEN)

            // Reticle should be shown
            Truth.assertThat(viewModel.uiState.value.showReticle).isTrue()
        }

        @Test
        fun updateInputMode_pointerHidden_remainsHidden() {
            val bitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)
            viewModel.initialize(
                bitmap,
                Offset(50f, 50f),
                InputMode.POINTER,
                mockOnColorSelected,
                mockOnSelectionCanceled
            ) { false }

            // Simulate cursor exit (simulating a move to another screen)
            viewModel.updateHasCursor(false, InputMode.POINTER)
            Truth.assertThat(viewModel.uiState.value.showReticle).isFalse()

            viewModel.updateInputMode(InputMode.POINTER)

            // Reticle should remain hidden because we are still in POINTER mode on another screen
            // and haven't received an Enter event.
            Truth.assertThat(viewModel.uiState.value.showReticle).isFalse()
        }


    }
}
