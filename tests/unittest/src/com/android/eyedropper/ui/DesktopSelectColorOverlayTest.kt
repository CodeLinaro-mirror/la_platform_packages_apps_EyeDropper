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

package com.android.eyedropper.ui

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.ui.desktop.DesktopOverlayTestTags
import com.android.eyedropper.ui.desktop.DesktopSelectColorOverlay
import com.android.eyedropper.ui.touchscreen.TouchscreenViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

/**
 * Test class for [DesktopSelectColorOverlay]
 *
 * Usage: atest EyeDropperUnitTests:DesktopSelectColorOverlay
 *
 * These tests launch UI, so it seems the device screen must be on for these tests to work.
 */
@RunWith(AndroidJUnit4::class)
class DesktopSelectColorOverlayTest {
    @get:Rule val composeTestRule = createComposeRule()

    private val mockSendColorResult = mock<() -> Unit>()
    private val mockSendAbortResult = mock<() -> Unit>()
    private val testBitmap = Bitmap.createBitmap(20, 20, Bitmap.Config.ARGB_8888)
    private val testImageBitmap = testBitmap.asImageBitmap()
    private val imageBitmapStateFlow = MutableStateFlow(testImageBitmap)
    private val pointerPositionStateFlow = MutableStateFlow(Offset(10f, 10f))
    private val hasCursor = MutableStateFlow(true)
    private val mockViewModel = mock<TouchscreenViewModel> {
        on { imageBitmap } doReturn imageBitmapStateFlow.asStateFlow()
        on { bitmapPointerPosition } doReturn pointerPositionStateFlow.asStateFlow()
        on { hasCursor } doReturn hasCursor.asStateFlow()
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

    // For unknown reasons, .assertIsFocused() fails if .clickable() is swapped for detectTapGestures
    @Test
    fun selectionWindow_onLaunch_takesFocus() {
        composeTestRule.setContent {
            DesktopSelectColorOverlay(mockViewModel)
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(DesktopOverlayTestTags.SELECTION_WINDOW)
            .assertExists()

        composeTestRule.onNodeWithTag(DesktopOverlayTestTags.SELECTION_WINDOW)
            .assertIsFocused()

        composeTestRule.onNodeWithTag(DesktopOverlayTestTags.SELECTION_WINDOW)
            .assertIsDisplayed()
    }

    @Test
    fun selectionWindow_onClick_callsCallback() {
        composeTestRule.setContent {
            DesktopSelectColorOverlay(mockViewModel)
        }

        composeTestRule.onNodeWithTag(DesktopOverlayTestTags.SELECTION_WINDOW)
            .performClick()

        verify(mockViewModel.sendColorResult)?.invoke()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun selectionWindow_onEnter_callsCallback() {
        composeTestRule.setContent {
            DesktopSelectColorOverlay(mockViewModel)
        }

        composeTestRule.onNodeWithTag(DesktopOverlayTestTags.SELECTION_WINDOW)
            .performKeyInput { pressKey(Key.Enter) }

        verify(mockViewModel.sendColorResult)?.invoke()
    }

    // Note that mocking alone cannot test if ESC removes view.
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun selectionWindow_onEsc_aborts() {
        composeTestRule.setContent {
            DesktopSelectColorOverlay(mockViewModel)
        }

        composeTestRule.onNodeWithTag(DesktopOverlayTestTags.SELECTION_WINDOW)
            .performKeyInput { pressKey(Key.Escape) }

        verify(mockViewModel.sendAbortResult)?.invoke()
    }
}
