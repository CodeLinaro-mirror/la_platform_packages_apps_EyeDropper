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
import androidx.annotation.StringRes
import androidx.annotation.VisibleForTesting
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.KeyboardArrowLeft
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.PaintingStyle
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerIcon
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.input.pointer.pointerHoverIcon
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntSize
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.eyedropper.R
import com.android.eyedropper.ui.utils.LONG_PRESS_MOVE_PX
import com.android.eyedropper.ui.utils.ReticleDimensions
import com.android.eyedropper.ui.utils.ReticleDirection
import com.android.eyedropper.ui.utils.ReticleDirectionButton
import com.android.eyedropper.ui.utils.ReticleProps
import com.android.eyedropper.ui.utils.calculateShortestAngleDifference
import com.android.eyedropper.ui.utils.getArrowPositionAroundCenter
import com.android.eyedropper.ui.utils.getHandleCenterOffset
import com.android.eyedropper.ui.utils.getReticleDrawProps
import com.android.eyedropper.util.InputMode
import com.android.eyedropper.util.getInputMode
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object TouchscreenReticleTestTags {
    const val CANVAS = "canvas"
    const val HEX_COLOR_TEXT = "hexColorText"
    const val ARROW_BUTTONS_OVERLAY = "arrowButtonsOverlay"
    const val APPLY_BUTTON = "apply"
    const val CANCEL_BUTTON = "cancel"
    const val UP_BUTTON = "up"
    const val DOWN_BUTTON = "down"
    const val LEFT_BUTTON = "left"
    const val RIGHT_BUTTON = "right"
}

private data class ArrowInfo(
    val direction: ReticleDirectionButton,
    val icon: ImageVector,
    @param:StringRes val contentDescriptionRes: Int,
    val testTag: String
)

/**
 * Displays the cursor tracking graphic.
 *
 * This Composable displays/handles:
 * (1) The reticle which tracks the cursor over the screenshot.
 * (2) Input events for updating the cursor position.
 *
 * This Composable is responsible for updating `TouchscreenViewModel#bitmapPointerPosition`
 *
 * A canvas is used for the same reasons detailed in [DesktopSelectColorOverlay]
 *
 * A visual/logical replica (in Compose) of:
 * `j/c/g/android/apps/accessibility/auditor/ui/picker/ScreenshotWithReticleFragment`
 */
