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

import android.view.Display
import androidx.compose.ui.geometry.Offset
import com.android.eyedropper.DisplayComponents
import com.android.eyedropper.util.InputMode

class ActiveDisplayTracker(
    private val displayIdToDisplayComponentsMapping: Map<Int, DisplayComponents>,
    private val initialCursorPosition: Pair<Int, Offset>?,
    private val mainActivityDisplay: Int,
    private var inputMode: InputMode,
) {
    private var activeDisplayId = Display.INVALID_DISPLAY

    fun onViewModelInitialized(displayId: Int) {
        val useMainActivityDisplay = inputMode != InputMode.POINTER || initialCursorPosition == null
        val displayToActivate =
            if (useMainActivityDisplay) mainActivityDisplay else initialCursorPosition.first
        if (displayToActivate != displayId) {
            return
        }

        val displayComponents = checkNotNull(displayIdToDisplayComponentsMapping[displayToActivate])
        val bitmap = checkNotNull(displayComponents.touchscreenViewModel.androidBitmap)
        val initialPosition = if (useMainActivityDisplay) {
            Offset(
                bitmap.width / 2f,
                bitmap.height / 2f
            )
        } else {
            initialCursorPosition.second
        }
        activateDisplay(displayToActivate, initialPosition)
    }

    fun updateInputMode(newInputMode: InputMode) {
        inputMode = newInputMode
    }

    fun updateDisplayHasCursor(displayId: Int, hasCursor: Boolean, newPos: Offset) {
        if (hasCursor) {
            activateDisplay(displayId, newPos)
        } else {
            deactivateDisplay(displayId)
        }
    }

    private fun activateDisplay(displayId: Int, position: Offset) {
        if (activeDisplayId == displayId) {
            return
        }

        if (activeDisplayId != Display.INVALID_DISPLAY) {
            val deactivatingDisplayComponents = displayIdToDisplayComponentsMapping[activeDisplayId]
            checkNotNull(deactivatingDisplayComponents).touchscreenViewModel.deactivate()
        }

        val activatingDisplayComponents = displayIdToDisplayComponentsMapping[displayId]
        checkNotNull(activatingDisplayComponents).touchscreenViewModel.activate(position, inputMode)

        activeDisplayId = displayId
    }

    private fun deactivateDisplay(displayId: Int) {
        if (activeDisplayId != displayId) {
            return
        }

        val deactivatingDisplayComponents = displayIdToDisplayComponentsMapping[activeDisplayId]
        checkNotNull(deactivatingDisplayComponents).touchscreenViewModel.deactivate()

        activeDisplayId = Display.INVALID_DISPLAY
    }
}
