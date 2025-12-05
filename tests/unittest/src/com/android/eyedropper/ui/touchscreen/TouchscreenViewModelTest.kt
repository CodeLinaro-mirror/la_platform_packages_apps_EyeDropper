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
import androidx.lifecycle.SavedStateHandle
import com.google.common.truth.Truth
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.mock

class TouchscreenViewModelTest {

    private lateinit var viewModel: TouchscreenViewModel
    private val savedStateHandle = SavedStateHandle()
    private val mockOnColorSelected: (Int) -> Unit = mock()
    private val mockOnSelectionCanceled: () -> Unit = mock()

    @Before
    fun setUp() {
        viewModel = TouchscreenViewModel(savedStateHandle)
    }

    @Test
    fun updateHoveredColor_validCoordinates_updatesColor() {
        val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        val testColor = Color.RED
        bitmap.setPixel(5, 5, testColor)
        viewModel.initialize(bitmap, mockOnColorSelected, mockOnSelectionCanceled)

        viewModel.updateHoveredColor(5f, 5f)

        Truth.assertThat(viewModel.uiState.value.hoveredColor).isEqualTo(testColor)
    }

    @Test
    fun updateHoveredColor_outOfBoundsCoordinates_doesNotCrash() {
        val bitmap = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
        viewModel.initialize(bitmap, mockOnColorSelected, mockOnSelectionCanceled)

        // These coordinates are out of bounds
        viewModel.updateHoveredColor(15f, 15f)

        // If we reach here, the test has passed because no crash occurred.
        // We can also assert that the color is the default color.
        Truth.assertThat(viewModel.uiState.value.hoveredColor).isEqualTo(Color.WHITE)
    }
}
