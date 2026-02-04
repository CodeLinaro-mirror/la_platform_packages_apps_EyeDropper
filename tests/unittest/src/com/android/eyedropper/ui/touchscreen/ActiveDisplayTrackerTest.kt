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

package com.android.eyedropper.ui.touchscreen

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.DisplayComponents
import com.android.eyedropper.anyOffset
import com.android.eyedropper.util.InputMode
import com.google.common.collect.ImmutableMap
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

const val DEFAULT_DISPLAY = 0
const val SECONDARY_DISPLAY = 1

/**
 * Unit tests for [ActiveDisplayTracker].
 */
@RunWith(AndroidJUnit4::class)
class ActiveDisplayTrackerTest {

    val defaultDisplayBitmap = Bitmap.createBitmap(200, 100, Bitmap.Config.ARGB_8888)
    val secondaryDisplayBitmap = Bitmap.createBitmap(400, 300, Bitmap.Config.ARGB_8888)

    val defaultDisplayViewModel: TouchscreenViewModel = mock()
    val secondaryDisplayViewModel: TouchscreenViewModel = mock()

    val displayIdToDisplayComponentsMap = ImmutableMap.of(
        DEFAULT_DISPLAY,
        DisplayComponents(
            mock(),
            mock(),
            defaultDisplayViewModel
        ),
        SECONDARY_DISPLAY,
        DisplayComponents(
            mock(),
            mock(),
            secondaryDisplayViewModel
        )
    )

    @Before
    fun setUp() {
        doReturn(defaultDisplayBitmap).whenever(defaultDisplayViewModel).androidBitmap
        doReturn(secondaryDisplayBitmap).whenever(secondaryDisplayViewModel).androidBitmap
    }

