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

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.os.Binder
import android.os.IBinder
import android.util.Log
import android.view.PointerIcon
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.android.eyedropper.EyeDropperController
import com.android.eyedropper.ui.SelectColorOverlay
import com.android.eyedropper.util.InputHelper
import com.android.eyedropper.util.WindowHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

private const val TAG = "DesktopControllerService"

/**
 * Service bound to MainActivity responsible for displaying and managing the Desktop UI.
 *
 * We must extend LifecycleService because Compose runtime must attach to a proper system
 * managed LifecycleOwner. Unlike Activities/Fragments, we must manually do this for a service.
 */
@AndroidEntryPoint(LifecycleService::class)
class DesktopControllerService : Hilt_DesktopControllerService(),
    EyeDropperController,
    ViewModelStoreOwner,
    SavedStateRegistryOwner
{
    @Inject lateinit var inputHelper: InputHelper
    @Inject lateinit var windowHelper: WindowHelper
    @Inject lateinit var inputDeviceListener: DesktopInputDeviceListener

    private lateinit var selectColorView: ComposeView
    private var hasOverlayShown = false

    // ViewModelStoreOwner implementation
    private val _viewModelStore = ViewModelStore()
    override val viewModelStore: ViewModelStore
        get() = _viewModelStore

    // SavedStateRegistryOwner implementation
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    // LocalBinder to communicate with Activity client, which will always run in the same process.
    private val binder = LocalBinder()
    inner class LocalBinder : Binder() {
        fun getService(): DesktopControllerService = this@DesktopControllerService
    }

    override fun onBind(intent: Intent): IBinder {
        super.onBind(intent)
        return binder
    }

    override fun onCreate() {
        super.onCreate()
        savedStateRegistryController.run {
            performAttach() // Connect registry to the lifecycle
            performRestore(null)
        }
        // Init all but UI here to reduce showUiOverlay overhead
        selectColorView = ComposeView(this).apply {
            // (1) Make manual lifecycle implementations available to Compose
            setViewTreeLifecycleOwner(this@DesktopControllerService)
            setViewTreeViewModelStoreOwner(this@DesktopControllerService)
            setViewTreeSavedStateRegistryOwner(this@DesktopControllerService)
            // (2) Make cursor transparent cheaply; ALPHA_8 is just translucency channel
            pointerIcon = PointerIcon.create(
                Bitmap.createBitmap(1, 1, Bitmap.Config.ALPHA_8), 0f, 0f
            )
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        removeUiOverlay()
    }

    /**
     * For responsiveness, force callbacks to immediately remove reticle on select/abort. Flow is:
     * <make selection> -> removeUiOverlay -> MainActivity: sendResult -> finish -> onStop/Destroy
     */
    override fun showUiOverlay(onSelectColor: (Int) -> Unit, onAbort: () -> Unit) {
        Log.d(TAG, "hasOverlayShown = $hasOverlayShown, showUiOverlay called")
        if (hasOverlayShown) return
        hasOverlayShown = true

        val wrappedOnSelectColor = { x: Int, y: Int ->
            removeUiOverlay()
            onSelectColor(getColorAt(x, y))
        }
        val wrappedOnAbort = {
            removeUiOverlay()
            onAbort()
        }

        inputDeviceListener.initialize(wrappedOnAbort)

        try {
            windowHelper.addFocusedTransparentOverlay(selectColorView.apply {
                setContent {
                    // TODO: b/429263139 - Implement magnified view, which is dependent on screenshot
                    SelectColorOverlay(wrappedOnSelectColor, wrappedOnAbort)
                }
            })
            inputHelper.registerInputDeviceListener(inputDeviceListener)
        } catch (e: Exception) {
            Log.d(TAG, "Error adding ComposeView to WindowManager", e)
        }
    }

    override fun removeUiOverlay() {
        Log.d(TAG, "hasOverlayShown = $hasOverlayShown, removeUIOverlay called")
        if (!hasOverlayShown) return
        hasOverlayShown = false

        try {
            selectColorView.pointerIcon = null // Reset to default
            windowHelper.removeView(selectColorView)
            inputHelper.unregisterInputDeviceListener(inputDeviceListener)
        } catch (e: Exception) {
            Log.d(TAG, "Error removing ComposeView from WindowManager", e)
        }
    }

    /**
     * Color retrieval is implemented as a callback chain where (1) the overlay Composable
     * retrieves the click coordinate, (2) the Service retrieves the color, and (3) this
     * MainActivity must send it back and call finish().
     *
     * This function isolates (2).
     */
    private fun getColorAt(x: Int, y: Int): Int {
        // TODO: b/429263139 - Take screenshot and retrieve actual pixel in background thread
        Log.d(TAG, "getColorAt called! sending over ($x, $y)")
        val randomBlue: Int = Color.rgb(0, 0, (1..255).random())
        val colorInt = randomBlue
        return colorInt
    }
}
