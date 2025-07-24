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

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.android.eyedropper.R
import kotlin.math.roundToInt

object SelectColorOverlayTestTags {
    const val SELECTION_WINDOW = "selection_window"
    const val RETICLE = "reticle"
}

/**
 * Main color selection UI:
 *  (1) Transparent fullscreen box that bounds limits of input listeners
 *  (2) Reticle graphic that follows the mouse cursor
 */
@Composable
fun SelectColorOverlay(
    onSelectColor: (Int, Int) -> Unit,
    onAbort: () -> Unit,
    reticleDiameter: Dp = 100.dp,
    keyMoveAmount: Dp = 15.dp,
) {
    var pointerPos: Offset by remember { mutableStateOf(Offset(0f, 0f)) }
    val focusRequester: FocusRequester = remember { FocusRequester() }
    // Flag to guard against rendering reticle prior to mouse movement.
    // without this, the user will see the reticle momentarily appear at (0, 0) before movement
    var initFlag by remember { mutableStateOf(false) }
    val moveAmountPx = with(LocalDensity.current) { keyMoveAmount.toPx() }

    // (1) The fullscreen container representing the region that receives input
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Transparent)
            .testTag(SelectColorOverlayTestTags.SELECTION_WINDOW)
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
                    onSelectColor(offset.x.toInt(), offset.y.toInt())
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
                                onSelectColor(currX.toInt(), currY.toInt())
                                handled = true
                            }
                            Key.Escape -> {
                                onAbort()
                                handled = true
                            }
                        }
                    }
                    // (b) Handle direction arrows for accessibility, ignore all else.
                    // KeyDown is able to detect holding keys down
                    KeyEventType.KeyDown -> {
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
            .focusRequester(focusRequester) // we can only consume hardware events when it's focused
            .focusable()
    ) {
        // (2) The actual reticle graphic that observes the cursor position
        if (initFlag) {
            Reticle(reticleDiameter) { pointerPos }
        }
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}

@Composable
fun Reticle(diameterDp: Dp, mousePositionProvider: () -> Offset) {
    // Implements "Defer reads as long as possible" optimization on Jetpack "Follow best practices"
    // to avoid recomposition of container box on mouse movement.
    val diameterPx = with(LocalDensity.current) { diameterDp.toPx() }
    val radiusPx = diameterPx / 2
    val position = mousePositionProvider()
    Box(
        modifier = Modifier
            .offset {
                IntOffset(
                    (position.x - radiusPx).roundToInt(),
                    (position.y - radiusPx).roundToInt()
                )
            }
            .testTag(SelectColorOverlayTestTags.RETICLE)
            .size(diameterDp)
    ) {
        Image(
            painter = painterResource(id = R.drawable.reticle),
            contentDescription = "reticle",
            modifier = Modifier.fillMaxSize()
        )
    }
}
