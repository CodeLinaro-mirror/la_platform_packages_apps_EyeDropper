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

import androidx.annotation.VisibleForTesting
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.round
import androidx.compose.ui.unit.roundToIntSize
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.android.eyedropper.R
import com.android.eyedropper.ui.utils.ARROW_PADDING_PX
import com.android.eyedropper.ui.utils.LONG_PRESS_MOVE_PX
import com.android.eyedropper.ui.utils.ReticleDimensions
import com.android.eyedropper.ui.utils.ReticleDirection
import com.android.eyedropper.ui.utils.ReticleDirectionButton
import com.android.eyedropper.ui.utils.ReticleProps
import com.android.eyedropper.ui.utils.calculateShortestAngleDifference
import com.android.eyedropper.ui.utils.getArrowPositionAroundCenter
import com.android.eyedropper.ui.utils.getReticleDrawProps
import com.android.eyedropper.ui.utils.getReticleTotalBounds
import com.android.eyedropper.ui.utils.isWithinArrow
import java.util.Locale
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

object ScreenshotWithReticleTestTags {
    const val CANVAS = "canvas"
}

/**
 * Subcomponent of [TouchscreenMainScreen] which displays the cursor tracking graphic.
 *
 * This Composable displays/handles:
 * (1) The screenshot, mapped 1:1 to the screen pixels.
 * (2) The reticle which tracks the cursor over the screenshot.
 *
 * This Composable is responding for updating `TouchscreenViewModel#bitmapPointerPosition`
 *
 * A canvas is used for the same reasons detailed in [DesktopSelectColorOverlay]
 *
 * A visual/logical replica (in Compose) of:
 * `j/c/g/android/apps/accessibility/auditor/ui/picker/ScreenshotWithReticleFragment`
 */
