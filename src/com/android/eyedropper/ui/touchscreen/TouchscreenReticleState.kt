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

package com.android.eyedropper.ui.touchscreen

import android.graphics.Color
import com.android.eyedropper.ui.utils.ReticleDirection
import com.android.eyedropper.util.InputMode

/**
 * Defines the visual style of the reticle.
 */
enum class ReticleStyle {
    /**
     * A circular handle, suitable for touch interaction.
     */
    Handle,

    /**
     * An EyeDropper icon, suitable for mouse interaction.
     */
    Icon
}

/**
 * Wrapper for state values used in drawing the reticle defined in [ScreenshotWithReticle].
 *
 * See [TouchscreenViewModel] for further explanation on how these values are used.
 */
data class TouchscreenReticleState(
    /**
     * The color at [TouchscreenViewModel.bitmapPointerPosition].
     */
    var hoveredColor: Int = Color.TRANSPARENT,

    /**
     * Whether [ScreenshotWithReticle] is currently receiving drag input.
     */
    val isDragging: Boolean = false,

    /**
     * The direction of the reticle in respect to the handle.
     */
    val reticleDirection: ReticleDirection = ReticleDirection.TOP,

    /**
     * Whether to show the on-screen controls (Apply/Cancel buttons).
     * Typically shown for touch interaction, hidden for mouse.
     */
    val showControls: Boolean = true,

    /**
     * The visual style of the reticle.
     */
    val reticleStyle: ReticleStyle = ReticleStyle.Handle,

    /**
     * Whether the reticle should be visible.
     */
    val showReticle: Boolean = true,

    /**
     * The current input mode.
     */
    val inputMode: InputMode = InputMode.TOUCHSCREEN
)