@Composable
fun TouchscreenReticle(
    modifier: Modifier = Modifier,
    viewModel: TouchscreenViewModel,
    onDispatchKeyEvent: (android.view.KeyEvent) -> Boolean = { false },
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val view = LocalView.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val bitmapPointerPosition by viewModel.bitmapPointerPosition.collectAsStateWithLifecycle()
    val screenshotBitmap by viewModel.imageBitmap.collectAsStateWithLifecycle()

    val imageBitmap = screenshotBitmap ?: return // Recompose until resources are available
    val bitmapSize = IntSize(imageBitmap.width, imageBitmap.height)
    val drawProps = getReticleDrawProps(density)
    viewModel.setReticleDimensions(drawProps.dimensions)

    val magnifiedPatchNumPx = drawProps.config.magnifiedPatchNumPx

    require(
        imageBitmap.width >= magnifiedPatchNumPx &&
                imageBitmap.height >= magnifiedPatchNumPx
    ) {
        "ScreenshotBitmap must be at least ${magnifiedPatchNumPx}x$magnifiedPatchNumPx " +
                "to draw the reticle, " + "but received ${imageBitmap.width}x${imageBitmap.height}"
    }

    val animatedAngle = remember { Animatable(uiState.reticleDirection.toAngle()) }
    AnimateReticleAngle(
        reticleDirection = uiState.reticleDirection,
        animatedAngle = animatedAngle
    )

    val handleCenter =
        bitmapPointerPosition +
        uiState.reticleStyle.getHandleCenterOffset(drawProps.dimensions.reticleHandleIconSizePx)

    val reticleInnerCircleCenter = getReticleInnerCircleCenter(
        handleCenter = handleCenter,
        dimensions = drawProps.dimensions,
        angle = animatedAngle.value
    )

    val focusRequester: FocusRequester = remember { FocusRequester() }
    val keyMoveAmountPx = integerResource(R.integer.key_move_amount_px).toFloat()

    val androidTransparentIcon = remember { getSystemIcon(context, TYPE_NULL) }
    val transparentCursor = remember { PointerIcon(androidTransparentIcon) }

    val shadowPaint = remember(drawProps) {
        Paint().asFrameworkPaint().apply {
            color = android.graphics.Color.BLACK
            setShadowLayer(
                drawProps.dimensions.reticleShadowRadiusPx,
                0f,
                drawProps.dimensions.reticleShadowDyPx,
                drawProps.config.reticleShadowColor.toArgb()
            )
        }
    }

    // The fullscreen container that receives input and draws the reticle
    Box(modifier = modifier.fillMaxSize()) {
        val contentDescription = stringResource(R.string.color_picker_description)
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag(TouchscreenReticleTestTags.CANVAS)
                .semantics { this.contentDescription = contentDescription }
                .onPreviewKeyEvent { event ->
                    if (onDispatchKeyEvent(event.nativeKeyEvent)) {
                        return@onPreviewKeyEvent true
                    }
                    false
                }
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { _ ->
                            focusRequester.requestFocus()
                            viewModel.updateDragging(true)
                        },
                        onDragEnd = { viewModel.updateDragging(false) },
                        onDragCancel = { viewModel.updateDragging(false) },
                        onDrag = { change: PointerInputChange, displayedDrag: Offset ->
                            change.consume()

                            if (change.type == PointerType.Mouse) {
                                // Mouse/Touchpad: Absolute positioning.
                                val newBitmapPosition = Offset(
                                    change.position.x.coerceIn(
                                        0f,
                                        (bitmapSize.width - 1).toFloat()
                                    ),
                                    change.position.y.coerceIn(
                                        0f,
                                        (bitmapSize.height - 1).toFloat()
                                    )
                                )
                                viewModel.updateBitmapPointerPosition(
                                    newBitmapPosition,
                                    InputMode.POINTER
                                )
                            } else {
                                // Touchscreen: Relative positioning.
                                val newBitmapPosition =
                                    bitmapPointerPosition.convertDragToBitmapPosition(
                                        displayedDrag,
                                        bitmapSize,
                                    )
                                viewModel.updateBitmapPointerPosition(
                                    newBitmapPosition,
                                    InputMode.TOUCHSCREEN
                                )
                            }
                        }
                    )
                }
                .pointerHoverIcon(transparentCursor)
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.first()
                            val inputMode = getInputMode(event.motionEvent) ?: continue

                            val newPos = change.position
                            when (event.type) {
                                PointerEventType.Move -> {
                                    if (inputMode == InputMode.POINTER && !change.pressed) {
                                        focusRequester.requestFocus()
                                        viewModel.updateBitmapPointerPosition(
                                            newPos,
                                            inputMode
                                        )
                                        // Force icon update in case 'Enter' was skipped during
                                        // input switch
                                        if (view.pointerIcon != androidTransparentIcon) {
                                            view.pointerIcon = androidTransparentIcon
                                        }
                                    }
                                }

                                PointerEventType.Enter -> {
                                    viewModel.updateHasCursor(true, inputMode, newPos)
                                }

                                PointerEventType.Press -> {
                                    viewModel.updateHasCursor(true, inputMode, newPos)
                                }
                            }
                        }
                    }
                }
                .pointerInput(uiState.inputMode) {
                    // Choose this over .clickable() because clickable doesn't provide click
                    // location, so this provides slightly higher precision than mousePosition
                    detectTapGestures { offset ->
                        focusRequester.requestFocus()
                        if (uiState.inputMode != InputMode.TOUCHSCREEN) {
                            // Bitmap#getPixel requires Int
                            viewModel.sendColorResult?.invoke()
                        }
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

                                Key.Escape, Key.Back -> {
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
                            viewModel.updateBitmapPointerPosition(
                                bitmapPointerPosition + offset,
                                InputMode.KEYBOARD
                            )
                        }
                    }
                    handled
                }
                // We can only consume hardware events when it's focused
                .focusRequester(focusRequester)
                .focusable()
        ) {
            if (uiState.showReticle) {
                drawTouchscreenReticle(
                    screenshotBitmap = imageBitmap,
                    handleCenter = handleCenter,
                    drawProps = drawProps,
                    bitmapPointerPositionPx = bitmapPointerPosition,
                    reticleAngle = animatedAngle.value,
                    reticleStyle = uiState.reticleStyle,
                    shadowPaint = shadowPaint
                )
            }
        }

        if (uiState.showReticle) {
            val arcRadius =
                ((drawProps.dimensions.reticleInnerCircleSizePx +
                        drawProps.dimensions.reticleRingWidthPx) / 2).roundToInt()
            val keyMoveAmountPx = drawProps.config.keyMoveAmountPx

            val arrowPressHandler = { direction: ReticleDirectionButton, multiplier: Int ->
                val newPosition =
                    bitmapPointerPosition.convertArrowPressToBitmapPosition(
                        direction,
                        keyMoveAmountPx * multiplier
                    )
                viewModel.updateBitmapPointerPosition(newPosition, InputMode.TOUCHSCREEN)
            }

            var controlsSize by remember { mutableStateOf(IntSize.Zero) }
            Controls(
                showButtons = uiState.showControls,
                color = Color(uiState.hoveredColor),
                onApply = viewModel.sendColorResult!!,
                onCancel = viewModel.sendAbortResult!!,
                outlineColor = drawProps.config.additionalOutlineColor,
                modifier = Modifier
                    .align(AbsoluteAlignment.TopLeft)
                    .onSizeChanged { controlsSize = it }
                    .absoluteOffset {
                        calculateControlsOffset(
                            uiState.reticleDirection,
                            reticleInnerCircleCenter,
                            controlsSize,
                            drawProps.dimensions
                        )
                    }
            )

            ArrowButtonsOverlay(
                reticleInnerCircleCenter = reticleInnerCircleCenter,
                arcRadius = arcRadius,
                arrowPressHandler = arrowPressHandler,
                tint = drawProps.config.reticleOutlineColor,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag(TouchscreenReticleTestTags.ARROW_BUTTONS_OVERLAY)
            )
        }
    }
    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }
}