@Composable
fun ScreenshotWithReticle(
    modifier: Modifier = Modifier,
    viewModel: TouchscreenViewModel,
) {
    val density = LocalDensity.current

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

    val reticleInnerCircleCenter = getReticleInnerCircleCenter(
        handleCenter = bitmapPointerPosition,
        dimensions = drawProps.dimensions,
        angle = animatedAngle.value
    )

    // The fullscreen container that receives input and draws the screenshot and reticle
    Box(modifier = modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .testTag(ScreenshotWithReticleTestTags.CANVAS)
                .pointerInput(Unit) {
                    detectDragGestures(
                        onDragStart = { displayedOffset ->
                            val totalBounds = getReticleTotalBounds(
                                bitmapPointerPosition,
                                drawProps.dimensions,
                                uiState.reticleDirection
                            )
                            viewModel.updateDragging(totalBounds.contains(displayedOffset))
                        },
                        onDragEnd = { viewModel.updateDragging(false) },
                        onDragCancel = { viewModel.updateDragging(false) },
                        onDrag = { change: PointerInputChange, displayedDrag: Offset ->
                            if (uiState.isDragging) {
                                change.consume()
                                val newBitmapPosition =
                                    bitmapPointerPosition.convertDragToBitmapPosition(
                                        displayedDrag,
                                        bitmapSize,
                                    )
                                viewModel.updateBitmapPointerPosition(newBitmapPosition)
                            }
                        }
                    )
                }
                .pointerInput(reticleInnerCircleCenter) {
                    val keyMoveAmountPx = drawProps.config.keyMoveAmountPx
                    detectTapGestures(
                        onTap = { tapPosition -> // Move 1 pixel on tap
                            val newBitmapPosition =
                                bitmapPointerPosition.convertArrowPressToBitmapPosition(
                                    gesturePointerPosition = tapPosition,
                                    bitmapSize = bitmapSize,
                                    drawProps = drawProps,
                                    reticleInnerCircleCenter = reticleInnerCircleCenter,
                                    moveAmountPx = keyMoveAmountPx,
                                )
                            viewModel.updateBitmapPointerPosition(newBitmapPosition)
                        },
                        onLongPress = { pressPosition -> // Move greater amount on long press (not hold)
                            val newBitmapPosition =
                                bitmapPointerPosition.convertArrowPressToBitmapPosition(
                                    gesturePointerPosition = pressPosition,
                                    bitmapSize = bitmapSize,
                                    drawProps = drawProps,
                                    reticleInnerCircleCenter = reticleInnerCircleCenter,
                                    moveAmountPx = keyMoveAmountPx * LONG_PRESS_MOVE_PX,
                                )
                            viewModel.updateBitmapPointerPosition(newBitmapPosition)
                        }
                    )
                }
        ) {
            drawScreenshot(
                screenshotBitmap = imageBitmap,
            )
            drawTouchscreenReticle(
                screenshotBitmap = imageBitmap,
                center = bitmapPointerPosition,
                uiState = uiState,
                drawProps = drawProps,
                bitmapPointerPositionPx = bitmapPointerPosition,
                reticleAngle = animatedAngle.value,
            )
        }

        var controlsSize by remember { mutableStateOf(IntSize.Zero) }
        Controls(
            color = Color(uiState.hoveredColor),
            onApply = viewModel.sendColorResult!!,
            onCancel = viewModel.sendAbortResult!!,
            modifier = Modifier
                .onSizeChanged { controlsSize = it }
                .offset {
                    calculateControlsOffset(
                        uiState.reticleDirection,
                        reticleInnerCircleCenter,
                        controlsSize,
                        drawProps.dimensions
                    )
                }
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
    LaunchedEffect(reticleDirection) {
        val targetAngle = reticleDirection.toAngle()
        val currentAngle = animatedAngle.value

        val diff = calculateShortestAngleDifference(currentAngle, targetAngle)
        val adjustedTarget = currentAngle + diff

        animatedAngle.animateTo(
            targetValue = adjustedTarget,
            animationSpec = spring()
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
                    dimensions.reticleInnerCircleSizePx / 2
        innerCircleBottom + dimensions.controlPanelVerticalOffsetPx
    } else {
        // Position above the inner circle
        val innerCircleTop =
            reticleInnerCircleCenter.y -
                    dimensions.reticleInnerCircleSizePx / 2
        innerCircleTop - controlsSize.height -
                dimensions.controlPanelVerticalOffsetPx
    }

    return IntOffset(
        x = (reticleInnerCircleCenter.x - controlsSize.width / 2).roundToInt(),
        y = yPos.roundToInt()
    )
}

@Composable
private fun Controls(
    color: Color,
    onApply: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .width(dimensionResource(R.dimen.controls_width))
            .height(dimensionResource(R.dimen.controls_height))
            .background(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(size = dimensionResource(R.dimen.controls_corner_radius))
            ),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Spacer(Modifier.width(dimensionResource(R.dimen.controls_spacer_width_small)))
        Text(
            text = "#%06X".format(Locale.ROOT, color.toArgb() and 0xFFFFFF),
            modifier = Modifier
                .width(dimensionResource(R.dimen.controls_text_width))
                .height(dimensionResource(R.dimen.controls_text_height)),
            style = TextStyle(
                fontSize = dimensionResource(R.dimen.static_title_small_size).value.sp,
                lineHeight = dimensionResource(R.dimen.static_title_small_line_height).value.sp,
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight(700),
                color = MaterialTheme.colorScheme.onSurface,
            )
        )
        Spacer(Modifier.width(dimensionResource(R.dimen.controls_spacer_width_large)))
        IconButton(
            onClick = onApply,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.size(dimensionResource(R.dimen.controls_icon_button_size))
        ) {
            Icon(
                imageVector = Icons.Default.Check,
                contentDescription = stringResource(R.string.color_picker_apply_button_text)
            )
        }
        Spacer(Modifier.width(dimensionResource(R.dimen.controls_spacer_width_small)))
        IconButton(
            onClick = onCancel,
            colors = IconButtonDefaults.iconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier.size(dimensionResource(R.dimen.controls_icon_button_size))
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(R.string.color_picker_cancel_button_text)
            )
        }
    }
}

/**
 * Draw [screenshotBitmap] at the top-left corner.
 */
private fun DrawScope.drawScreenshot(
    screenshotBitmap: ImageBitmap,
) {
    drawImage(
        image = screenshotBitmap,
        dstOffset = IntOffset.Zero,
    )
}

/**
 * Draw reticle with a [drawProps.config.magnifiedPatchNumPx] sized square magnification patch. Its origin
 * is the center of its handle, which is set to track [center]. Its background color reflects the
 * central hovered over pixel. Additionally, four arrow buttons are placed on the reticle for fine
 * movement, which disappear on drag.
 */
