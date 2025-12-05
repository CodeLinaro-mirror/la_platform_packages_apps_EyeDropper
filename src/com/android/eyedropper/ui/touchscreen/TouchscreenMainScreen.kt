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

import android.view.PointerIcon.TYPE_NULL
import android.view.PointerIcon.getSystemIcon
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.colorResource
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.eyedropper.R

object TouchscreenMainScreenTestTags {
    const val MAIN_BOX = "main_box"
}

/**
 * Main Touchscreen color selection UI:
 *  (1) Fullscreen, edge-to-edge Surface that hides cursor and sets insets
 *  (2) A main content area that houses the color picker.
 */
@Composable
fun TouchscreenMainScreen(
    viewModel: TouchscreenViewModel = viewModel()
) {
    val context = LocalContext.current

    val transparentCursor = remember { PointerIcon(getSystemIcon(context, TYPE_NULL)) }

    val focusRequester: FocusRequester = remember { FocusRequester() }

    viewModel.sendColorResult ?: return
    viewModel.sendAbortResult ?: return

    Surface(
        modifier = Modifier
            .background(Color.White)
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars)
            .pointerHoverIcon(transparentCursor),
    ) {
        ScreenshotWithReticle(
            viewModel = viewModel,
            modifier = Modifier
                .fillMaxSize()
                .focusRequester(focusRequester)
                .focusable()
                .background(colorResource(R.color.screenshot_image_view_container_bg_color))
                .testTag(TouchscreenMainScreenTestTags.MAIN_BOX)
        )
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
    }
}
