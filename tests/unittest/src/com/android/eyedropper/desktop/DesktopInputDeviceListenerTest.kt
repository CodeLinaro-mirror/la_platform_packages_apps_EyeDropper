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

package com.android.eyedropper.desktop

import android.hardware.display.DisplayManager
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.di.SystemServiceModule
import com.android.eyedropper.util.InputHelper
import com.android.eyedropper.util.ScreenCaptureHelper
import com.android.eyedropper.util.WindowHelper
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import javax.inject.Inject
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

/**
 * Test class for [DesktopInputDeviceListener]
 *
 * Usage: atest EyeDropperUnitTests:DesktopInputDeviceListenerAbortTest
 */
@UninstallModules(SystemServiceModule::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class DesktopInputDeviceListenerTest {
    @get:Rule val hiltRule = HiltAndroidRule(this)

    @BindValue
    val mockInputHelper = mock<InputHelper> {
        on { isFullKeyboard(any()) } doReturn false
        on { isMouse(any()) } doReturn false
        on { isFullKeyboard(KEYBOARD1_ID) } doReturn true
        on { isMouse(MOUSE1_ID) } doReturn true
        on { isMouse(MOUSE2_ID) } doReturn true
    }
    @BindValue val mockWindowHelper = mock<WindowHelper>()
    @BindValue val mockScreenCaptureHelper = mock<ScreenCaptureHelper>()
    @BindValue val mockDisplayManager = mock<DisplayManager>()

    @Inject lateinit var listener: DesktopInputDeviceListener

    private val onAbortMock = mock<(() -> Unit)>()

    @Before
    fun setup() {
        hiltRule.inject()
    }

    // (1) Test that only removal of both mouse/keyboard calls abort()
    @Test
    fun onInputDeviceRemoved_onMouseRemoved_doesNotAbort() {
        mockInputHelper.stub {
            on { getInputDeviceIds() } doReturn intArrayOf(MOUSE1_ID, KEYBOARD1_ID) }

        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(1, 1)

        listener.onInputDeviceRemoved(MOUSE1_ID)
        listener.assertPointerAndKeyboardCount(0, 1)

        verify(onAbortMock, never()).invoke()
    }

    @Test
    fun onInputDeviceRemoved_onAlphabeticKeyboardRemoved_doesNotAbort() {
        mockInputHelper.stub {
            on { mockInputHelper.getInputDeviceIds() } doReturn
                    intArrayOf(MOUSE1_ID, KEYBOARD1_ID) }

        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(1, 1)

        listener.onInputDeviceRemoved(KEYBOARD1_ID)
        listener.assertPointerAndKeyboardCount(1, 0)

        verify(onAbortMock, never()).invoke()
    }

    @Test
    fun onInputDeviceRemoved_onAlphabeticKeyboardAndMouseRemoved_abortsOverlay() {
        mockInputHelper.stub {
            on { mockInputHelper.getInputDeviceIds() } doReturn
                    intArrayOf(MOUSE1_ID, KEYBOARD1_ID) }

        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(1, 1)

        listener.onInputDeviceRemoved(MOUSE1_ID)
        listener.onInputDeviceRemoved(KEYBOARD1_ID)
        listener.assertPointerAndKeyboardCount(0, 0)

        verify(onAbortMock).invoke()
    }

    // (2) Test that removal of non-desktop device does not call abort()
    @Test
    fun onInputDeviceRemoved_onNonDesktopDeviceRemoved_doesNothing() {
        mockInputHelper.stub {
            on { getInputDeviceIds() } doReturn
                    intArrayOf(MOUSE1_ID, KEYBOARD1_ID, NON_KEYBOARD_MOUSE_ID) }

        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(1, 1)

        listener.onInputDeviceRemoved(NON_KEYBOARD_MOUSE_ID)
        listener.assertPointerAndKeyboardCount(1, 1)

        verify(onAbortMock, never()).invoke()
    }

    // (3) Tests for devices not initially present
    @Test
    fun onInputDeviceAdded_thenRemoved_isIgnored() {
        mockInputHelper.stub {
            on { getInputDeviceIds() } doReturn intArrayOf(MOUSE1_ID)
        }
        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(1, 0)

        listener.onInputDeviceAdded(KEYBOARD1_ID)
        listener.assertPointerAndKeyboardCount(1, 0)

        listener.onInputDeviceChanged(KEYBOARD1_ID)

        listener.onInputDeviceRemoved(KEYBOARD1_ID)
        listener.assertPointerAndKeyboardCount(1, 0)

        verify(onAbortMock, never()).invoke()
    }

    // (4) Tests for devices not relevant to desktop mode
    @Test
    fun onInputDeviceAdded_nonDesktopDevice_isIgnored() {
        mockInputHelper.stub {
            on { getInputDeviceIds() } doReturn intArrayOf(
                NON_KEYBOARD_MOUSE_ID,
                KEYBOARD1_ID,
            )
        }
        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(0, 1)

        listener.onInputDeviceRemoved(NON_KEYBOARD_MOUSE_ID)
        listener.assertPointerAndKeyboardCount(0, 1)

        verify(onAbortMock, never()).invoke()
    }

    // (5) In the multiple device case, abort should only be triggered when there are 0 of either
    @Test
    fun onInputDeviceRemoved_multiDeviceOnlyAbortsOnAllRemoved() {
        mockInputHelper.stub {
            on { getInputDeviceIds() } doReturn intArrayOf(MOUSE1_ID, MOUSE2_ID, KEYBOARD1_ID)
        }
        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(2, 1)

        listener.onInputDeviceRemoved(MOUSE1_ID)
        listener.assertPointerAndKeyboardCount(1, 1)
        verify(onAbortMock, never()).invoke()

        listener.onInputDeviceRemoved(MOUSE2_ID)
        listener.assertPointerAndKeyboardCount(0, 1)
        verify(onAbortMock, never()).invoke()

        listener.onInputDeviceRemoved(KEYBOARD1_ID)
        listener.assertPointerAndKeyboardCount(0, 0)
        verify(onAbortMock).invoke()
    }

    // (6) Ensure no stale state on reinit
    @Test
    fun initialize_calledTwice_resetsState() {
        mockInputHelper.stub {
            on { getInputDeviceIds() } doReturn intArrayOf(MOUSE1_ID, KEYBOARD1_ID)
        }
        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(1, 1)

        // Reinitialize with different devices
        mockInputHelper.stub {
            on { getInputDeviceIds() } doReturn intArrayOf(MOUSE2_ID, KEYBOARD1_ID)
        }
        listener.initialize(onAbortMock)
        listener.assertPointerAndKeyboardCount(1, 1)

        listener.onInputDeviceRemoved(MOUSE1_ID)
        verify(onAbortMock, never()).invoke()
        listener.assertPointerAndKeyboardCount(1, 1)

        listener.onInputDeviceRemoved(MOUSE2_ID)
        verify(onAbortMock, never()).invoke()
        listener.assertPointerAndKeyboardCount(0, 1)

        listener.onInputDeviceRemoved(KEYBOARD1_ID)
        listener.assertPointerAndKeyboardCount(0, 0)
        verify(onAbortMock).invoke()
    }

    private fun DesktopInputDeviceListener.assertPointerAndKeyboardCount(
        pointerCount: Int,
        keyboardCount: Int
    ) {
        assertThat(pointerIds.size).isEqualTo(pointerCount)
        assertThat(keyboardIds.size).isEqualTo(keyboardCount)
    }

    companion object {
        private const val MOUSE1_ID = 0
        private const val MOUSE2_ID = 1
        private const val KEYBOARD1_ID = 2
        private const val NON_KEYBOARD_MOUSE_ID = 3
    }
}
