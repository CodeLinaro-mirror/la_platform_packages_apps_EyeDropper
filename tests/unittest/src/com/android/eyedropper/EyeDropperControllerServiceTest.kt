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

package com.android.eyedropper

import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.os.Handler
import android.os.Looper
import android.view.Display
import android.view.View
import android.view.WindowManager
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.lifecycle.findViewTreeLifecycleOwner
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.rule.ServiceTestRule
import com.android.eyedropper.desktop.DesktopInputDeviceListener
import com.android.eyedropper.di.MainThreadHandlerModule
import com.android.eyedropper.util.InputHelper
import com.android.eyedropper.util.ScreenCaptureHelper
import com.android.eyedropper.util.WindowHelper
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import dagger.hilt.android.testing.UninstallModules
import java.util.concurrent.TimeoutException
import kotlinx.coroutines.CompletableDeferred
import org.junit.After
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify

/**
 * Test class for [EyeDropperControllerService]
 *
 * Usage: atest EyeDropperUnitTests:EyeDropperControllerServiceTest
 */
@UninstallModules(MainThreadHandlerModule::class)
@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class EyeDropperControllerServiceTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)
    @get:Rule(order = 1) val serviceRule: ServiceTestRule = ServiceTestRule()

    // Will be incorrectly attached to Activity by default if not empty
    @get:Rule(order = 2) val composeTestRule = createEmptyComposeRule()

    private val displayId = Display.DEFAULT_DISPLAY
    private val cursorPosition = Offset(4f, 4f)

    @BindValue val mockInputHelper = mock<InputHelper> {
        on { isDesktopMode() } doReturn true
        on { getCursorPosition(any()) } doReturn Pair(displayId, cursorPosition)
    }
    @BindValue val mockWindowHelper = mock<WindowHelper>()
    @BindValue val mockScreenCaptureHelper = mock<ScreenCaptureHelper>()
    @BindValue val mockInputDeviceListener = mock<DesktopInputDeviceListener>()
    @BindValue val mainThreadHandler = Handler(Looper.getMainLooper())

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private lateinit var service: EyeDropperControllerService

    @Before
    fun setUp() {
        hiltRule.inject()
        val mockDisplay = context.getSystemService(
            DisplayManager::class.java
        ).getDisplay(displayId)
        val mockWindowContext = context.createDisplayContext(mockDisplay)
            .createWindowContext(WindowManager.LayoutParams.TYPE_SCREENSHOT, null)
        val mockWindowManager = mockWindowContext.getSystemService(WindowManager::class.java)
        mockWindowHelper.stub {
            on { getWindowContext(any(), any()) } doReturn mockWindowContext
            on { getWindowManager(any()) } doReturn mockWindowManager
        }
        try {
            val binder = serviceRule.bindService(
                Intent(context, EyeDropperControllerService::class.java)
            )
            service = (binder as EyeDropperControllerService.LocalBinder).getService()
            // Must manually initialize the lateinit var, b/c normally init by MainActivity
            val dummyDeferredBitmap =
                CompletableDeferred(Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888))
            service.displayIdToDeferredScreenshotMap = mapOf(Pair(displayId, dummyDeferredBitmap))
        } catch (e: TimeoutException) {
            throw RuntimeException("Failed to bind to EyeDropperController service", e)
        }
    }

    @After
    fun tearDown() {
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.removeUiOverlay()
        }
    }

    @Test
    fun onBind_returnsBinder() {
        // Implicitly tested in setUp, binder is obtained there.
        assertThat(service).isNotNull()
    }

    @Test
    fun showUiOverlay_addsViewAndRegistersListener() {
        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        val viewCaptor = argumentCaptor<View>()
        verify(
            mockWindowHelper
        ).addFocusedTransparentOverlay(any<WindowManager>(), viewCaptor.capture())
        verify(mockInputHelper).registerInputDeviceListener(eq(mockInputDeviceListener))
        verify(mockInputDeviceListener).initialize(any())

        val capturedView = viewCaptor.firstValue
        assertThat(capturedView).isInstanceOf(ComposeView::class.java)
        assertThat(capturedView.findViewTreeLifecycleOwner()).isSameInstanceAs(service)
    }

    @Test
    fun showUiOverlay_desktopMode_success_setsViewModelCursorPosition() {
        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        val viewModel = service.displayIdToDisplayComponentsMap[displayId]!!.touchscreenViewModel
        assertThat(viewModel.bitmapPointerPosition.value).isEqualTo(cursorPosition)
    }

    @Test
    fun showUiOverlay_desktopMode_failure_throwsRuntimeException() {
        mockInputHelper.stub {
            on { getCursorPosition(any()) } doReturn null
        }
        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        assertThrows(RuntimeException::class.java) {
            InstrumentationRegistry.getInstrumentation().runOnMainSync {
                service.showUiOverlay(displayId, onSelectColor, onAbort)
            }
        }
    }

    @Test
    fun showUiOverlay_touchscreenMode_setsViewModelToCenter() {
        mockInputHelper.stub {
            on { isDesktopMode() } doReturn false
            on { getCursorPosition(any()) } doReturn null
        }
        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        val viewModel = service.displayIdToDisplayComponentsMap[displayId]!!.touchscreenViewModel
        // In touchscreen mode, the cursor position is ignored and defaults to center
        // (5, 5 for 10x10 bitmap)
        assertThat(viewModel.bitmapPointerPosition.value).isEqualTo(Offset(5f, 5f))
    }

    @Test
    fun removeUiOverlay_removesViewAndUnregistersListener() {
        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.removeUiOverlay()
        }
        composeTestRule.waitForIdle()

        verify(mockWindowHelper).removeView(any<WindowManager>(), any<ComposeView>())
        verify(mockInputHelper).unregisterInputDeviceListener(mockInputDeviceListener)
    }

    @Test
    fun wrappedOnAbort_removesOverlayAndCallsCallback() {
        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        val abortCaptor = argumentCaptor<() -> Unit>()
        verify(mockInputDeviceListener).initialize(abortCaptor.capture())

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            abortCaptor.firstValue.invoke()
        }
        composeTestRule.waitForIdle()

        verify(mockWindowHelper).removeView(any<WindowManager>(), any<ComposeView>())
        verify(mockInputHelper).unregisterInputDeviceListener(mockInputDeviceListener)
        verify(onAbort).invoke()
    }

    @Test
    fun showUiOverlay_darkMode_addsView() {
        val mockDisplay = context.getSystemService(
            DisplayManager::class.java
        ).getDisplay(displayId)

        // 1. Create the base window context
        val baseWindowContext = context.createDisplayContext(mockDisplay)
            .createWindowContext(WindowManager.LayoutParams.TYPE_SCREENSHOT, null)

        // 2. Create a configuration with Dark Mode
        val darkConfig = Configuration(baseWindowContext.resources.configuration)
        darkConfig.uiMode = Configuration.UI_MODE_NIGHT_YES

        // 3. Create a configuration context from the window context
        val darkWindowContext = baseWindowContext.createConfigurationContext(darkConfig)

        val mockWindowManager = darkWindowContext.getSystemService(WindowManager::class.java)

        // Re-stub mockWindowHelper to return the dark window context
        mockWindowHelper.stub {
            on { getWindowContext(any(), any()) } doReturn darkWindowContext
            on { getWindowManager(any()) } doReturn mockWindowManager
        }

        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        val viewCaptor = argumentCaptor<View>()
        verify(
            mockWindowHelper
        ).addFocusedTransparentOverlay(any<WindowManager>(), viewCaptor.capture())

        val capturedView = viewCaptor.firstValue
        assertThat(capturedView).isInstanceOf(ComposeView::class.java)

        val currentNightMode = capturedView.context.resources.configuration.uiMode and
                Configuration.UI_MODE_NIGHT_MASK
        assertThat(currentNightMode).isEqualTo(Configuration.UI_MODE_NIGHT_YES)
    }

    @Test
    fun showUiOverlay_whenScreenshotCaptureFails_abortsCleanly() {
        val failedDeferredBitmap = CompletableDeferred<Bitmap>()
        failedDeferredBitmap.completeExceptionally(RuntimeException("Screenshot failed"))
        service.displayIdToDeferredScreenshotMap =
            mapOf(Pair(displayId, failedDeferredBitmap))

        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        verify(onAbort).invoke()
    }

    @Test
    fun showUiOverlay_whenOneOfMultipleDisplaysFails_showsWorkingDisplayAndDoesNotAbort() {
        val workingDisplayId = 0
        val failingDisplayId = 1

        val workingDeferredBitmap = CompletableDeferred(
            Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        )
        val failingDeferredBitmap = CompletableDeferred<Bitmap>()
        failingDeferredBitmap.completeExceptionally(RuntimeException("Screenshot failed"))

        service.displayIdToDeferredScreenshotMap = mapOf(
            Pair(workingDisplayId, workingDeferredBitmap),
            Pair(failingDisplayId, failingDeferredBitmap)
        )

        val onSelectColor: (Int) -> Unit = mock()
        val onAbort: () -> Unit = mock()

        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(workingDisplayId, onSelectColor, onAbort)
        }
        composeTestRule.waitForIdle()

        verify(mockWindowHelper).addFocusedTransparentOverlay(any(), any())
        verify(onAbort, never()).invoke()
    }

    @Test
    fun showUiOverlay_staleScreenshotFailureFromPreviousSession_ignoredByNewSession() {
        // Session 1: Stale deferred that throws after session 2 starts
        val staleDeferredBitmap = CompletableDeferred<Bitmap>()
        service.displayIdToDeferredScreenshotMap =
            mapOf(Pair(displayId, staleDeferredBitmap))

        val onSelectColor1: (Int) -> Unit = mock()
        val onAbort1: () -> Unit = mock()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor1, onAbort1)
            service.removeUiOverlay()
        }

        // Session 2: Fresh session with working bitmap
        val workingDeferredBitmap =
            CompletableDeferred(Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888))
        service.displayIdToDeferredScreenshotMap =
            mapOf(Pair(displayId, workingDeferredBitmap))

        val onSelectColor2: (Int) -> Unit = mock()
        val onAbort2: () -> Unit = mock()
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            service.showUiOverlay(displayId, onSelectColor2, onAbort2)
        }

        // Complete the stale deferred from Session 1 with an exception AFTER Session 2 is active
        staleDeferredBitmap.completeExceptionally(RuntimeException("Stale failure"))
        composeTestRule.waitForIdle()

        // Session 2 should not be aborted by Session 1's stale failure
        verify(onAbort2, never()).invoke()
        verify(mockWindowHelper).addFocusedTransparentOverlay(any(), any())
    }
}
