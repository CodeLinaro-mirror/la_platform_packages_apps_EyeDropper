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

import android.app.Service
import android.content.Context
import android.content.Intent
import android.hardware.input.InputManager
import android.os.Binder
import android.os.Handler
import android.os.IBinder
import android.util.Log
import com.android.eyedropper.util.InputHelper
import dagger.hilt.android.AndroidEntryPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

private const val TAG = "DesktopService"

/**
 * Service bound to MainActivity responsible for displaying and managing the Desktop UI.
 */
@AndroidEntryPoint(Service::class)
class DesktopService : Hilt_DesktopService(), EyeDropperService {
    private val binder = LocalBinder()
    @Inject lateinit var mainHandler: Handler
    @Inject @ApplicationContext lateinit var context: Context
    @Inject lateinit var inputHelper: InputHelper
    lateinit var abortCallback: () -> Unit
    val inputDeviceListener =
        object : InputManager.InputDeviceListener {
            override fun onInputDeviceAdded(deviceId: Int) {}

            override fun onInputDeviceChanged(deviceId: Int) {}

            // If keyboard or mouse removed, end activity
            override fun onInputDeviceRemoved(deviceId: Int) {
                if (inputHelper.isMouse(deviceId) || inputHelper.isPhysicalKeyboard(deviceId)) {
                    abortCallback()
                }
            }
        }

    /**
     * Binder to communicate with Activity client, which will always run in the same process.
     */
    inner class LocalBinder : Binder() {
        fun getService(): DesktopService = this@DesktopService
    }

    override fun onBind(intent: Intent): IBinder {
        Log.d(TAG, "onBind called")
        return binder
    }

    override fun showUiOverlay(onSelectColor: () -> Unit, onAbort: () -> Unit) {
        // TODO: b/429262861 - Implement reticle to call onSelectColor on click and onAbort on ESC
        onSelectColor()
        onAbort()
    }

    override fun removeUiOverlay() {
        // TODO: b/429262861 - Implement reticle
    }
}
