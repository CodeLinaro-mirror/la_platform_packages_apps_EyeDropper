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
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.lifecycle.lifecycleScope
import com.android.eyedropper.desktop.DesktopControllerService
import com.android.eyedropper.desktop.DesktopServiceConnection
import com.android.eyedropper.util.InputHelper
import com.android.eyedropper.util.ScreenCaptureHelper
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

private const val TAG = "MainActivity"
private const val EXTRA_COLOR = "com.android.eyedropper.extra.COLOR"

enum class Mode {
    DESKTOP, TOUCHSCREEN
}

/**
 * The entry point of request that delegates to one of the UX implementations.
 */
@AndroidEntryPoint(ComponentActivity::class)
class MainActivity : Hilt_MainActivity() {
    @Inject lateinit var inputHelper: InputHelper
    @Inject lateinit var screenCaptureHelper: ScreenCaptureHelper

    private lateinit var deferredScreenshotBitmap: Deferred<Bitmap>
    private lateinit var desktopConnection: DesktopServiceConnection

    // TODO: b/399172476 - Refactor to make MainActivity not need to know which UI impl it's using
    private lateinit var mode: Mode

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Launch screenshot job as early as possible
        deferredScreenshotBitmap = lifecycleScope.async(Dispatchers.IO) {
            Log.d(TAG, "initiating screenshot capture...")
            screenCaptureHelper.captureScreenshotAsync()
        }
        desktopConnection = DesktopServiceConnection(
            deferredScreenshotBitmap, ::sendColorAt, ::onAbort)
    }

    override fun onStart() {
        super.onStart()
        if (inputHelper.isDesktopMode()) {
            mode = Mode.DESKTOP // Set once; mode can't change during request, otherwise would abort
            // Create Desktop UI service if doesn't exist, then bind
            val bindIntent = Intent(this, DesktopControllerService::class.java)
            bindService(bindIntent, desktopConnection, Context.BIND_AUTO_CREATE)
        } else {
            // TODO: b/399172476 - Implement TouchscreenUI
            Log.e(TAG, "Touchscreen mode not implemented")
            finish()
        }
    }

    override fun onStop() {
        Log.d(TAG, "onStop called, isBound = $desktopConnection.isBound")
        super.onStop()
        if (mode == Mode.DESKTOP) {
            if (!desktopConnection.isBound) return
            try {
                unbindService(desktopConnection)
                desktopConnection.isBound = false
            } catch (e: IllegalArgumentException) {
                Log.e(TAG, "Error unbinding service: $e")
            } catch (e: Exception) {
                Log.d(TAG, "Error on onStop teardown: $e")
            }
        } else {
            // TODO: b/399172476 - Implement TouchscreenUI
            Log.e(TAG, "Touchscreen mode not implemented")
            finish()
        }
    }

    /**
     * Callback passed to the UI. The UI layer records the click coordinate, and this function
     * retrieves the color at the coordinate.
     */
    private fun sendColorAt(x: Int, y: Int) {
        Log.d(TAG, "sendColorAt called! sending over ($x, $y)")
        lifecycleScope.launch {
            val colorInt = deferredScreenshotBitmap.await().getPixel(x, y)
            val resultIntent = Intent().apply {
                putExtra(EXTRA_COLOR, colorInt)
            }
            setResult(Activity.RESULT_OK, resultIntent)

            finish()
        }
    }

    /**
     * Callback passed to the UI. The logic to be executed on some form of disruption to
     * color selection flow, input device change or manual abort via escape key.
     */
    private fun onAbort() {
        Log.d(TAG, "onAbort called.")
        setResult(Activity.RESULT_CANCELED)

        finish()
    }
}
