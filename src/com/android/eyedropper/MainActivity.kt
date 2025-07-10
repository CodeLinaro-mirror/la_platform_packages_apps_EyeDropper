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
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.graphics.Color
import android.os.IBinder
import android.util.Log
import androidx.activity.ComponentActivity
import com.android.eyedropper.util.InputHelper
import dagger.hilt.android.AndroidEntryPoint
import jakarta.inject.Inject

private const val TAG = "MainActivity"
private const val EXTRA_COLOR = "com.android.eyedropper.extra.COLOR"

/**
 * The entry point of request that delegates to one of the UX implementations.
 */
@AndroidEntryPoint(ComponentActivity::class)
class MainActivity : Hilt_MainActivity() {
    @Inject lateinit var inputHelper: InputHelper
    private var isBound: Boolean = false

    // TODO: b/399172476 - Create EyeDropperService superclass/interface
    private lateinit var desktopService: DesktopService

    private val desktopConnection = object : ServiceConnection {
        override fun onServiceConnected(className: ComponentName, service: IBinder) {
            val binder = service as DesktopService.LocalBinder
            desktopService = binder.getService()
            desktopService.abortCallback = ::onAbort
            desktopService.showUiOverlay(::onSelectColor, ::onAbort)
            inputHelper.registerInputDeviceListener(desktopService.inputDeviceListener)
            isBound = true
        }

        override fun onServiceDisconnected(arg0: ComponentName) {
            inputHelper.unregisterInputDeviceListener(desktopService.inputDeviceListener)
            isBound = false
        }
    }

    override fun onStart() {
        Log.d(TAG, "onStart called")
        super.onStart()
        if (inputHelper.hasKeyboardConnected() && inputHelper.hasMouseConnected()) {
            // Create Desktop UI service if doesn't exist, then bind
            val bindIntent = Intent(this, DesktopService::class.java)
            val success = bindService(bindIntent, desktopConnection, Context.BIND_AUTO_CREATE)
            Log.d(TAG, "bindService to DesktopService result: $success")
        } else {
            // TODO: b/399172476 - Implement TouchscreenUI
            throw Exception("Touchscreen UI not yet implemented.")
        }
    }

    override fun onStop() {
        Log.d(TAG, "onStop called")
        super.onStop()
        if (isBound) {
            unbindService(desktopConnection)
            isBound = false
        }
    }

    private fun onSelectColor() {
        // TODO: b/429263139 - Obtain actual color from coordinate
        val randomBlue: Int = Color.rgb(0, 0, (1..255).random())
        val color = randomBlue
        val resultIntent = Intent().apply {
            putExtra(EXTRA_COLOR, color)
        }
        Log.d(TAG, "Set color result")
        setResult(Activity.RESULT_OK, resultIntent)
    }

    private fun onAbort() {
        finish()
    }
}