    @Test
    fun testOnViewModeInitialized_activateDisplayWithMainActivity_noMousePointer() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            initialCursorPosition = null,
            SECONDARY_DISPLAY,
            InputMode.POINTER
        )

        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
        verify(secondaryDisplayViewModel, never()).activate(anyOffset(), any())

        tracker.onViewModelInitialized(SECONDARY_DISPLAY)
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
        verify(secondaryDisplayViewModel).activate(Offset(200f, 150f), InputMode.POINTER)
    }

    @Test
    fun testOnViewModeInitialized_activateDisplayWithMainActivity_touchscreenMode() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            Pair(DEFAULT_DISPLAY, Offset(50f, 50f)),
            SECONDARY_DISPLAY,
            InputMode.TOUCHSCREEN
        )

        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
        verify(secondaryDisplayViewModel, never()).activate(anyOffset(), any())

        tracker.onViewModelInitialized(SECONDARY_DISPLAY)
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
        verify(secondaryDisplayViewModel).activate(Offset(200f, 150f), InputMode.TOUCHSCREEN)
    }

    @Test
    fun testOnViewModeInitialized_activateDisplayWithMainActivity_keyboardMode() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            Pair(DEFAULT_DISPLAY, Offset(50f, 50f)),
            SECONDARY_DISPLAY,
            InputMode.KEYBOARD
        )

        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
        verify(secondaryDisplayViewModel, never()).activate(anyOffset(), any())

        tracker.onViewModelInitialized(SECONDARY_DISPLAY)
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
        verify(secondaryDisplayViewModel).activate(Offset(200f, 150f), InputMode.KEYBOARD)
    }

    @Test
    fun testOnViewModeInitialized_activateDisplayWithMouseCursor_pointerMode() {
        val initialCursorPos = Offset(50f, 50f)
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            Pair(DEFAULT_DISPLAY, initialCursorPos),
            SECONDARY_DISPLAY,
            InputMode.POINTER
        )

        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        verify(defaultDisplayViewModel).activate(initialCursorPos, InputMode.POINTER)
        verify(secondaryDisplayViewModel, never()).activate(anyOffset(), any())

        tracker.onViewModelInitialized(SECONDARY_DISPLAY)
        verify(defaultDisplayViewModel).activate(Offset(50f, 50f), InputMode.POINTER)
        verify(secondaryDisplayViewModel, never()).activate(anyOffset(), any())
    }

    @Test
    fun testDeactivateDisplayLosingCursor() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            initialCursorPosition = null,
            SECONDARY_DISPLAY,
            InputMode.TOUCHSCREEN
        )
        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        tracker.onViewModelInitialized(SECONDARY_DISPLAY)

        tracker.updateDisplayHasCursor(SECONDARY_DISPLAY, hasCursor = false, Offset(50f, 50f))
        verify(secondaryDisplayViewModel).deactivate()
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
    }

    @Test
    fun testActivateDisplayWithCursor_noDeactivationBefore() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            initialCursorPosition = null,
            SECONDARY_DISPLAY,
            InputMode.TOUCHSCREEN
        )
        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        tracker.onViewModelInitialized(SECONDARY_DISPLAY)

        val newPos = Offset(10f, 10f)
        tracker.updateDisplayHasCursor(DEFAULT_DISPLAY, hasCursor = true, newPos)

        verify(secondaryDisplayViewModel).deactivate()
        verify(defaultDisplayViewModel).activate(newPos, InputMode.TOUCHSCREEN)
    }

    @Test
    fun testActivateDisplayWithCursor_hasDeactivationBefore() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            initialCursorPosition = null,
            SECONDARY_DISPLAY,
            InputMode.TOUCHSCREEN
        )
        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        tracker.onViewModelInitialized(SECONDARY_DISPLAY)

        tracker.updateDisplayHasCursor(SECONDARY_DISPLAY, hasCursor = false, Offset(50f, 50f))

        val newPos = Offset(10f, 10f)
        tracker.updateDisplayHasCursor(DEFAULT_DISPLAY, hasCursor = true, newPos)
        verify(defaultDisplayViewModel).activate(newPos, InputMode.TOUCHSCREEN)
    }

    @Test
    fun testActiveDisplayHasCursor() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            initialCursorPosition = null,
            SECONDARY_DISPLAY,
            InputMode.TOUCHSCREEN
        )
        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        tracker.onViewModelInitialized(SECONDARY_DISPLAY)

        val newPos = Offset(10f, 10f)
        tracker.updateDisplayHasCursor(SECONDARY_DISPLAY, hasCursor = true, newPos)
        verify(secondaryDisplayViewModel).activate(anyOffset(), any())
        verify(defaultDisplayViewModel, never()).deactivate()
    }

    @Test
    fun testInactiveDisplayLosesCursor() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            initialCursorPosition = null,
            SECONDARY_DISPLAY,
            InputMode.TOUCHSCREEN
        )
        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        tracker.onViewModelInitialized(SECONDARY_DISPLAY)

        val newPos = Offset(10f, 10f)
        tracker.updateDisplayHasCursor(DEFAULT_DISPLAY, hasCursor = false, newPos)
        verify(defaultDisplayViewModel, never()).activate(anyOffset(), any())
        verify(defaultDisplayViewModel, never()).deactivate()
    }

    @Test
    fun testUpdateInputMode() {
        val tracker = ActiveDisplayTracker(
            displayIdToDisplayComponentsMap,
            initialCursorPosition = null,
            SECONDARY_DISPLAY,
            InputMode.TOUCHSCREEN
        )
        tracker.onViewModelInitialized(DEFAULT_DISPLAY)
        tracker.onViewModelInitialized(SECONDARY_DISPLAY)

        tracker.updateInputMode(InputMode.POINTER)

        val newPos = Offset(10f, 10f)
        tracker.updateDisplayHasCursor(DEFAULT_DISPLAY, hasCursor = true, newPos)
        verify(defaultDisplayViewModel).activate(newPos, InputMode.POINTER)
    }
}