@Composable
private fun ArrowButtonsOverlay(
    modifier: Modifier = Modifier,
    reticleInnerCircleCenter: Offset,
    arcRadius: Int,
    arrowPressHandler: (ReticleDirectionButton, Int) -> Unit,
    tint: Color,
) {
    val arrowButtonInfos =
        listOf(
            ArrowInfo(
                ReticleDirectionButton.UP,
                Icons.Default.KeyboardArrowUp,
                R.string.color_picker_move_up_button_text,
                TouchscreenReticleTestTags.UP_BUTTON
            ),
            ArrowInfo(
                ReticleDirectionButton.DOWN,
                Icons.Default.KeyboardArrowDown,
                R.string.color_picker_move_down_button_text,
                TouchscreenReticleTestTags.DOWN_BUTTON
            ),
            ArrowInfo(
                ReticleDirectionButton.LEFT,
                Icons.Default.KeyboardArrowLeft,
                R.string.color_picker_move_left_button_text,
                TouchscreenReticleTestTags.LEFT_BUTTON
            ),
            ArrowInfo(
                ReticleDirectionButton.RIGHT,
                Icons.Default.KeyboardArrowRight,
                R.string.color_picker_move_right_button_text,
                TouchscreenReticleTestTags.RIGHT_BUTTON
            )
        )

    Box(modifier) {
        arrowButtonInfos.forEach { info ->
            ArrowButton(
                arrowInfo = info,
                reticleInnerCircleCenter = reticleInnerCircleCenter,
                arcRadius = arcRadius,
                onTap = { arrowPressHandler(info.direction, 1) },
                onLongPress = { arrowPressHandler(info.direction, LONG_PRESS_MOVE_PX) },
                tint = tint,
                modifier = Modifier.align(AbsoluteAlignment.TopLeft)
            )
        }
    }
}

