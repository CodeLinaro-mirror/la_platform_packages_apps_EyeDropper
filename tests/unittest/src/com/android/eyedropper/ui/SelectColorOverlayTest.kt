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
import android.graphics.PointF
import androidx.compose.ui.graphics.ImageBitmap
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
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify

/**
 * Test class for [SelectColorOverlay]
 *
 * Usage: atest EyeDropperUnitTests:SelectColorOverlay
 *
 * These tests launch UI, so it seems the device screen must be on for these tests to work.
 */
@RunWith(AndroidJUnit4::class)
class SelectColorOverlayTest {
    @get:Rule val composeTestRule = createComposeRule()

    private val bitmap: ImageBitmap =
        Bitmap.createBitmap(10, 10, Bitmap.Config.ALPHA_8).asImageBitmap()
    private val initialPosition = PointF(0f, 0f)

    @Test
    fun selectionWindow_onLaunch_takesFocus() {
        val onSelectColor: (Int, Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()
        composeTestRule.setContent {
            SelectColorOverlay(bitmap, initialPosition, onSelectColor, onAbort)
        }
        composeTestRule.onNodeWithTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
            .assertExists()

        composeTestRule.onNodeWithTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
            .assertIsFocused()

        composeTestRule.onNodeWithTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
            .assertIsDisplayed()
    }

    @Test
    fun selectionWindow_onClick_callsCallback() {
        val onSelectColor: (Int, Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()
        composeTestRule.setContent {
            SelectColorOverlay(bitmap, initialPosition, onSelectColor, onAbort)
        }

        composeTestRule.onNodeWithTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
            .performClick()

        verify(onSelectColor).invoke(any(), any())
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun selectionWindow_onEnter_callsCallback() {
        val onSelectColor: (Int, Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()
        composeTestRule.setContent {
            SelectColorOverlay(bitmap, initialPosition, onSelectColor, onAbort)
        }

        composeTestRule.onNodeWithTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
            .performKeyInput { pressKey(Key.Enter) }

        verify(onSelectColor).invoke(any(), any())
    }

    // Note that mocking alone cannot test of ESC removes view.
    @OptIn(ExperimentalTestApi::class)
    @Test
    fun selectionWindow_onEsc_aborts() {
        val onSelectColor: (Int, Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()
        composeTestRule.setContent {
            SelectColorOverlay(bitmap, initialPosition, onSelectColor, onAbort)
        }

        composeTestRule.onNodeWithTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
            .performKeyInput { pressKey(Key.Escape) }

        verify(onAbort).invoke()
    }
}
