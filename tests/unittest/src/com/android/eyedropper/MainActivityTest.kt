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

import android.app.Activity
import android.app.Instrumentation.ActivityResult
import android.content.Intent
import android.graphics.Bitmap
import android.hardware.display.DisplayManager
import android.util.Log
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.Lifecycle
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.espresso.Espresso.onIdle
import androidx.test.espresso.intent.Intents
import androidx.test.espresso.intent.VerificationModes.times
import androidx.test.espresso.intent.matcher.IntentMatchers.hasComponent
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.android.eyedropper.desktop.DesktopServiceConnection
import com.android.eyedropper.touchscreen.TouchscreenControllerActivity
import com.android.eyedropper.util.InputHelper
import com.android.eyedropper.util.ScreenCaptureHelper
import com.google.common.truth.Truth.assertThat
import dagger.hilt.android.testing.BindValue
import dagger.hilt.android.testing.HiltAndroidRule
import dagger.hilt.android.testing.HiltAndroidTest
import javax.inject.Inject
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.ArgumentMatchers.anyInt
import org.mockito.kotlin.any
import org.mockito.kotlin.atLeastOnce
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

private const val TAG = "MainActivityTest"

@HiltAndroidTest
@RunWith(AndroidJUnit4::class)
class MainActivityInstrumentationTest {

    @get:Rule(order = 0) val hiltRule = HiltAndroidRule(this)

    @BindValue val mockInputHelper: InputHelper = mock()
    @BindValue val mockScreenCaptureHelper: ScreenCaptureHelper = mock()

    @Inject lateinit var displayManager: DisplayManager

    private val fakeBitmap = Bitmap.createBitmap(100, 100, Bitmap.Config.ARGB_8888)

    @Before
    fun setUp() {
        hiltRule.inject()
        Intents.init()

        runBlocking {
            whenever(mockScreenCaptureHelper.captureScreenshotAsync(anyInt())) doReturn fakeBitmap

            val defaultDisplayId = displayManager.displays.firstOrNull()?.displayId ?: 0
            whenever(mockInputHelper.getInputDeviceIds()) doReturn intArrayOf(defaultDisplayId)
            whenever(mockInputHelper.getCursorPosition(any())) doReturn
                Pair(defaultDisplayId, Offset(10f, 10f))
        }
    }

    @After
    fun tearDown() {
        Intents.release()
    }

    private fun launchActivityScenario(): ActivityScenario<MainActivity> {
        val intent = Intent(ApplicationProvider.getApplicationContext(), MainActivity::class.java)
        return ActivityScenario.launchActivityForResult<MainActivity>(intent)
    }

    @Test
    fun touchscreenMode_launchesTouchscreenActivity() {
        whenever(mockInputHelper.isDesktopMode()) doReturn false

        launchActivityScenario().use { scenario ->
            onIdle()
            Intents.intended(hasComponent(TouchscreenControllerActivity::class.java.name))
        }
    }

    @Test
    fun touchscreenMode_resultOk_finishesWithResultOk() {
        whenever(mockInputHelper.isDesktopMode()) doReturn false
        val color = 0xFF123456.toInt()
        val resultData = Intent().putExtra(Intent.EXTRA_COLOR, color)
        val activityResult = ActivityResult(Activity.RESULT_OK, resultData)

        Intents.intending(hasComponent(TouchscreenControllerActivity::class.java.name))
            .respondWith(activityResult)

        launchActivityScenario().use { scenario ->
            onIdle()

            assertThat(scenario.result.resultCode).isEqualTo(Activity.RESULT_OK)
            val resultIntent = scenario.result.resultData
            assertThat(resultIntent.getIntExtra(Intent.EXTRA_COLOR, -1)).isEqualTo(color)
        }
    }

    @Test
    fun touchscreenMode_resultCanceled_finishesWithResultCanceled() {
        whenever(mockInputHelper.isDesktopMode()) doReturn false
        val activityResult = ActivityResult(Activity.RESULT_CANCELED, null)

        Intents.intending(hasComponent(TouchscreenControllerActivity::class.java.name))
            .respondWith(activityResult)

        launchActivityScenario().use { scenario ->
            onIdle()
            assertThat(scenario.result.resultCode).isEqualTo(Activity.RESULT_CANCELED)
        }
    }

    @Test
    fun desktopMode_onWindowFocus_initiatesScreenshotAndBinding() {
        whenever(mockInputHelper.isDesktopMode()) doReturn true

        launchActivityScenario().use { scenario ->
            onIdle()

            runBlocking {
                displayManager.displays.forEach { display ->
                    verify(mockScreenCaptureHelper, never())
                        .captureScreenshotAsync(display.displayId)
                }
            }

            scenario.onActivity { activity -> activity.onWindowFocusChanged(true) }

            onIdle()

            runBlocking {
                displayManager.displays.forEach { display ->
                    verify(mockScreenCaptureHelper, atLeastOnce())
                        .captureScreenshotAsync(display.displayId)
                }
            }

            scenario.onActivity { activity ->
                val connection = activity.getDesktopConnection()
                assertThat(connection).isNotNull()
                onIdle()
                assertThat(connection?.isBound).isTrue()
            }
        }
    }

    @Test
    fun desktopMode_onStop_unbindsService() {
        whenever(mockInputHelper.isDesktopMode()) doReturn true

        launchActivityScenario().use { scenario ->
            scenario.onActivity { activity -> activity.onWindowFocusChanged(true) }
            onIdle()

            var connectionInstance: DesktopServiceConnection? = null
            scenario.onActivity { activity -> connectionInstance = activity.getDesktopConnection() }
            onIdle()
            assertThat(connectionInstance?.isBound).isTrue()

            // Move to a state that triggers onStop (e.g., CREATED)
            scenario.moveToState(Lifecycle.State.CREATED)
            onIdle()

            assertThat(connectionInstance?.isBound).isFalse()
        }
    }
}

// Extension function to access the private field for testing purposes.
private fun MainActivity.getDesktopConnection(): DesktopServiceConnection? {
    return try {
        val field = MainActivity::class.java.getDeclaredField("desktopConnection")
        field.isAccessible = true
        field.get(this) as? DesktopServiceConnection
    } catch (e: Exception) {
        Log.e(TAG, "Error accessing desktopConnection field", e)
        null
    }
}