@Composable
private fun ArrowButton(
    arrowInfo: ArrowInfo,
    reticleInnerCircleCenter: Offset,
    arcRadius: Int,
    onTap: () -> Unit,
    onLongPress: () -> Unit,
    tint: Color,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val iconButtonSize = dimensionResource(R.dimen.icon_button_size)
    val iconSize = dimensionResource(R.dimen.icon_size)
    Box(
        modifier = modifier
            .size(iconButtonSize)
            .testTag(arrowInfo.testTag)
            .absoluteOffset {
                val position = reticleInnerCircleCenter.getArrowPositionAroundCenter(
                    arrowInfo.direction,
                    (iconButtonSize / 2).toPx().roundToInt(),
                    arcRadius
                )
                IntOffset(position.x.roundToInt(), position.y.roundToInt())
            }
            .clip(CircleShape)
            .combinedClickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onTap,
                onLongClick = onLongPress,
                role = Role.Button
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = arrowInfo.icon,
            contentDescription = stringResource(arrowInfo.contentDescriptionRes),
            modifier = Modifier.size(iconSize),
            tint = tint
        )
    }
}

/**
 * Handles the animation logic for the reticle's rotation based on state changes.
 */
@Composable
fun AnimateReticleAngle(
    reticleDirection: ReticleDirection,
    animatedAngle: Animatable<Float, *>
) {
    val duration = integerResource(R.integer.reticle_animation_duration_ms)
    LaunchedEffect(reticleDirection) {
        val targetAngle = reticleDirection.toAngle()
        val currentAngle = animatedAngle.value

        val diff = calculateShortestAngleDifference(currentAngle, targetAngle)
        val adjustedTarget = currentAngle + diff

        animatedAngle.animateTo(
            targetValue = adjustedTarget,
            animationSpec = tween(durationMillis = duration, easing = FastOutSlowInEasing)
        )
    }
}

/**
 * Calculates the offset for the controls panel based on the reticle's position and direction.
 */
@VisibleForTesting
fun calculateControlsOffset(
    reticleDirection: ReticleDirection,
    reticleInnerCircleCenter: Offset,
    controlsSize: IntSize,
    dimensions: ReticleDimensions
): IntOffset {
    val yPos = if (reticleDirection == ReticleDirection.BOTTOM_LEFT ||
        reticleDirection == ReticleDirection.BOTTOM_RIGHT
    ) {
        // Position below the inner circle
        val innerCircleBottom =
            reticleInnerCircleCenter.y +
                    dimensions.reticleBackgroundWidthPx / 2
        innerCircleBottom + dimensions.controlPanelVerticalOffsetPx
    } else {
        // Position above the inner circle
        val innerCircleTop =
            reticleInnerCircleCenter.y -
                    dimensions.reticleBackgroundWidthPx / 2
        innerCircleTop - controlsSize.height -
                dimensions.controlPanelVerticalOffsetPx
    }

    val centeredX = reticleInnerCircleCenter.x - controlsSize.width / 2
    val halfBgWidth = dimensions.reticleBackgroundWidthPx / 2

    val xPos = when (reticleDirection) {
        ReticleDirection.TOP_LEFT, ReticleDirection.BOTTOM_LEFT -> {
            // Near Right Edge: Align right edges if centered extends too far right
            val maxRight = reticleInnerCircleCenter.x + halfBgWidth
            val currentRight = centeredX + controlsSize.width
            if (currentRight > maxRight) {
                maxRight - controlsSize.width
            } else {
                centeredX
            }
        }
        ReticleDirection.TOP_RIGHT, ReticleDirection.BOTTOM_RIGHT -> {
            // Near Left Edge: Align left edges if centered extends too far left
            val minLeft = reticleInnerCircleCenter.x - halfBgWidth
            if (centeredX < minLeft) {
                minLeft
            } else {
                centeredX
            }
        }
        else -> centeredX
    }

    return IntOffset(
        x = xPos.roundToInt(),
        y = yPos.roundToInt()
    )
}

