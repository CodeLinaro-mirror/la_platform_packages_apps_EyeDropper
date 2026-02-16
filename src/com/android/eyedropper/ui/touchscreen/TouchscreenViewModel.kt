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

import android.graphics.Bitmap
import android.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.lifecycle.SavedStateHandle
import com.android.eyedropper.ui.BaseEyeDropperViewModel
import com.android.eyedropper.ui.utils.ReticleDimensions
import com.android.eyedropper.ui.utils.ReticleDirection
import com.android.eyedropper.ui.utils.ReticleDirectionButton
import com.android.eyedropper.ui.utils.getReticleTotalBounds
import com.android.eyedropper.util.InputMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * [BaseEyeDropperViewModel] subclass that manages additional touchscreen UX specific state:
 *
 * (1) In contrast to desktop UI, the touchscreen UI reticle dynamically displays the color it
 *     currently hovers over. Thus we persist color at [bitmapPointerPosition] as state
 * (2) In contrast to desktop UI, the touchscreen UI reticle has different states depending on if
 *     it's being dragged (show/hide arrows, show/hide color). Thus we persist if it's being
 *     dragged.
 *
 * On initialization, we initialize the reticle to the center.
 */
@HiltViewModel
class TouchscreenViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
) : BaseEyeDropperViewModel(savedStateHandle) {
    private var _uiState = MutableStateFlow(TouchscreenReticleState())
    val uiState = _uiState.asStateFlow()

    private var reticleDimensions: ReticleDimensions? = null

    private var currentInputMode: InputMode? = null

    private var reportInputMode: ((InputMode) -> Unit)? = null
    private var reportHasCursor: ((Boolean, Offset) -> Unit)? = null
    private var reportBoundaryHit: ((ReticleDirectionButton) -> Unit)? = null

    /**
     * Set initial reticle ring color.
     */
    fun initialize(
        bitmap: Bitmap,
        onInputModeChange: (InputMode) -> Unit,
        onHasCursorChange: (Boolean, Offset) -> Unit,
        onBoundaryHit: (ReticleDirectionButton) -> Unit,
        onColorSelected: (Int) -> Unit,
        onSelectionCanceled: () -> Unit,
    ) {
        super.initialize(bitmap, onColorSelected, onSelectionCanceled)
        reportInputMode = onInputModeChange
        reportHasCursor = onHasCursorChange
        reportBoundaryHit = onBoundaryHit
    }

    fun activate(position: Offset, inputMode: InputMode) {
        updateBitmapPointerPosition(position, inputMode)
        updateHoveredColor(position.x, position.y)
        _uiState.update {
            it.copy(showReticle = true)
        }
    }

    fun deactivate() {
        _uiState.update {
            it.copy(showReticle = false)
        }
    }

    fun updateBitmapPointerPosition(newOffset: Offset, inputMode: InputMode) {
        val width = androidBitmap?.width ?: return
        val height = androidBitmap?.height ?: return

        val boundaryHit = when {
            newOffset.x < 0 -> ReticleDirectionButton.LEFT
            newOffset.x >= width -> ReticleDirectionButton.RIGHT
            newOffset.y < 0 -> ReticleDirectionButton.UP
            newOffset.y >= height -> ReticleDirectionButton.DOWN
            else -> null
        }

        if (boundaryHit != null && inputMode == InputMode.KEYBOARD) {
            reportBoundaryHit?.invoke(boundaryHit)
            return
        }

        super.updateBitmapPointerPosition(newOffset)
        updateHoveredColor(newOffset.x, newOffset.y)
        updateReticleDirection(newOffset)
        updateInputMode(inputMode)
    }

    fun updateDragging(isDragging: Boolean) {
        _uiState.update { it.copy(isDragging = isDragging, showControls = !isDragging) }
    }

    fun updateHoveredColor(x: Float, y: Float) {
        val currBitmap = androidBitmap ?: return
        var colorInt = Color.WHITE
        if (x.roundToInt() in 0..<currBitmap.width &&
            y.roundToInt() in 0..<currBitmap.height
        ) {
            colorInt = currBitmap.getPixel(x.roundToInt(), y.roundToInt())
        }
        updateHoveredColor(colorInt)
    }

    fun updateHoveredColor(colorInt: Int) {
        _uiState.update { it.copy(hoveredColor = colorInt) }
    }

    fun setReticleDimensions(dimensions: ReticleDimensions) {
        if (reticleDimensions == null) {
            reticleDimensions = dimensions
            // Update reticle direction immediately after dimensions are set, if pointer position
            // exists
            if (bitmapPointerPosition.value != Offset.Unspecified) {
                updateReticleDirection(bitmapPointerPosition.value)
            }
        }
    }

    fun updateReticleDirection(handlePosition: Offset) {
        val dimensions = reticleDimensions ?: return
        val bitmap = androidBitmap ?: return

        val referenceBounds = Rect(0f, 0f, bitmap.width.toFloat(), bitmap.height.toFloat())

        // Get representative reticle dimensions by checking bounds in primary directions.
        // We pass Offset.Zero for position as we only care about the size (width/height).
        val horizontalBounds =
            getReticleTotalBounds(Offset.Zero, dimensions, ReticleDirection.RIGHT)
        val verticalBounds = getReticleTotalBounds(Offset.Zero, dimensions, ReticleDirection.TOP)

        // Define trigger regions based on reticle dimensions. A region with the width/height of the
        // reticle and control panel (UI element with the color hex code and buttons) is created
        // along the edges of the reference bounds.
        val leftTrigger = referenceBounds.left + horizontalBounds.width
        val rightTrigger = referenceBounds.right - horizontalBounds.width
        val topTrigger = referenceBounds.top + verticalBounds.height +
                dimensions.controlsHeightPx + dimensions.controlPanelVerticalOffsetPx

        val isLeft = handlePosition.x < leftTrigger
        val isRight = handlePosition.x > rightTrigger
        val isTop = handlePosition.y < topTrigger

        val newDirection = when {
            isTop && isLeft -> ReticleDirection.BOTTOM_RIGHT
            isTop && isRight -> ReticleDirection.BOTTOM_LEFT
            isLeft -> ReticleDirection.TOP_RIGHT
            isRight -> ReticleDirection.TOP_LEFT
            isTop -> ReticleDirection.BOTTOM_LEFT
            else -> ReticleDirection.TOP
        }
        _uiState.update { it.copy(reticleDirection = newDirection) }
    }

    fun updateHasCursor(hasCursor: Boolean, inputMode: InputMode, newPos: Offset) {
        updateInputMode(inputMode)

        checkNotNull(reportHasCursor).invoke(hasCursor, newPos)
    }

    fun updateInputMode(inputMode: InputMode) {
        if (currentInputMode == inputMode) {
            return
        }
        currentInputMode = inputMode
        _uiState.update {
            it.copy(
                showControls = when (inputMode) {
                    InputMode.POINTER -> false
                    InputMode.KEYBOARD -> true
                    InputMode.TOUCHSCREEN -> !it.isDragging
                },
                reticleStyle = when (inputMode) {
                    InputMode.POINTER, InputMode.KEYBOARD -> ReticleStyle.Icon
                    InputMode.TOUCHSCREEN -> ReticleStyle.Handle
                },
                showReticle = if (inputMode == InputMode.POINTER) it.showReticle else true,
                inputMode = inputMode
            )
        }

        checkNotNull(reportInputMode).invoke(inputMode)
    }
}
