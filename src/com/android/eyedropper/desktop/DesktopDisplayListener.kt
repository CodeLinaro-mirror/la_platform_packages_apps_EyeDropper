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
import android.util.Log
import javax.inject.Inject
import javax.inject.Singleton
private const val TAG = "DesktopDisplayListener"

/**
 * Encapsulate logic for handling display changes to support multi-display.
 * // TODO: b/438837487 - Regenerate instead of remove overlay on display changes
 */
@Singleton
class DesktopDisplayListener @Inject constructor() : DisplayManager.DisplayListener {
    private var abortCallback: (() -> Unit)? = null

    fun initialize(abortCallback: () -> Unit) {
        this.abortCallback = abortCallback
    }

    override fun onDisplayAdded(displayId: Int) {
        Log.d(TAG, "Display $displayId added")
        abortCallback?.invoke()
    }

    override fun onDisplayRemoved(displayId: Int) {
        Log.d(TAG, "Display $displayId removed")
        abortCallback?.invoke()
    }

    override fun onDisplayChanged(displayId: Int) {
        Log.d(TAG, "Display $displayId changed")
        abortCallback?.invoke()
    }
}
