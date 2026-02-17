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

package com.android.eyedropper.util

import android.content.Context
import android.graphics.PixelFormat
import android.graphics.Region
import android.hardware.display.DisplayManager
import android.view.Gravity
import android.view.View
import android.view.WindowInsets
import android.view.WindowManager
import android.view.WindowMetrics
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class WindowHelper @Inject constructor(
    private val displayManager: DisplayManager
) {
    private fun getFocusedTransparentOverlayLayoutParams(): WindowManager.LayoutParams {
        val layoutFlags = WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED

        val layoutParams = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT, // Span entire width
            WindowManager.LayoutParams.MATCH_PARENT, // Span entire height
            WindowManager.LayoutParams.TYPE_SCREENSHOT, // Highest Z-order to emulate pointer
            layoutFlags,
            PixelFormat.TRANSPARENT // Make window background transparent
        ).apply {
            title = "EyeDropperOverlay"
            gravity = Gravity.TOP or Gravity.START // Set origin to be top left
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS

            // Set the flag so input events can be passed through to surfaces behind this window
            privateFlags = privateFlags or WindowManager.LayoutParams.PRIVATE_FLAG_TRUSTED_OVERLAY
        }
        return layoutParams
    }

    fun addFocusedTransparentOverlay(windowManager: WindowManager, view: View) {
        val layoutParams = getFocusedTransparentOverlayLayoutParams()

        view.addOnAttachStateChangeListener(
            AttachStateChangeListener(windowManager.maximumWindowMetrics)
        )
        windowManager.addView(view, layoutParams)
    }

    fun removeView(windowManager: WindowManager, view: View) {
        windowManager.removeView(view)
    }

    fun getWindowContext(context: Context, displayId: Int): Context {
        val defaultDisplay = displayManager.getDisplay(displayId)
            ?: throw IllegalArgumentException("Display $displayId not found")
        val displayContext = context.createDisplayContext(defaultDisplay)

        return displayContext.createWindowContext(WindowManager.LayoutParams.TYPE_SCREENSHOT, null)
    }

    fun getWindowManager(displayContext: Context): WindowManager {
        return displayContext.getSystemService(WindowManager::class.java)
    }

    private class AttachStateChangeListener(private val metrics: WindowMetrics) :
        View.OnAttachStateChangeListener {
        override fun onViewAttachedToWindow(v: View) {
            v.removeOnAttachStateChangeListener(this)

            val bounds = metrics.bounds
            val navBarInset = metrics.windowInsets.getInsets(
                WindowInsets.Type.navigationBars()
            )

            val touchableRegion = Region(
                navBarInset.left,
                navBarInset.top,
                bounds.width() - navBarInset.right,
                bounds.height() - navBarInset.bottom
            )
            checkNotNull(v.rootSurfaceControl).setTouchableRegion(touchableRegion)
        }

        override fun onViewDetachedFromWindow(v: View) {}
    }
}
