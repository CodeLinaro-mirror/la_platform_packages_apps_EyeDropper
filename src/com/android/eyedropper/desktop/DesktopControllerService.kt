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

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.os.Binder
import android.os.IBinder
import android.util.Log
import android.view.WindowManager
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.LifecycleService
import androidx.lifecycle.SAVED_STATE_REGISTRY_OWNER_KEY
import androidx.lifecycle.VIEW_MODEL_STORE_OWNER_KEY
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.enableSavedStateHandles
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.lifecycle.viewmodel.CreationExtras
import androidx.lifecycle.viewmodel.MutableCreationExtras
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.android.eyedropper.EyeDropperController
import com.android.eyedropper.ui.desktop.DesktopSelectColorOverlay
import com.android.eyedropper.ui.desktop.DesktopViewModel
import com.android.eyedropper.util.InputHelper
import com.android.eyedropper.util.WindowHelper
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.reflect.KClass
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.launch

private const val TAG = "DesktopController" // DesktopControllerService too long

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
    private var abortMainActivityCallback: (() -> Unit)? = null
    private var hasOverlayShown = false
    private lateinit var windowContext: Context
    private lateinit var windowManager: WindowManager

    // ViewModelStoreOwner implementation
    private val _viewModelStore = ViewModelStore()
    override val viewModelStore: ViewModelStore
        get() = _viewModelStore

    // SavedStateRegistryOwner implementation
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    override val savedStateRegistry: SavedStateRegistry
        get() = savedStateRegistryController.savedStateRegistry

    private lateinit var viewModel: DesktopViewModel

    /**
     * Custom ViewModelFactory to construct [DesktopViewModel] with SavedStateHandle.
     * Necessary because there is no built-in method to pull a ViewModel into a Service.
     */
    private inner class DesktopViewModelFactory : ViewModelProvider.Factory {
        override fun <T : ViewModel> create(modelClass: KClass<T>, extras: CreationExtras): T {
            val savedStateHandle = extras.createSavedStateHandle()
            return DesktopViewModel(
                savedStateHandle,
                this@DesktopControllerService.inputHelper
            ) as T
        }
    }

    lateinit var deferredScreenshotBitmap: Deferred<Bitmap>

    // LocalBinder to communicate with Activity client, which will always run in the same process.
    private val binder = LocalBinder()
    inner class LocalBinder : Binder() {
        fun getService(): DesktopControllerService = this@DesktopControllerService
    }

    override fun onBind(intent: Intent): IBinder {
        Log.d(TAG, "onBind called")
        super.onBind(intent)
        return binder
    }

    override fun onCreate() {
        Log.d(TAG, "onCreate called")
        super.onCreate()
        enableSavedStateHandles()

        savedStateRegistryController.run {
            performAttach() // Connect registry to the lifecycle
            performRestore(null)
        }

        windowContext = windowHelper.getWindowContext(this)
        windowManager = windowHelper.getWindowManager(windowContext)

        selectColorView = ComposeView(windowContext).apply {
            setViewTreeLifecycleOwner(this@DesktopControllerService)
            setViewTreeViewModelStoreOwner(this@DesktopControllerService)
            setViewTreeSavedStateRegistryOwner(this@DesktopControllerService)
        }

        val extras = MutableCreationExtras().apply {
            this[SAVED_STATE_REGISTRY_OWNER_KEY] = this@DesktopControllerService
            this[VIEW_MODEL_STORE_OWNER_KEY] = this@DesktopControllerService
            this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] = application
        }
        viewModel = ViewModelProvider(
            viewModelStore,
            DesktopViewModelFactory(),
            extras,
        )[DesktopViewModel::class.java]
    }

    // TODO: b/438271594 - Make configuration changes launch fresh screenshot
    // This is a temporary remediation that just aborts the request on configuration change.
    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        Log.d(TAG, "onConfigurationChanged called, newConfig: $newConfig")
        abortMainActivityCallback?.invoke()
    }

    override fun onDestroy() {
        Log.d(TAG, "onDestroy called")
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

        lifecycleScope.launch {
            try {
                val screenshotBitmap = deferredScreenshotBitmap.await()
                Log.d(
                    TAG,
                    "Received " +
                        "${screenshotBitmap.width} x ${screenshotBitmap.height} screenshot"
                )
                val wrappedOnSelectColor = { colorInt: Int ->
                    removeUiOverlay()
                    onSelectColor(colorInt)
                }
                val wrappedOnAbort = {
                    removeUiOverlay()
                    onAbort()
                }

                viewModel.initialize(screenshotBitmap, wrappedOnSelectColor, wrappedOnAbort)
                inputDeviceListener.initialize(wrappedOnAbort)
                abortMainActivityCallback = wrappedOnAbort

                selectColorView.setContent {
                    DesktopSelectColorOverlay(viewModel)
                }
                windowHelper.addFocusedTransparentOverlay(windowManager, selectColorView)
                inputHelper.registerInputDeviceListener(inputDeviceListener)
            } catch (e: Exception) {
                Log.d(TAG, "Error adding ComposeView to WindowManager", e)
            }
        }
    }

    override fun removeUiOverlay() {
        Log.d(TAG, "hasOverlayShown = $hasOverlayShown, removeUIOverlay called")
        if (!hasOverlayShown) return
        hasOverlayShown = false

        try {
            windowHelper.removeView(windowManager, selectColorView)
            inputHelper.unregisterInputDeviceListener(inputDeviceListener)
        } catch (e: Exception) {
            Log.d(TAG, "Error removing ComposeView from WindowManager", e)
        }
    }
}
