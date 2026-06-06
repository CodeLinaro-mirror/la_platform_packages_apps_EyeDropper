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
import android.view.PointerIcon
import android.view.View
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertTouchHeightIsEqualTo
import androidx.compose.ui.test.assertTouchWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.android.eyedropper.R
import com.android.eyedropper.anyOffset
import com.android.eyedropper.ui.TestData
import com.android.eyedropper.ui.utils.LONG_PRESS_MOVE_PX
import com.android.eyedropper.ui.utils.ReticleDimensions
import com.android.eyedropper.ui.utils.ReticleDirection
import com.android.eyedropper.util.InputMode
import com.google.common.truth.Truth.assertThat
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

@RunWith(Enclosed::class)
class TouchscreenReticleTest {

    @RunWith(AndroidJUnit4::class)
    class RegularTests {
        @get:Rule
        val composeTestRule = createComposeRule()

        private val testDataDimensions = TestData.reticleDimensions
        private val reticleBackgroundWidthPx = testDataDimensions.reticleBackgroundWidthPx

        private val mockSendColorResult = mock<() -> Unit>()
        private val mockSendAbortResult = mock<() -> Unit>()
        private val imageBitmapStateFlow = MutableStateFlow<ImageBitmap?>(
            Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888).asImageBitmap()
        )
        private val pointerPositionStateFlow = MutableStateFlow(Offset(500f, 500f))
        private val uiStateStateFlow =
            MutableStateFlow(TouchscreenReticleState(showReticle = true))
        private val mockViewModel = mock<TouchscreenViewModel> {
            on { imageBitmap } doReturn imageBitmapStateFlow.asStateFlow()
            on { uiState } doReturn uiStateStateFlow.asStateFlow()
            on { bitmapPointerPosition } doReturn pointerPositionStateFlow.asStateFlow()
            on { sendColorResult } doReturn mockSendColorResult
            on { sendAbortResult } doReturn mockSendAbortResult
        }