@Composable
private fun Controls(
    showButtons: Boolean,
    color: Color,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    outlineColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(size = dimensionResource(R.dimen.controls_corner_radius)),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = dimensionResource(R.dimen.controls_shadow_elevation),
        border = BorderStroke(dimensionResource(R.dimen.additional_outline_width), outlineColor)
    ) {
        val padding = dimensionResource(R.dimen.controls_padding_small)
        val paddingLarge = dimensionResource(R.dimen.controls_padding_large)
        val paddingEnd = if (showButtons) padding else paddingLarge
        Row(
            modifier = Modifier
                .padding(start = paddingLarge, end = paddingEnd, top = padding, bottom = padding)
                .heightIn(min = dimensionResource(R.dimen.controls_height)),
            horizontalArrangement = Arrangement.spacedBy(
                dimensionResource(R.dimen.controls_spacer_width_small),
                Alignment.CenterHorizontally
            ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            val hexCode = "%06X".format(Locale.ROOT, color.toArgb() and 0xFFFFFF)
            val colorDescription =
                stringResource(R.string.color_picker_selected_color_description, hexCode)
            Text(
                text = "#$hexCode",
                modifier = Modifier
                    .testTag(TouchscreenReticleTestTags.HEX_COLOR_TEXT)
                    .semantics {
                        contentDescription = colorDescription
                        liveRegion = LiveRegionMode.Polite
                    },
                style = MaterialTheme.typography.titleSmall.copy(
                    fontFamily = FontFamily.Monospace,
                ),
            )

            AnimatedVisibility(
                visible = showButtons,
            ) {
                ControlButtons(onApply, onCancel)
            }
        }
    }
}

@Composable
private fun ControlButtons(
    onApply: () -> Unit,
    onCancel: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FilledIconButton(
            onClick = onCancel,
            modifier = Modifier
                .padding(dimensionResource(R.dimen.controls_padding_small))
                .size(dimensionResource(R.dimen.controls_icon_button_size))
                .testTag(TouchscreenReticleTestTags.CANCEL_BUTTON)
                .focusRing(MaterialTheme.colorScheme.primary)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.color_picker_cancel_button_text),
                modifier = Modifier.size(dimensionResource(R.dimen.controls_icon_size))
            )
        }
        FilledIconButton(
            onClick = onApply,
            modifier = Modifier
                .padding(dimensionResource(R.dimen.controls_padding_small))
                .size(dimensionResource(R.dimen.controls_icon_button_size))
                .testTag(TouchscreenReticleTestTags.APPLY_BUTTON)
                .focusRing(MaterialTheme.colorScheme.primary)
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.color_picker_apply_button_text),
                modifier = Modifier.size(dimensionResource(R.dimen.controls_icon_size))
            )
        }
    }
}

/**
 * Draw reticle with a [drawProps.config.magnifiedPatchNumPx] sized square magnification patch. Its origin
 * is the center of its handle, which is set to track [center]. Its background color reflects the
 * central hovered over pixel. Additionally, four arrow buttons are placed on the reticle for fine
 * movement, which disappear on drag.
 */
private fun DrawScope.drawTouchscreenReticle(
    screenshotBitmap: ImageBitmap,
    handleCenter: Offset,
    drawProps: ReticleProps,
    bitmapPointerPositionPx: Offset,
    reticleAngle: Float,
    reticleStyle: ReticleStyle,
    shadowPaint: android.graphics.Paint
) {
    val dimensions = drawProps.dimensions

    val reticleInnerCircleCenter = getReticleInnerCircleCenter(
        handleCenter = handleCenter,
        dimensions = dimensions,
        angle = reticleAngle
    )

    drawReticleBackground(reticleInnerCircleCenter, reticleAngle, drawProps, shadowPaint)

    drawMagnifiedContent(
        screenshotBitmap,
        bitmapPointerPositionPx,
        reticleInnerCircleCenter,
        drawProps
    )

    drawDraggableHandle(
        reticleStyle = reticleStyle,
        drawProps = drawProps,
        bitmapPointerPositionPx = bitmapPointerPositionPx,
        handleCenter = handleCenter,
        shadowPaint = shadowPaint
    )
}

