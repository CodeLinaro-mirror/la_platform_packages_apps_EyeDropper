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

package com.android.eyedropper.ui.desktop

import android.graphics.Bitmap
import android.graphics.PointF
import androidx.compose.ui.geometry.Offset
import androidx.lifecycle.SavedStateHandle
import com.android.eyedropper.ui.BaseEyeDropperViewModel
import com.android.eyedropper.util.InputHelper

// TODO: b/353144000 - Implement with Hilt
/**
 * [BaseEyeDropperViewModel] subclass that manages additional desktop UX specific state:
 *
 * On initialization, we initialize the reticle to the current cursor position to provide a
 * seamless launch.
 */
class DesktopViewModel(
    savedStateHandle: SavedStateHandle,
    private val inputHelper: InputHelper
) : BaseEyeDropperViewModel(savedStateHandle) {

    /**
     * Initialize at current cursor position, or center of screen (hypothetically impossible)
     */
    override fun initialize(
        bitmap: Bitmap,
        onColorSelected: (Int) -> Unit,
        onSelectionCanceled: () -> Unit
    ) {
        super.initialize(bitmap, onColorSelected, onSelectionCanceled)

        val initialPosition = inputHelper.getCursorPosition()
            ?: PointF(bitmap.width / 2f, bitmap.height / 2f)
        updateBitmapPointerPosition(
            Offset(initialPosition.x, initialPosition.y)
        )
    }
}
