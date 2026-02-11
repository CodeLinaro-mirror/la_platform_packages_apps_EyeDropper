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
import android.view.KeyEvent
import androidx.compose.ui.geometry.Offset
import com.android.eyedropper.DisplayComponents
import com.android.eyedropper.ui.utils.ReticleDirectionButton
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

    /**
     * Centralized key event dispatching.
     *
     * If the event originated from the currently active display, we return false. This tells the
     * calling View to proceed with its normal dispatching chain (passing the event to Compose,
     * handling focus navigation, etc.).
     *
     * If the event came from a different display (e.g. keyboard focus is on Display 1, but user is
     * controlling Display 2), we forward the event to the active view.
     *
     * @return true if the event was consumed (handled), false otherwise.
     */
    fun dispatchKeyEvent(event: KeyEvent, sourceDisplayId: Int): Boolean {
        if (activeDisplayId == Display.INVALID_DISPLAY || sourceDisplayId == activeDisplayId) {
            return false
        }

        val components = displayIdToDisplayComponentsMapping[activeDisplayId] ?: return false
        return components.selectColorView.dispatchKeyEvent(event)
    }

    fun handleBoundaryHit(sourceDisplayId: Int, direction: ReticleDirectionButton) {
        // TODO: b/481305814 - Read real topology. For now, assume simple linear layout or cycle.
        // We simply try to find another display.
        val targetDisplayId = displayIdToDisplayComponentsMapping.keys
            .firstOrNull { it != sourceDisplayId }
            ?: return

        val sourceComponents = displayIdToDisplayComponentsMapping[sourceDisplayId] ?: return
        val targetComponents = displayIdToDisplayComponentsMapping[targetDisplayId] ?: return
        val sourceBitmap = sourceComponents.touchscreenViewModel.androidBitmap ?: return
        val targetBitmap = targetComponents.touchscreenViewModel.androidBitmap ?: return

        val currentPos = sourceComponents.touchscreenViewModel.bitmapPointerPosition.value

        val newPos = when (direction) {
            ReticleDirectionButton.LEFT -> {
                // Moving Left from Source -> Enter Right of Target
                Offset((targetBitmap.width - 1).toFloat(), currentPos.y)
            }
            ReticleDirectionButton.RIGHT -> {
                // Moving Right from Source -> Enter Left of Target
                Offset(0f, currentPos.y)
            }
            ReticleDirectionButton.UP -> {
                // Moving Up from Source -> Enter Bottom of Target
                Offset(currentPos.x, (targetBitmap.height - 1).toFloat())
            }
            ReticleDirectionButton.DOWN -> {
                // Moving Down from Source -> Enter Top of Target
                Offset(currentPos.x, 0f)
            }
        }

        activateDisplay(targetDisplayId, newPos)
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
