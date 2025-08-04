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

package com.android.eyedropper.ui

import android.graphics.Bitmap
import androidx.annotation.DrawableRes
import androidx.appcompat.content.res.AppCompatResources
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import com.android.eyedropper.R
import kotlin.math.roundToInt

object SelectColorOverlayTestTags {
    const val SELECTION_WINDOW = "selection_window"
}

/**
 * Main color selection UI:
 *  (1) Transparent fullscreen box that bounds limits of input listeners
 *  (2) Reticle graphic that follows the mouse cursor
 *  (3) Zoomed in view at cursor
 *
 *  Choose Canvas b/c more performant than higher-level APIs such as Box; Canvas#drawImage is
 *  optimized for drawing chunks out of a Bitmap. Minimize number of composable nodes for Compose
 *  runtime compared to a more natural approach such as Box with two images.
 */
@Composable
fun SelectColorOverlay(
    screenshotBitmap: ImageBitmap,
    onSelectColor: (Int, Int) -> Unit,
    onAbort: () -> Unit,
    keyMoveAmountPx: Float = 1f,
) {
    val reticleDiameterDp = dimensionResource(R.dimen.reticle_size)
    val magnifiedPatchNumPx = integerResource(R.integer.magnified_patch_num_px)
    require(
        screenshotBitmap.width >= magnifiedPatchNumPx &&
                screenshotBitmap.height >= magnifiedPatchNumPx
    ) {
        "ScreenshotBitmap must be at least ${magnifiedPatchNumPx}x$magnifiedPatchNumPx " +
                "to draw the reticle, " +
                "but received ${screenshotBitmap.width}x${screenshotBitmap.height}"
    }
    val reticleBitmap: ImageBitmap = drawableToBitmap(R.drawable.reticle)
    val reticleSizePx = with(LocalDensity.current) { reticleDiameterDp.toPx() / 2 }

    var pointerPos: Offset by remember { mutableStateOf(Offset(0f, 0f)) }
    val focusRequester: FocusRequester = remember { FocusRequester() }
    // Flag to guard against rendering reticle prior to mouse movement.
    // without this, the user will see the reticle momentarily appear at (0, 0) before movement
    var initFlag by remember { mutableStateOf(false) }

    // (1) The fullscreen container representing the region that receives input
    Canvas(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .testTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
            .semantics { contentDescription = SelectColorOverlayTestTags.SELECTION_WINDOW }
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()
                        val newPos = event.changes.first().position
                        if (!initFlag) {
                            initFlag = true
                            pointerPos = newPos
                        } else {
                            when (event.type) {
                                PointerEventType.Move -> {
                                    pointerPos = newPos
                                }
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
                    onSelectColor(offset.x.roundToInt(), offset.y.roundToInt())
                }
            }
            .onKeyEvent { keyEvent ->
                var handled = false // Scope must return bool on whether event consumed or not
                val currX = pointerPos.x
                val currY = pointerPos.y
                when (keyEvent.type) {
                    // (a) Handle single click (KeyUp) on ESC -> Abort EyeDropper
                    KeyEventType.KeyUp -> {
                        when (keyEvent.key) {
                            Key.Enter -> {
                                onSelectColor(currX.roundToInt(), currY.roundToInt())
                                handled = true
                            }
                            Key.Escape -> {
                                onAbort()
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
                        when (keyEvent.key) {
                            Key.DirectionUp -> {
                                pointerPos = pointerPos.copy(y = currY - moveAmountPx)
                                handled = true
                            }
                            Key.DirectionDown -> {
                                pointerPos = pointerPos.copy(y = currY + moveAmountPx)
                                handled = true
                            }
                            Key.DirectionLeft -> {
                                pointerPos = pointerPos.copy(x = currX - moveAmountPx)
                                handled = true
                            }
                            Key.DirectionRight -> {
                                pointerPos = pointerPos.copy(x = currX + moveAmountPx)
                                handled = true
                            }
                        }
                    }
                }
                handled
            }
            .focusRequester(focusRequester) // We can only consume hardware events when it's focused
            .focusable()
    ) {
        // (2) The actual reticle graphic + magnified view that observe the cursor position
        if (initFlag) {
            drawMagnifyReticle(
                screenshotBitmap,
                reticleBitmap,
                reticleSizePx,
                magnifiedPatchNumPx
            ) {
                pointerPos
            }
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
    val magnifiedPatchRadiusPx = magnifiedPatchNumPx / 2.0f
    // (1) Bound selection window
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
    val dstSize = IntSize(canvasSizePx.roundToInt(), canvasSizePx.roundToInt())
    val dstTopLeft = IntOffset(
        x = (positionPx.x - canvasSizePx / 2f).roundToInt(),
        y = (positionPx.y - canvasSizePx / 2f).roundToInt(),
    )
    // (2) Clip magnified patch and reticle to circle shape
    clipPath(Path().apply {
        addOval(Rect(positionPx, canvasSizePx / 2f))
    }) {
        // (a) Magnified patch
        drawImage(
            image = screenshotBitmap,
            srcOffset = clampedPositionPx,
            srcSize = patchSizePx, // 9x9 grid
            dstOffset = dstTopLeft,
            dstSize = dstSize,
            filterQuality = FilterQuality.None // Prevent blur
        )
        // (b) Reticle
        drawImage(
            image = reticleBitmap,
            dstOffset = dstTopLeft,
            dstSize = dstSize
        )
    }
}

// Helper so that reticle is only drawn once
@Composable
fun drawableToBitmap(@DrawableRes drawableId: Int): ImageBitmap {
    val context = LocalContext.current
    return remember(drawableId) {
        val drawable = AppCompatResources.getDrawable(context, drawableId)!!
        val width = drawable.intrinsicWidth
        val height = drawable.intrinsicHeight
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = android.graphics.Canvas(bitmap)
        drawable.setBounds(0, 0, width, height)
        drawable.draw(canvas)
        bitmap.asImageBitmap()
    }
}