private fun DrawScope.drawDraggableHandle(
    reticleStyle: ReticleStyle,
    drawProps: ReticleProps,
    bitmapPointerPositionPx: Offset,
    handleCenter: Offset,
    shadowPaint: android.graphics.Paint
) {
    val dimensions = drawProps.dimensions
    val iconSize = dimensions.reticleHandleIconSizePx

    // Draggable handle
    if (reticleStyle == ReticleStyle.Icon) {
        val iconBitmap = drawProps.config.iconBitmap
        val iconTopLeft = Offset(
            bitmapPointerPositionPx.x,
            bitmapPointerPositionPx.y - iconSize
        )
        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                asFrameworkPaint().set(shadowPaint)
                colorFilter = ColorFilter.tint(drawProps.config.reticleShadowColor, BlendMode.SrcIn)
            }
            canvas.drawImage(iconBitmap, iconTopLeft, paint)
        }
        drawImage(iconBitmap, iconTopLeft)
    } else {
        val radiusToHandleStrokeCenter = dimensions.reticleHandleSizePx / 2
        val innerOutlineOffset = dimensions.reticleHandleStrokeWidth / 2 +
            dimensions.reticleHandleInnerOutlineWidth / 2
        val outerOutlineOffset = dimensions.reticleHandleStrokeWidth / 2 +
            dimensions.additionalOutlineWidthPx / 2

        drawIntoCanvas { canvas ->
            val paint = Paint().apply {
                asFrameworkPaint().set(shadowPaint)
                style = PaintingStyle.Stroke
                strokeWidth = dimensions.reticleHandleStrokeWidth
            }
            canvas.drawCircle(handleCenter, radiusToHandleStrokeCenter, paint)
        }

        // Handle inner outline
        drawCircle(
            color = drawProps.config.reticleOutlineColor,
            radius = radiusToHandleStrokeCenter - innerOutlineOffset,
            center = handleCenter,
            style = Stroke(width = dimensions.reticleHandleInnerOutlineWidth)
        )

        // Handle background
        drawCircle(
            color = drawProps.config.reticleBackgroundColor,
            radius = radiusToHandleStrokeCenter,
            center = handleCenter,
            style = Stroke(width = dimensions.reticleHandleStrokeWidth)
        )

        // Handle outer outline
        drawCircle(
            color = drawProps.config.additionalOutlineColor,
            radius = radiusToHandleStrokeCenter + outerOutlineOffset,
            center = handleCenter,
            style = Stroke(width = dimensions.additionalOutlineWidthPx)
        )
    }
}

/**
 * Draws the reticle's background, which is a `RoundRect` (a rectangle with different corner
 * radiuses) that creates a teardrop-like shape. To use it as a pointer, we need to rotate it.
 *
 * The total rotation is a sum of three parts:
 * 1. A 45-degree rotation to turn the square-based shape into a diamond, orienting the
 *    pointy corner correctly relative to the handle.
 * 2. A 90-degree offset to align the drawing canvas's coordinate system (where 0 degrees
 *    is 'up') with the mathematical angles used to calculate the reticle's direction
 *    (where 0 degrees is 'right').
 * 3. The dynamic `reticleAngle` which points the shape in the final direction.
 */
private fun DrawScope.drawReticleBackground(
    reticleInnerCircleCenter: Offset,
    reticleAngle: Float,
    drawProps: ReticleProps,
    shadowPaint: android.graphics.Paint
) {
    val dimensions = drawProps.dimensions
    val rotationDegrees = reticleAngle + 135f // 135f = 45f + 90f

    rotate(
        degrees = rotationDegrees,
        pivot = reticleInnerCircleCenter
    ) {
        val shapeBounds = Rect(
            center = reticleInnerCircleCenter,
            radius = dimensions.reticleBackgroundWidthPx / 2f
        )

        val path = Path().apply {
            addRoundRect(
                RoundRect(
                    rect = shapeBounds,
                    topLeft = CornerRadius(dimensions.reticleBackgroundLargeCornerRadius),
                    topRight = CornerRadius(dimensions.reticleBackgroundLargeCornerRadius),
                    bottomRight = CornerRadius(dimensions.reticleBackgroundSmallCornerRadius),
                    bottomLeft = CornerRadius(dimensions.reticleBackgroundLargeCornerRadius)
                )
            )
        }

        drawIntoCanvas { canvas ->
            canvas.drawPath(path, Paint().apply { asFrameworkPaint().set(shadowPaint) })
        }

        drawPath(
            path = path,
            color = drawProps.config.reticleBackgroundColor,
        )

        drawPath(
            path = path,
            color = drawProps.config.additionalOutlineColor,
            style = Stroke(width = drawProps.dimensions.additionalOutlineWidthPx)
        )
    }
}