        @Test
        fun touchscreenReticle_onLaunch_takesFocus() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .assertExists()

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .assertIsFocused()

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .assertIsDisplayed()
        }

        @Test
        fun touchscreenReticle_hasContentDescription() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            val expectedDescription = InstrumentationRegistry.getInstrumentation().targetContext
                .getString(R.string.color_picker_description)

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .assertContentDescriptionEquals(expectedDescription)
        }


        @Test
        fun touchscreenReticle_onClick_callsCallback() {
            // Set inputMode to POINTER to allow click at any spot to send result
            uiStateStateFlow.value =
                TouchscreenReticleState(showReticle = true, inputMode = InputMode.POINTER)

            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performClick()

            verify(mockViewModel.sendColorResult)?.invoke()
        }

        @Test
        fun touchscreenReticle_onEnter_callsCallback() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performKeyInput { pressKey(Key.Enter) }

            verify(mockViewModel.sendColorResult)?.invoke()
        }

        @Test
        fun touchscreenReticle_onEsc_aborts() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performKeyInput { pressKey(Key.Escape) }

            verify(mockViewModel.sendAbortResult)?.invoke()
        }

        @Test
        fun touchscreenReticle_onBack_aborts() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performKeyInput { pressKey(Key.Back) }

            verify(mockViewModel.sendAbortResult)?.invoke()
        }

        @Test
        fun touchscreenReticle_controlBar_selectClicked() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON).performClick()
            verify(mockViewModel.sendColorResult)?.invoke()
        }

        @Test
        fun touchscreenReticle_controlBar_cancelClicked() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANCEL_BUTTON).performClick()
            verify(mockViewModel.sendAbortResult)?.invoke()
        }

        @Test
        fun touchscreenReticle_elements_areFocusable() {
            uiStateStateFlow.value =
                TouchscreenReticleState(showReticle = true, showControls = true)
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            // Verify Control buttons are focusable
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.APPLY_BUTTON
            ).assertHasClickAction()
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.CANCEL_BUTTON
            ).assertHasClickAction()

            // Verify Arrow buttons are focusable
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.UP_BUTTON
            ).assertHasClickAction()
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.DOWN_BUTTON
            ).assertHasClickAction()
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.LEFT_BUTTON
            ).assertHasClickAction()
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.RIGHT_BUTTON
            ).assertHasClickAction()
        }

        @Test
        fun touchscreenReticle_arrowButtonsOverlay_displayed() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.ARROW_BUTTONS_OVERLAY
            ).assertExists()
        }

        @Test
        fun touchscreenReticle_arrowButtons_touchTargets_are48dp() {
            uiStateStateFlow.value =
                TouchscreenReticleState(showReticle = true, showControls = true)
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val expectedSize = 48.dp
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.UP_BUTTON)
                .assertTouchHeightIsEqualTo(expectedSize)
                .assertTouchWidthIsEqualTo(expectedSize)

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.DOWN_BUTTON)
                .assertTouchHeightIsEqualTo(expectedSize)
                .assertTouchWidthIsEqualTo(expectedSize)

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.LEFT_BUTTON)
                .assertTouchHeightIsEqualTo(expectedSize)
                .assertTouchWidthIsEqualTo(expectedSize)

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.RIGHT_BUTTON)
                .assertTouchHeightIsEqualTo(expectedSize)
                .assertTouchWidthIsEqualTo(expectedSize)
        }

        @Test
        fun touchscreenReticle_controlButtons_touchTargets_are48dp() {
            uiStateStateFlow.value =
                TouchscreenReticleState(showReticle = true, showControls = true)
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            val context = InstrumentationRegistry.getInstrumentation().targetContext
            val expectedSize = 48.dp
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON)
                .assertTouchHeightIsEqualTo(expectedSize)
                .assertTouchWidthIsEqualTo(expectedSize)

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANCEL_BUTTON)
                .assertTouchHeightIsEqualTo(expectedSize)
                .assertTouchWidthIsEqualTo(expectedSize)
        }

        @Test
        fun touchscreenReticle_showControlsFalse_hidesButtonsPreservesText() {
            // Set showControls to false
            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true, showControls = false, hoveredColor = 0xFF0000)
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            // Buttons should not exist
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.APPLY_BUTTON
            ).assertDoesNotExist()
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.CANCEL_BUTTON
            ).assertDoesNotExist()

            // Text should still exist (e.g. #FF0000)
            composeTestRule.onNodeWithText("#FF0000").assertExists()
        }

        @Test
        fun touchscreenReticle_showControlsTrue_showsButtonsAndText() {
            // Set showControls to true
            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true,
                showControls = true,
                hoveredColor = 0x00FF00
            )
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            // Buttons should exist
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON).assertExists()
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANCEL_BUTTON).assertExists()

            // Text should exist
            composeTestRule.onNodeWithText("#00FF00").assertExists()
        }

        @Test
        fun touchscreenReticle_showsColorDescription() {
            val hoveredColor = 0xFF554C
            val hexCode = "FF554C"
            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true,
                showControls = true,
                hoveredColor = hoveredColor
            )
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            composeTestRule.onNodeWithContentDescription("Color $hexCode").assertExists()
        }

        @OptIn(ExperimentalTestApi::class)
        @Test
        fun touchscreenReticle_pointerEnterExit_updatesCursorVisibility() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performMouseInput {
                    enter(Offset(100f, 100f))
                }
            composeTestRule.waitForIdle()
            verify(mockViewModel).updateHasCursor(true, InputMode.POINTER, Offset(100f, 100f))

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performMouseInput {
                    exit(Offset(50f, 50f))
                }
            composeTestRule.waitForIdle()
            verify(mockViewModel, never()).updateHasCursor(eq(false), any(), anyOffset())
        }

        @Test
        fun testCalculateControlsOffset_positionedBelow() {
            val dimensions = TestData.reticleDimensions
            val reticleInnerCircleCenter = Offset(500f, 500f)
            val controlsSize = IntSize(100, 40)

            // Reticle direction is BOTTOM_LEFT
            // (controls fit, so they should be centered)
            val offsetBelow = calculateControlsOffset(
                reticleDirection = ReticleDirection.BOTTOM_LEFT,
                reticleInnerCircleCenter = reticleInnerCircleCenter,
                controlsSize = controlsSize,
                dimensions = dimensions
            )
            val expectedYBelow = reticleInnerCircleCenter.y +
                    (dimensions.reticleInnerCircleSizePx / 2) +
                    dimensions.controlPanelVerticalOffsetPx
            val expectedXBelow = reticleInnerCircleCenter.x - controlsSize.width / 2

            assertThat(offsetBelow.y).isAtLeast(expectedYBelow.roundToInt())
            assertThat(offsetBelow.x).isEqualTo(expectedXBelow.roundToInt())
        }

        @Test
        fun testCalculateControlsOffset_positionedAbove() {
            val dimensions = TestData.reticleDimensions
            val reticleInnerCircleCenter = Offset(500f, 500f)
            val controlsSize = IntSize(100, 40)

            // Reticle direction is TOP (controls should be ABOVE and CENTERED)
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
            val expectedXAbove = reticleInnerCircleCenter.x - (controlsSize.width / 2)

            assertThat(offsetAbove.y).isAtMost(expectedYAbove.roundToInt())
            assertThat(offsetAbove.x).isEqualTo(expectedXAbove.roundToInt())
        }

        @Test
        fun testCalculateControlsOffset_positionedLeftAligned_clamped() {
            val dimensions = TestData.reticleDimensions
            val reticleInnerCircleCenter = Offset(500f, 500f)
            // Controls wider than reticle background -> should be clamped to left edge
            val controlsWidth = (reticleBackgroundWidthPx * 1.5).toInt()
            val controlsSize = IntSize(controlsWidth, 40)

            // Reticle direction is TOP_RIGHT (controls should be ABOVE and LEFT aligned)
            val offsetTopRight = calculateControlsOffset(
                reticleDirection = ReticleDirection.TOP_RIGHT,
                reticleInnerCircleCenter = reticleInnerCircleCenter,
                controlsSize = controlsSize,
                dimensions = dimensions
            )
            val expectedXLeftAligned =
                reticleInnerCircleCenter.x - dimensions.reticleBackgroundWidthPx / 2

            assertThat(offsetTopRight.x).isEqualTo(expectedXLeftAligned.roundToInt())
        }

        @Test
        fun testCalculateControlsOffset_positionedRightAligned_clamped() {
            val dimensions = TestData.reticleDimensions
            val reticleInnerCircleCenter = Offset(500f, 500f)
            // Controls wider than reticle background -> should be clamped to right edge
            val controlsWidth = (reticleBackgroundWidthPx * 1.5).toInt()
            val controlsSize = IntSize(controlsWidth, 40)

            // Reticle direction is TOP_LEFT (controls should be ABOVE and RIGHT aligned)
            val offsetTopLeft = calculateControlsOffset(
                reticleDirection = ReticleDirection.TOP_LEFT,
                reticleInnerCircleCenter = reticleInnerCircleCenter,
                controlsSize = controlsSize,
                dimensions = dimensions
            )
            val expectedXRightAligned =
                reticleInnerCircleCenter.x + dimensions.reticleBackgroundWidthPx / 2 -
                controlsSize.width

            assertThat(offsetTopLeft.x).isEqualTo(expectedXRightAligned.roundToInt())
        }

        @Test
        fun testCalculateControlsOffset_positionedLeftAligned_centered() {
            val dimensions = TestData.reticleDimensions
            val reticleInnerCircleCenter = Offset(500f, 500f)
            // Controls narrower than reticle background -> should be centered
            val controlsWidth = (reticleBackgroundWidthPx * 0.5).toInt()
            val controlsSize = IntSize(controlsWidth, 40)

            // Reticle direction is TOP_RIGHT (controls should be  ABOVE and CENTERED)
            val offsetTopRight = calculateControlsOffset(
                reticleDirection = ReticleDirection.TOP_RIGHT,
                reticleInnerCircleCenter = reticleInnerCircleCenter,
                controlsSize = controlsSize,
                dimensions = dimensions
            )
            val expectedXCentered =
                reticleInnerCircleCenter.x - controlsSize.width / 2

            assertThat(offsetTopRight.x).isEqualTo(expectedXCentered.roundToInt())
        }

        @Test
        fun testCalculateControlsOffset_positionedRightAligned_centered() {
            val dimensions = TestData.reticleDimensions
            val reticleInnerCircleCenter = Offset(500f, 500f)
            // Controls narrower than reticle background -> should be centered
            val controlsWidth = (reticleBackgroundWidthPx * 0.5).toInt()
            val controlsSize = IntSize(controlsWidth, 40)

            // Reticle direction is TOP_LEFT (controls should be ABOVE and CENTERED)
            val offsetTopLeft = calculateControlsOffset(
                reticleDirection = ReticleDirection.TOP_LEFT,
                reticleInnerCircleCenter = reticleInnerCircleCenter,
                controlsSize = controlsSize,
                dimensions = dimensions
            )
            val expectedXCentered =
                reticleInnerCircleCenter.x - controlsSize.width / 2

            assertThat(offsetTopLeft.x).isEqualTo(expectedXCentered.roundToInt())
        }

        @Test
        fun animateReticleAngle_respectsDuration() {
            composeTestRule.mainClock.autoAdvance = false
            var reticleDirection by mutableStateOf(ReticleDirection.RIGHT)
            val animatedAngle = Animatable(reticleDirection.toAngle())

            composeTestRule.setContent {
                AnimateReticleAngle(
                    reticleDirection = reticleDirection,
                    animatedAngle = animatedAngle
                )
            }

            // Initial state
            assertThat(animatedAngle.value).isEqualTo(ReticleDirection.RIGHT.toAngle())

            // Change direction to trigger recomposition
            reticleDirection = ReticleDirection.TOP // -90 degrees

            // Advance by 150ms (halfway of 300ms)
            composeTestRule.mainClock.advanceTimeBy(150)
            assertThat(animatedAngle.value).isLessThan(0f)
            assertThat(animatedAngle.value).isGreaterThan(-90f)

            // Advance by remaining 150ms + buffer
            composeTestRule.mainClock.advanceTimeBy(200)
            assertThat(animatedAngle.value).isWithin(0.1f).of(ReticleDirection.TOP.toAngle())
        }

        @Test
        fun touchscreenReticle_controlsAnimation_isAnimated() {
            composeTestRule.mainClock.autoAdvance = false
            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true,
                showControls = true,
                hoveredColor = 0x00FF00
            )

            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            // Initially visible
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON).assertExists()

            // Hide controls
            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true, showControls = false, hoveredColor = 0x00FF00)

            // Advance time slightly (e.g. 50ms) - should still be visible (animating out)
            composeTestRule.mainClock.advanceTimeBy(50)
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON).assertExists()

            // Advance time past animation duration (default is usually 500ms for AnimatedVisibility)
            composeTestRule.mainClock.advanceTimeBy(1000)
            composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.APPLY_BUTTON
            ).assertDoesNotExist()
        }

        @Test
        fun touchscreenReticle_controls_applyIsOnTheRight() {
            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true, showControls = true, hoveredColor = 0x00FF00)
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            val applyBounds = composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON)
                .getUnclippedBoundsInRoot()
            val cancelBounds = composeTestRule.onNodeWithTag(
                TouchscreenReticleTestTags.CANCEL_BUTTON
            )
                .getUnclippedBoundsInRoot()

            assertThat(applyBounds.left).isGreaterThan(cancelBounds.right)
        }

        @Test
        fun touchscreenReticle_mouseHover_updatesPosition() {
            // Set inputMode to POINTER to ensure updateBitmapPointerPosition is relevant
            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true, inputMode = InputMode.POINTER)

            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.waitForIdle()

            val startPosition = Offset(100f, 100f)
            val targetPosition = Offset(200f, 200f)
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performMouseInput {
                    // Explicitly enter first to ensure the subsequent moveTo triggers a Move event
                    // rather than just an Enter event.
                    enter(startPosition)
                    moveTo(targetPosition)
                }
            composeTestRule.waitForIdle()

            verify(mockViewModel).updateBitmapPointerPosition(targetPosition, InputMode.POINTER)
        }

        @Test
        fun touchscreenReticle_touchInput_updatesCursorVisibility() {
            // Verify that Touch inputs (which are not InputMode.POINTER) do trigger
            // cursor visibility updates in the pointerInput block.
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performTouchInput {
                    down(Offset(200f, 200f))
                    moveBy(Offset(10f, 10f))
                    up()
                }
            composeTestRule.waitForIdle()

            // updateHasCursor is called by Enter/Exit events in the same block as the getInputMode
            // check. Touch down triggers an Enter event with SOURCE_TOUCHSCREEN.
            verify(mockViewModel).updateHasCursor(true, InputMode.TOUCHSCREEN, Offset(200f, 200f))
        }

        @Test
        fun touchscreenReticle_pointerMove_setsTransparentIcon() {
            var capturedView: View? = null
            composeTestRule.setContent {
                capturedView = LocalView.current
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.waitForIdle()

            // Trigger mouse move
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performMouseInput {
                    enter(Offset(100f, 100f))
                    moveTo(Offset(200f, 200f))
                }
            composeTestRule.waitForIdle()

            val expectedIcon = PointerIcon.getSystemIcon(
                capturedView!!.context,
                PointerIcon.TYPE_NULL
            )
            assertThat(capturedView!!.pointerIcon).isEqualTo(expectedIcon)
        }

        @Test
        fun touchscreenReticle_fractionalCoordinates_alignsWithRoundingLogic() {
            // 1. Setup Bitmap with distinct colors at indices 9 and 10
            val bitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
            bitmap.eraseColor(android.graphics.Color.BLACK)
            val colorAt9 = android.graphics.Color.RED
            val colorAt10 = android.graphics.Color.BLUE
            // Set row 10
            bitmap.setPixel(9, 10, colorAt9)
            bitmap.setPixel(10, 10, colorAt10)

            imageBitmapStateFlow.value = bitmap.asImageBitmap()

            // 2. Set Pointer Position to 9.6f
            // Logic: 9.6f rounds to 10. The selection logic picks pixel number 10 (BLUE).
            // The display logic should also center pixel number 10.
            val pointerX = 9.6f
            val pointerY = 10.0f
            pointerPositionStateFlow.value = Offset(pointerX, pointerY)

            // 3. Force Reticle Direction to BOTTOM_RIGHT so it doesn't clip off top-left
            uiStateStateFlow.value = TouchscreenReticleState(
                inputMode = InputMode.TOUCHSCREEN,
                showReticle = true,
                reticleDirection = ReticleDirection.BOTTOM_RIGHT
            )

            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }
            composeTestRule.waitForIdle()

            // 4. Capture dimensions passed to ViewModel
            val captor = argumentCaptor<ReticleDimensions>()
            // It might be called multiple times due to recomposition
            verify(mockViewModel, atLeastOnce()).setReticleDimensions(captor.capture())
            val dimensions = captor.lastValue

            // 5. Calculate expected center position on screen
            val handleCenter = Offset(pointerX, pointerY)
            val reticleCenter = getReticleInnerCircleCenter(
                handleCenter,
                dimensions,
                ReticleDirection.BOTTOM_RIGHT.toAngle()
            )

            // 6. Capture screenshot and verify color
            val nodeBitmap = composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .captureToImage()
                .asAndroidBitmap()

            // Check the exact center pixel
            val capturedColor = nodeBitmap.getPixel(
                reticleCenter.x.roundToInt(),
                reticleCenter.y.roundToInt()
            )

            assertThat(capturedColor).isEqualTo(colorAt10)
            assertThat(capturedColor).isNotEqualTo(colorAt9)
        }

        @Test
        fun touchscreenReticle_controls_heightGrowsWithFontScale() {
            val hoveredColor = 0x00FF00
            val colorHex = "#%06X".format(hoveredColor)
            val expandedFontScale = 4f

            uiStateStateFlow.value = TouchscreenReticleState(
                showReticle = true, showControls = true, hoveredColor = hoveredColor)

            val fontScale = mutableStateOf(1f)

            composeTestRule.setContent {
                val currentDensity = LocalDensity.current
                CompositionLocalProvider(
                    LocalDensity provides Density(
                        density = currentDensity.density,
                        fontScale = fontScale.value
                    )
                ) {
                    TouchscreenReticle(viewModel = mockViewModel)
                }
            }

            // Measure height with normal font scale
            val normalBounds = composeTestRule.onNodeWithText(colorHex).getUnclippedBoundsInRoot()
            val normalHeight = normalBounds.bottom - normalBounds.top

            // Increase font scale
            fontScale.value = expandedFontScale // Make it large to ensure it exceeds min height
            composeTestRule.waitForIdle()

            // Measure height with large font scale
            val largeBounds = composeTestRule.onNodeWithText(colorHex).getUnclippedBoundsInRoot()
            val largeHeight = largeBounds.bottom - largeBounds.top

            assertThat(largeHeight.value).isGreaterThan(normalHeight.value)
        }

        @Test
        fun colorText_hasLiveRegion() {
            composeTestRule.setContent {
                TouchscreenReticle(viewModel = mockViewModel)
            }

            val matcher = SemanticsMatcher.expectValue(
                SemanticsProperties.LiveRegion,
                LiveRegionMode.Polite
            )
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.HEX_COLOR_TEXT)
                .assert(matcher)
        }

        @Test
        fun touchscreenReticle_rtl_elementsFollowReticle() {
            uiStateStateFlow.value = TouchscreenReticleState(
                showControls = true,
                showReticle = true
            )

            // Start at center to ensure stable ReticleDirection (TOP)
            val startX = 500f
            val startY = 500f
            pointerPositionStateFlow.value = Offset(startX, startY)

            composeTestRule.setContent {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    TouchscreenReticle(viewModel = mockViewModel)
                }
            }
            composeTestRule.waitForIdle()

            // Get initial positions
            val initialUpBtnBounds =
                composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.UP_BUTTON)
                    .getUnclippedBoundsInRoot()
            val initialApplyBtnBounds =
                composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON)
                    .getUnclippedBoundsInRoot()

            // Move reticle by +100, +100
            val deltaPx = 100f
            pointerPositionStateFlow.value = Offset(startX + deltaPx, startY + deltaPx)
            composeTestRule.waitForIdle()

            // Get new positions
            val newUpBtnBounds =
                composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.UP_BUTTON)
                    .getUnclippedBoundsInRoot()
            val newApplyBtnBounds =
                composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.APPLY_BUTTON)
                    .getUnclippedBoundsInRoot()

            // Calculate expected delta in Dp
            val deltaDp = with(composeTestRule.density) { deltaPx.toDp() }
            val tolerance = 1.0.dp

            // Verify movement matches delta.
            assertThat(newUpBtnBounds.left.value).isWithin(tolerance.value)
                .of((initialUpBtnBounds.left + deltaDp).value)
            assertThat(newUpBtnBounds.top.value).isWithin(tolerance.value)
                .of((initialUpBtnBounds.top + deltaDp).value)

            assertThat(newApplyBtnBounds.left.value).isWithin(tolerance.value)
                .of((initialApplyBtnBounds.left + deltaDp).value)
            assertThat(newApplyBtnBounds.top.value).isWithin(tolerance.value)
                .of((initialApplyBtnBounds.top + deltaDp).value)
        }

        @Test
        fun touchscreenReticle_onDispatchKeyEvent_consumed_stopsPropagation() {
            val onDispatchKeyEvent = mock<(android.view.KeyEvent) -> Boolean>()
            doReturn(true).whenever(onDispatchKeyEvent).invoke(any())

            composeTestRule.setContent {
                TouchscreenReticle(
                    viewModel = mockViewModel,
                    onDispatchKeyEvent = onDispatchKeyEvent
                )
            }

            // Perform key input on the canvas (where onPreviewKeyEvent is attached)
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performKeyInput { pressKey(Key.DirectionUp) }

            // Verify onDispatchKeyEvent was called
            verify(onDispatchKeyEvent, atLeastOnce()).invoke(any())

            // Verify propagation stopped (ViewModel NOT updated for local move)
            verify(mockViewModel, never()).updateBitmapPointerPosition(anyOffset(), any())
        }

        @Test
        fun touchscreenReticle_onDispatchKeyEvent_notConsumed_propagates() {
            val onDispatchKeyEvent = mock<(android.view.KeyEvent) -> Boolean>()
            doReturn(false).whenever(onDispatchKeyEvent).invoke(any())

            composeTestRule.setContent {
                TouchscreenReticle(
                    viewModel = mockViewModel,
                    onDispatchKeyEvent = onDispatchKeyEvent
                )
            }

            // Perform key input
            composeTestRule.onNodeWithTag(TouchscreenReticleTestTags.CANVAS)
                .performKeyInput { pressKey(Key.DirectionUp) }

            // Verify onDispatchKeyEvent was called
            verify(onDispatchKeyEvent, atLeastOnce()).invoke(any())

            // Verify propagation continued (ViewModel IS updated for local move)
            verify(mockViewModel).updateBitmapPointerPosition(anyOffset(), any())
        }
    }

    @RunWith(Parameterized::class)
    class ArrowButtonPressTest(private val testParams: TestParams) {
        data class TestParams(
            val direction: String,
            val initialPosition: Offset,
            val expectedTapOffset: Offset,
            val expectedLongPressOffset: Offset
        )

        @get:Rule
        val composeTestRule = createComposeRule()

        private val imageBitmapStateFlow = MutableStateFlow<ImageBitmap?>(
            Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888).asImageBitmap()
        )
        private val pointerPositionStateFlow = MutableStateFlow(Offset(500f, 500f))
        private val uiStateStateFlow =
            MutableStateFlow(TouchscreenReticleState(showReticle = true))
        private val mockViewModel = mock<TouchscreenViewModel> {
            on { imageBitmap } doReturn imageBitmapStateFlow.asStateFlow()
            on { uiState } doReturn uiStateStateFlow.asStateFlow()
            on { bitmapPointerPosition } doReturn pointerPositionStateFlow.asStateFlow()
            on { sendColorResult } doReturn mock<() -> Unit>()
            on { sendAbortResult } doReturn mock<() -> Unit>()
        }

        @Test
        fun arrowButton_tapped_callsUpdateBitmapPointerPosition() {
            pointerPositionStateFlow.value = testParams.initialPosition
            composeTestRule.setContent { TouchscreenReticle(viewModel = mockViewModel) }
            composeTestRule.onNodeWithTag(testParams.direction).performClick()
            verify(mockViewModel).updateBitmapPointerPosition(
                testParams.expectedTapOffset,
                InputMode.TOUCHSCREEN
            )
        }

        @Test
        fun arrowButton_longPressed_callsUpdateBitmapPointerPosition() {
            pointerPositionStateFlow.value = testParams.initialPosition
            composeTestRule.setContent { TouchscreenReticle(viewModel = mockViewModel) }
            composeTestRule.onNodeWithTag(testParams.direction)
                .performTouchInput { longClick() }
            verify(mockViewModel).updateBitmapPointerPosition(
                testParams.expectedLongPressOffset,
                InputMode.TOUCHSCREEN
            )
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): List<TestParams> {
                val center = Offset(500f, 500f)
                val topEdge = Offset(500f, 0f)
                val bottomEdge = Offset(500f, 999f)
                val leftEdge = Offset(0f, 500f)
                val rightEdge = Offset(999f, 500f)
                return listOf(
                    // Regular presses from center
                    TestParams(
                        TouchscreenReticleTestTags.UP_BUTTON,
                        center,
                        center.copy(y = center.y - 1),
                        center.copy(y = center.y - LONG_PRESS_MOVE_PX)
                    ),
                    TestParams(
                        TouchscreenReticleTestTags.DOWN_BUTTON,
                        center,
                        center.copy(y = center.y + 1),
                        center.copy(y = center.y + LONG_PRESS_MOVE_PX)
                    ),
                    TestParams(
                        TouchscreenReticleTestTags.LEFT_BUTTON,
                        center,
                        center.copy(x = center.x - 1),
                        center.copy(x = center.x - LONG_PRESS_MOVE_PX)
                    ),
                    TestParams(
                        TouchscreenReticleTestTags.RIGHT_BUTTON,
                        center,
                        center.copy(x = center.x + 1),
                        center.copy(x = center.x + LONG_PRESS_MOVE_PX)
                    ),
                    // Boundary conditions
                    TestParams(
                        TouchscreenReticleTestTags.UP_BUTTON,
                        topEdge,
                        topEdge.copy(y = -1f),
                        topEdge.copy(y = -LONG_PRESS_MOVE_PX.toFloat())
                    ),
                    TestParams(
                        TouchscreenReticleTestTags.DOWN_BUTTON,
                        bottomEdge,
                        bottomEdge.copy(y = 1000f),
                        bottomEdge.copy(y = 999f + LONG_PRESS_MOVE_PX)
                    ),
                    TestParams(
                        TouchscreenReticleTestTags.LEFT_BUTTON,
                        leftEdge,
                        leftEdge.copy(x = -1f),
                        leftEdge.copy(x = -LONG_PRESS_MOVE_PX.toFloat())
                    ),
                    TestParams(
                        TouchscreenReticleTestTags.RIGHT_BUTTON,
                        rightEdge,
                        rightEdge.copy(x = 1000f),
                        rightEdge.copy(x = 999f + LONG_PRESS_MOVE_PX)
                    )
                )
            }
        }
    }

    @RunWith(Parameterized::class)
    class AnimateReticleAngleTest(private val testParams: TestParams) {
        data class TestParams(
            val initialDirection: ReticleDirection,
            val targetDirection: ReticleDirection,
            val expectedAngle: Float
        )

        @get:Rule
        val composeTestRule = createComposeRule()

        @Test
        fun animateReticleAngle() = runTest {
            var reticleDirection by mutableStateOf(testParams.initialDirection)
            val animatedAngle = Animatable(reticleDirection.toAngle())

            composeTestRule.setContent {
                AnimateReticleAngle(
                    reticleDirection = reticleDirection,
                    animatedAngle = animatedAngle
                )
            }

            // Initial state
            composeTestRule.awaitIdle()
            assertThat(animatedAngle.value).isEqualTo(testParams.initialDirection.toAngle())

            // Change direction and check final animated angle
            reticleDirection = testParams.targetDirection
            composeTestRule.awaitIdle()
            assertThat(animatedAngle.value).isWithin(0.01f).of(testParams.expectedAngle)
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "from {0} to {1}")
            fun data(): List<TestParams> {
                return listOf(
                    // Simple rotations
                    TestParams(ReticleDirection.RIGHT, ReticleDirection.TOP, -90f),
                    TestParams(ReticleDirection.TOP, ReticleDirection.RIGHT, 0f),
                    TestParams(ReticleDirection.RIGHT, ReticleDirection.LEFT, -180f),
                    TestParams(ReticleDirection.LEFT, ReticleDirection.RIGHT, -360f),

                    // Rotations crossing the -180/180 boundary
                    TestParams(ReticleDirection.TOP_LEFT, ReticleDirection.TOP_RIGHT, -45f),
                    TestParams(ReticleDirection.TOP_RIGHT, ReticleDirection.TOP_LEFT, -135f),
                    TestParams(ReticleDirection.BOTTOM_LEFT, ReticleDirection.BOTTOM_RIGHT, 45f),
                    TestParams(ReticleDirection.BOTTOM_RIGHT, ReticleDirection.BOTTOM_LEFT, 135f),

                    // More complex rotations
                    TestParams(ReticleDirection.RIGHT, ReticleDirection.BOTTOM_LEFT, 135f)
                )
            }
        }
    }

    @RunWith(Parameterized::class)
    class GetReticleCircleCenterTest(private val testParams: TestParams) {
        data class TestParams(val angle: Float, val expectedCenter: Offset)

        @Test
        fun testGetReticleInnerCircleCenter() {
            val dimensions = TestData.reticleDimensions
            val center = Offset(500f, 500f)
            val tolerance = 0.01f

            val actualCenter = getReticleInnerCircleCenter(center, dimensions, testParams.angle)
            assertThat(actualCenter.x).isWithin(tolerance).of(testParams.expectedCenter.x)
            assertThat(actualCenter.y).isWithin(tolerance).of(testParams.expectedCenter.y)
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): List<TestParams> {
                return listOf(
                    TestParams(0f, Offset(711.42f, 500f)),
                    TestParams(45f, Offset(649.5f, 649.5f)),
                    TestParams(90f, Offset(500f, 711.42f)),
                    TestParams(135f, Offset(350.5f, 649.5f)),
                    TestParams(-180f, Offset(288.58f, 500f)),
                    TestParams(-135f, Offset(350.5f, 350.5f)),
                    TestParams(-90f, Offset(500f, 288.58f)),
                    TestParams(-45f, Offset(649.5f, 350.5f))
                )
            }
        }
    }
}