private fun DrawScope.drawTouchscreenReticle(
    screenshotBitmap: ImageBitmap,
    center: Offset,
    uiState: TouchscreenReticleState,
    drawProps: ReticleProps,
    bitmapPointerPositionPx: Offset,
    reticleAngle: Float,
) {
    val dimensions = drawProps.dimensions
    val bitmaps = drawProps.bitmaps

    val reticleInnerCircleCenter = getReticleInnerCircleCenter(
        handleCenter = center,
        dimensions = dimensions,
        angle = reticleAngle
    )

    drawReticleBackground(reticleInnerCircleCenter, reticleAngle, drawProps)

    drawMagnifiedContent(
        screenshotBitmap,
        bitmapPointerPositionPx,
        reticleInnerCircleCenter,
        drawProps
    )

    // Draggable handle
    drawCircle(
        color = drawProps.config.reticleBackgroundColor,
        radius = dimensions.reticleHandleSizePx / 2,
        center = center,
        style = Stroke(width = dimensions.reticleHandleStrokeWidth)
    )

    // Navigation arrows
    if (!uiState.isDragging) {
        val arcRadius =
            ((dimensions.reticleInnerCircleSizePx + dimensions.reticleRingWidthPx) / 2).roundToInt()
        drawImage(
            image = bitmaps.arrowUpBitmap,
            dstOffset = reticleInnerCircleCenter.getArrowPositionAroundCenter(
                ReticleDirectionButton.UP,
                bitmaps.arrowUpBitmap.width / 2,
                arcRadius
            ).round()
        )
        drawImage(
            image = bitmaps.arrowDownBitmap,
            dstOffset = reticleInnerCircleCenter.getArrowPositionAroundCenter(
                ReticleDirectionButton.DOWN,
                bitmaps.arrowDownBitmap.width / 2,
                arcRadius
            ).round()
        )
        drawImage(
            image = bitmaps.arrowLeftBitmap,
            dstOffset = reticleInnerCircleCenter.getArrowPositionAroundCenter(
                ReticleDirectionButton.LEFT,
                bitmaps.arrowLeftBitmap.width / 2,
                arcRadius
            ).round()
        )
        drawImage(
            image = bitmaps.arrowRightBitmap,
            dstOffset = reticleInnerCircleCenter.getArrowPositionAroundCenter(
                ReticleDirectionButton.RIGHT,
                bitmaps.arrowRightBitmap.width / 2,
                arcRadius
            ).round()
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
    drawProps: ReticleProps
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

        drawPath(
            path = path,
            color = drawProps.config.reticleBackgroundColor,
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
        val patchRadiusPx = magnifiedPatchNumPx / 2.0f

        val magnifiedPatchTopLeft = Offset(
            bitmapPointerPositionPx.x - patchRadiusPx,
            bitmapPointerPositionPx.y - patchRadiusPx
        ).round()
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
 * Detects presses at [gesturePointerPosition] and returns [this] offset by [moveAmountPx] in the
 * correct direction, within the bitmap space.
 */
private fun Offset.convertArrowPressToBitmapPosition(
    gesturePointerPosition: Offset,
    bitmapSize: IntSize,
    drawProps: ReticleProps,
    reticleInnerCircleCenter: Offset,
    moveAmountPx: Int = 1,
): Offset {
    val innerCircleRadius = drawProps.dimensions.reticleInnerCircleSizePx / 2f
    val placementRadius = (innerCircleRadius + ARROW_PADDING_PX).roundToInt()

    val bitmapOffset = when {
        gesturePointerPosition.isWithinArrow(
            ReticleDirectionButton.UP,
            drawProps.bitmaps.arrowUpBitmap,
            reticleInnerCircleCenter,
            placementRadius
        ) -> {
            Offset(0f, -moveAmountPx.toFloat())
        }

        gesturePointerPosition.isWithinArrow(
            ReticleDirectionButton.DOWN,
            drawProps.bitmaps.arrowDownBitmap,
            reticleInnerCircleCenter,
            placementRadius
        ) -> {
            Offset(0f, moveAmountPx.toFloat())
        }

        gesturePointerPosition.isWithinArrow(
            ReticleDirectionButton.LEFT,
            drawProps.bitmaps.arrowLeftBitmap,
            reticleInnerCircleCenter,
            placementRadius
        ) -> {
            Offset(-moveAmountPx.toFloat(), 0f)
        }

        gesturePointerPosition.isWithinArrow(
            ReticleDirectionButton.RIGHT,
            drawProps.bitmaps.arrowRightBitmap,
            reticleInnerCircleCenter,
            placementRadius
        ) -> {
            Offset(moveAmountPx.toFloat(), 0f)
        }

        else -> {
            Offset.Zero
        }
    }
    val newBitmapPosition = this + bitmapOffset
    return Offset(
        newBitmapPosition.x.coerceIn(0f, (bitmapSize.width - 1).toFloat()),
        newBitmapPosition.y.coerceIn(0f, (bitmapSize.height - 1).toFloat()),
    )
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
