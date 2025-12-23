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

import android.view.PointerIcon.TYPE_NULL
import android.view.PointerIcon.getSystemIcon
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.eyedropper.R
import com.android.eyedropper.ui.touchscreen.TouchscreenViewModel
import com.android.eyedropper.ui.utils.ComposableDrawableLoader.drawableToBitmap
import kotlin.math.roundToInt

const val TAG = "DesktopOverlay"

object DesktopOverlayTestTags {
    const val SELECTION_WINDOW = "selection_window"
}

/**
 * Main Desktop color selection UI:
 *  (1) Transparent fullscreen box that receives input events
 *  (2) Reticle graphic that follows the mouse cursor
 *  (3) Zoomed in 9x9 pixel patch at cursor
 *  (4) Default mouse cursor disappears
 *
 *  This Composable is responding for updating `DesktopViewModel#bitmapPointerPosition`, and calling
 *  `DesktopViewModel.sendColorResult` on click/Enter and `DesktopViewModel.SendAbortResult` on ESC.
 *
 *  Chose Canvas b/c more performant than higher-level APIs such as Box, as Canvas#drawImage is
 *  optimized for drawing chunks out of a Bitmap. This minimizes the number of composable nodes for
 *  Compose runtime to manage (compared to a more natural approach such as Box with two images).
 *
 *  This UI supports multi-display and will be instantiated for each display. Each
 *  DesktopSelectColorOverlay has no knowledge of one another. It's only responsible for listening
 *  for inputs and displaying the reticle if the cursor enters.
 */
@Composable
fun DesktopSelectColorOverlay(viewModel: TouchscreenViewModel) {
    val context = LocalContext.current
    val density = LocalDensity.current

    val bitmapPointerPosition by viewModel.bitmapPointerPosition.collectAsStateWithLifecycle()
    val screenshotBitmap by viewModel.imageBitmap.collectAsStateWithLifecycle()
    val hasCursor by viewModel.hasCursor.collectAsStateWithLifecycle()

    // Recompose until resources are available
    val imageBitmap: ImageBitmap = screenshotBitmap ?: return

    val reticleDiameterDp = dimensionResource(R.dimen.reticle_size)
    val magnifiedPatchNumPx = integerResource(R.integer.desktop_magnified_patch_num_px)
    val keyMoveAmountPx = integerResource(R.integer.key_move_amount_px).toFloat()

    require(
        imageBitmap.width >= magnifiedPatchNumPx &&
                imageBitmap.height >= magnifiedPatchNumPx
    ) { "ScreenshotBitmap must be at least ${magnifiedPatchNumPx}x$magnifiedPatchNumPx " +
            "to draw the reticle, " +
            "but received ${imageBitmap.width}x${imageBitmap.height}" }

    val reticleBitmap: ImageBitmap = drawableToBitmap(R.drawable.desktop_reticle)
    val reticleSizePx = with(density) { reticleDiameterDp.toPx() }

    val focusRequester: FocusRequester = remember { FocusRequester() }
    val transparentCursor = remember { PointerIcon(getSystemIcon(context, TYPE_NULL)) }

    // (1) The fullscreen container representing the region that receives input
    Canvas(
        modifier = Modifier
            .pointerHoverIcon(transparentCursor)
            .fillMaxSize()
            .background(Color.Transparent)
            .testTag(DesktopOverlayTestTags.SELECTION_WINDOW)
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val newPos = event.changes.first().position
                        when (event.type) {
                            PointerEventType.Move -> {
                                viewModel.updateBitmapPointerPosition(newPos)
                            }
                            PointerEventType.Enter -> {
                                viewModel.updateHasCursor(true)
                            }
                            PointerEventType.Exit -> {
                                viewModel.updateHasCursor(false)
                            }
                        }
                    }
                }
            }
            .pointerInput(Unit) {
                // Choose this over .clickable() because clickable doesn't provide click
                // location, so this provides slightly higher precision than mousePosition
                detectTapGestures { offset ->
                    // Bitmap#getPixel requires Int
                    viewModel.sendColorResult?.invoke()
                }
            }
            .onKeyEvent { keyEvent ->
                var handled = false // Scope must return bool on whether event consumed or not
                when (keyEvent.type) {
                    // (a) Handle single click (KeyUp) on ESC -> Abort EyeDropper
                    KeyEventType.KeyUp -> {
                        when (keyEvent.key) {
                            Key.Enter -> {
                                viewModel.sendColorResult?.invoke()
                                handled = true
                            }
                            Key.Escape -> {
                                viewModel.sendAbortResult?.invoke()
                                handled = true
                            }
                        }
                    }
                    // (b) Handle direction arrows for accessibility, ignore all else.
                    // Move 1 px on tap, accelerate on hold
                    KeyEventType.KeyDown -> {
                        var moveAmountPx = keyMoveAmountPx
                        val repeatCount = keyEvent.nativeKeyEvent.repeatCount
                        if (repeatCount > 0) {
                            val multiplier = (repeatCount * 0.5f).coerceIn(1f, 15f)
                            moveAmountPx = (keyMoveAmountPx * multiplier)
                        }
                        var offset = Offset.Zero
                        when (keyEvent.key) {
                            Key.DirectionUp -> {
                                offset = Offset(0f, -moveAmountPx)
                                handled = true
                            }
                            Key.DirectionDown -> {
                                offset = Offset(0f, moveAmountPx)
                                handled = true
                            }
                            Key.DirectionLeft -> {
                                offset = Offset(-moveAmountPx, 0f)
                                handled = true
                            }
                            Key.DirectionRight -> {
                                offset = Offset(moveAmountPx, 0f)
                                handled = true
                            }
                        }
                        viewModel.updateBitmapPointerPosition(bitmapPointerPosition + offset)
                    }
                }
                handled
            }
            .focusRequester(focusRequester) // We can only consume hardware events when it's focused
            .focusable()
    ) {
        // (2) The actual reticle graphic + magnified view that observe the cursor position
        if (hasCursor) {
            drawMagnifyReticle(
                imageBitmap,
                reticleBitmap,
                reticleSizePx,
                magnifiedPatchNumPx
            ) { bitmapPointerPosition }
        }
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}

