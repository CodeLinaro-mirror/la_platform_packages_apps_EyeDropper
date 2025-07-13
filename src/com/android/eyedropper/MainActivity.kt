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
import android.util.Log
import androidx.activity.ComponentActivity
import com.android.eyedropper.desktop.DesktopControllerService
import com.android.eyedropper.desktop.DesktopServiceConnection
import com.android.eyedropper.util.InputHelper
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject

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

    private lateinit var mode: Mode

    // TODO: b/399172476 - Refactor to make MainActivity not need to know which UI impl it's using
    private val desktopConnection = DesktopServiceConnection(::sendColorResult, ::onAbort)

    override fun onStart() {
        super.onStart()
        if (inputHelper.isDesktopMode()) {
            mode = Mode.DESKTOP // Set once; mode can't change during request, otherwise would abort
            // Create Desktop UI service if doesn't exist, then bind
            val bindIntent = Intent(this, DesktopControllerService::class.java).also {intent -> }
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
     * Color retrieval is implemented as a callback chain where (1) the overlay Composable
     * retrieves the click coordinate, (2) the Service retrieves the color, and (3) this
     * MainActivity must send it back and call finish().
     *
     * This function isolates (3).
     */
    private fun sendColorResult(colorInt: Int) {
        Log.d(TAG, "sendColorResult called! sending over $colorInt")
        val resultIntent = Intent().apply {
            putExtra(EXTRA_COLOR, colorInt)
        }
        setResult(Activity.RESULT_OK, resultIntent)

        finish()
    }

    /**
     * The logic to be executed on some form of disruption to color selection flow; input device
     * change or manual abort via escape key.
     */
    private fun onAbort() {
        Log.d(TAG, "onAbort called.")
        setResult(Activity.RESULT_CANCELED)

        finish()
    }
}