private fun DrawScope.drawMagnifiedContent(
    screenshotBitmap: ImageBitmap,
    bitmapPointerPositionPx: Offset,
    reticleInnerCircleCenter: Offset,
    drawProps: ReticleProps
) {
    val dimensions = drawProps.dimensions
    val config = drawProps.config
    val magnifiedPatchNumPx = config.magnifiedPatchNumPx
    val magnifiedPixelSize = dimensions.reticleInnerCircleSizePx / magnifiedPatchNumPx

    val reticleInnerCircleTopLeft = Offset(
        reticleInnerCircleCenter.x - dimensions.reticleInnerCircleSizePx / 2,
        reticleInnerCircleCenter.y - dimensions.reticleInnerCircleSizePx / 2
    )
    val reticleInnerCircleSize = Size(
        dimensions.reticleInnerCircleSizePx,
        dimensions.reticleInnerCircleSizePx
    ).roundToIntSize()

    val innerCirclePath = Path().apply {
        addOval(
            Rect(
                center = reticleInnerCircleCenter,
                radius = dimensions.reticleInnerCircleSizePx / 2
            ),
        )
    }
    clipPath(innerCirclePath) {
        val patchRadius = magnifiedPatchNumPx / 2
        val magnifiedPatchTopLeft = IntOffset(
            bitmapPointerPositionPx.x.roundToInt() - patchRadius,
            bitmapPointerPositionPx.y.roundToInt() - patchRadius
        )
        val magnifiedPatchSize = IntSize(magnifiedPatchNumPx, magnifiedPatchNumPx)
        // 1) Apply a base background color that is visible when our magnified patch is not full;
        // i.e. at edges where reticle will display a half patch
        drawCircle(
            color = config.containerColor,
            radius = dimensions.reticleInnerCircleSizePx / 2f,
            center = reticleInnerCircleCenter,
        )
        // 2) Draw square patch
        drawImage(
            image = screenshotBitmap,
            srcOffset = magnifiedPatchTopLeft,
            srcSize = magnifiedPatchSize,
            dstOffset = reticleInnerCircleTopLeft.round(),
            dstSize = reticleInnerCircleSize,
            filterQuality = FilterQuality.None // remove blur
        )
        // 3) Inner circle outline
        drawPath(
            path = innerCirclePath,
            color = config.reticleOutlineColor,
            style = Stroke(width = dimensions.reticleInnerCircleOutlineWidth)
        )

        drawPixelGridAndCenterHighlight(
            magnifiedPixelSize,
            reticleInnerCircleTopLeft,
            reticleInnerCircleCenter,
            drawProps
        )
    }
}