fun DrawScope.drawMagnifyReticle(
    screenshotBitmap: ImageBitmap,
    reticleBitmap: ImageBitmap,
    canvasSizePx: Float,
    magnifiedPatchNumPx: Int,
    mousePositionProvider: () -> Offset
) {
    val positionPx = mousePositionProvider()

    // (1) Specify and sample 9x9 pixel patch from screenshot bitmap to create magnification effect
    val magnifiedPatchRadiusPx = magnifiedPatchNumPx / 2.0f
    // Ensure patch is in bounds
    val clampedX = positionPx.x.coerceIn(
        magnifiedPatchRadiusPx,
        screenshotBitmap.width - magnifiedPatchRadiusPx
    )
    val clampedY = positionPx.y.coerceIn(
        magnifiedPatchRadiusPx,
        screenshotBitmap.height - magnifiedPatchRadiusPx
    )
    val clampedPositionPx = IntOffset(
        (clampedX - magnifiedPatchRadiusPx).roundToInt(),
        (clampedY - magnifiedPatchRadiusPx).roundToInt()
    )
    val patchSizePx = IntSize(magnifiedPatchNumPx, magnifiedPatchNumPx)

    // (2) Specify the offset location to place the patch at
    val destinationSize = IntSize(canvasSizePx.roundToInt(), canvasSizePx.roundToInt())
    val destinationTopLeft = IntOffset(
        x = (positionPx.x - canvasSizePx / 2f).roundToInt(),
        y = (positionPx.y - canvasSizePx / 2f).roundToInt(),
    )
    // (3) Draw magnified patch + reticle and clip it to circle shape
    val circlePath = Path().apply {
        addOval(Rect(positionPx, canvasSizePx / 2f))
    }
    clipPath(circlePath) {
        // (a) Magnified 9x9 patch
        drawImage(
            image = screenshotBitmap,
            srcOffset = clampedPositionPx,
            srcSize = patchSizePx, // 9x9 grid
            dstOffset = destinationTopLeft,
            dstSize = destinationSize,
            filterQuality = FilterQuality.None // Prevent blur
        )
        // (b) Reticle overlay displayed over patch
        drawImage(
            image = reticleBitmap,
            dstOffset = destinationTopLeft,
            dstSize = destinationSize
        )
    }
}