private fun DrawScope.drawPixelGridAndCenterHighlight(
    magnifiedPixelSize: Float,
    reticleInnerCircleTopLeft: Offset,
    reticleInnerCircleCenter: Offset,
    drawProps: ReticleProps
) {
    val dimensions = drawProps.dimensions
    val config = drawProps.config

    // Pixel borders
    for (i in 1 until config.magnifiedPatchNumPx) {
        val lineOffset = i * magnifiedPixelSize
        // Vertical lines
        drawLine(
            color = config.reticleOutlineColor,
            start = Offset(reticleInnerCircleTopLeft.x + lineOffset, reticleInnerCircleTopLeft.y),
            end = Offset(
                reticleInnerCircleTopLeft.x + lineOffset,
                reticleInnerCircleTopLeft.y + (dimensions.reticleInnerCircleSizePx)
            ),
            strokeWidth = dimensions.reticlePixelBorderWidth
        )
        // Horizontal lines
        drawLine(
            color = config.reticleOutlineColor,
            start = Offset(reticleInnerCircleTopLeft.x, reticleInnerCircleTopLeft.y + lineOffset),
            end = Offset(
                reticleInnerCircleTopLeft.x + (dimensions.reticleInnerCircleSizePx),
                reticleInnerCircleTopLeft.y + lineOffset
            ),
            strokeWidth = dimensions.reticlePixelBorderWidth
        )
    }

    // Center pixel highlight
    val centerPixelTopLeft = Offset(
        reticleInnerCircleCenter.x - magnifiedPixelSize / 2f,
        reticleInnerCircleCenter.y - magnifiedPixelSize / 2f
    )
    drawRoundRect(
        color = config.reticleOutlineColor,
        topLeft = centerPixelTopLeft,
        size = Size(magnifiedPixelSize, magnifiedPixelSize),
        cornerRadius = CornerRadius(dimensions.reticleCenterPixelHighlightCornerRadius),
        style = Stroke(width = dimensions.reticleCenterPixelHighlightStrokeWidth)
    )
}

/**
 * Takes [this] + [displayedDelta] in display space and returns it as an offset in the bitmap space.
 */
private fun Offset.convertDragToBitmapPosition(
    displayedDelta: Offset,
    bitmapSize: IntSize,
): Offset {
    val newBitmapPosition = this + displayedDelta
    return Offset(
        newBitmapPosition.x.coerceIn(0f, (bitmapSize.width - 1).toFloat()),
        newBitmapPosition.y.coerceIn(0f, (bitmapSize.height - 1).toFloat()),
    )
}

/**
 * Returns [this] offset by [moveAmountPx] in the correct direction, within the bitmap space.
 */
private fun Offset.convertArrowPressToBitmapPosition(
    direction: ReticleDirectionButton,
    moveAmountPx: Int = 1,
): Offset {
    val bitmapOffset = when (direction) {
        ReticleDirectionButton.UP -> Offset(0f, -moveAmountPx.toFloat())
        ReticleDirectionButton.DOWN -> Offset(0f, moveAmountPx.toFloat())
        ReticleDirectionButton.LEFT -> Offset(-moveAmountPx.toFloat(), 0f)
        ReticleDirectionButton.RIGHT -> Offset(moveAmountPx.toFloat(), 0f)
    }
    return this + bitmapOffset
}

/**
 * Calculates the center of the reticle's inner circle based on the handle's position and the
 * reticle's angle.
 */
@VisibleForTesting
fun getReticleInnerCircleCenter(
    handleCenter: Offset,
    dimensions: ReticleDimensions,
    angle: Float
): Offset {
    // The fixed distance from the center of the handle to the center of the inner circle.
    val halfDiagonal = dimensions.reticleBackgroundWidthPx * sqrt(2f) / 2f
    val distanceToCircle =
        halfDiagonal + dimensions.handleMarginTopPx + dimensions.reticleHandleSizePx / 2

    // Calculate the position of the inner circle's center.
    val angleInRadians = Math.toRadians(angle.toDouble())
    val circleCenterX =
        handleCenter.x + distanceToCircle * cos(angleInRadians).toFloat()
    val circleCenterY =
        handleCenter.y + distanceToCircle * sin(angleInRadians).toFloat()
    return Offset(circleCenterX, circleCenterY)
}

private fun Modifier.focusRing(color: Color) = composed {
    var isFocused by remember { mutableStateOf(false) }
    val res = LocalContext.current.resources

    val strokeWidthPx = res.getDimension(R.dimen.focus_ring_stroke_width)
    val insetPx = res.getDimension(R.dimen.focus_ring_inset)
    val buttonRadiusPx = res.getDimension(R.dimen.controls_icon_button_size) / 2f

    this
        .onFocusChanged { isFocused = it.isFocused }
        .drawWithContent {
            drawContent()
            if (isFocused) {
                val radius = buttonRadiusPx + insetPx + strokeWidthPx / 2f
                drawCircle(
                    color = color,
                    radius = radius,
                    style = Stroke(width = strokeWidthPx)
                )
            }
        }
}
