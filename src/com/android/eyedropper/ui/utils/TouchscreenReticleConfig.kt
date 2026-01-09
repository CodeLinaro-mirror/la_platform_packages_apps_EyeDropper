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

package com.android.eyedropper.ui.utils

import androidx.annotation.VisibleForTesting
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.integerResource
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import com.android.eyedropper.R
import com.android.eyedropper.ui.touchscreen.ReticleStyle
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

const val ARROW_PADDING_PX = 20f // Distance from inner circle edge to arrow center
const val ARROW_TOUCH_SLOP_PX = 12f // Expand touch target for easier tapping
const val LONG_PRESS_MOVE_PX = 10

/**
 * The direction of the reticle relative to the handle.
 */
enum class ReticleDirection {
    TOP,
    TOP_LEFT,
    TOP_RIGHT,
    LEFT,
    RIGHT,
    BOTTOM,
    BOTTOM_LEFT,
    BOTTOM_RIGHT;

    fun toAngle(): Float {
        return when (this) {
            TOP -> -90f
            TOP_LEFT -> -135f
            TOP_RIGHT -> -45f
            LEFT -> -180f
            RIGHT -> 0f
            BOTTOM -> 90f
            BOTTOM_LEFT -> 135f
            BOTTOM_RIGHT -> 45f
        }
    }

    fun toAngleInRadians(): Double {
        return Math.toRadians(toAngle().toDouble())
    }
}

enum class ReticleDirectionButton {
    UP, DOWN, LEFT, RIGHT
}

data class ReticleDimensions(
    val reticleBackgroundWidthPx: Float,
    val reticleBackgroundLargeCornerRadius: Float,
    val reticleBackgroundSmallCornerRadius: Float,
    val reticleInnerCircleSizePx: Float,
    val reticleInnerCircleOutlineWidth: Float,
    val reticlePixelBorderWidth: Float,
    val reticleCenterPixelHighlightCornerRadius: Float,
    val reticleCenterPixelHighlightStrokeWidth: Float,
    val reticleHandleStrokeWidth: Float,
    val reticleRingWidthPx: Float,
    val handleMarginTopPx: Float,
    val controlPanelVerticalOffsetPx: Float,
    val controlsHeightPx: Float,
    val reticleHandleSizePx: Float,
    val reticleHandleIconSizePx: Float,
    val reticleShadowRadiusPx: Float,
    val reticleShadowDyPx: Float,
)

data class ReticleConfig(
    val magnifiedPatchNumPx: Int,
    val keyMoveAmountPx: Int,
    val containerColor: Color,
    val reticleOutlineColor: Color,
    val reticleBackgroundColor: Color,
    val reticleShadowColor: Color,
    val iconBitmap: ImageBitmap,
)

// Data class to hold pre-loaded resources and pixel dimensions
data class ReticleProps(
    val dimensions: ReticleDimensions,
    val config: ReticleConfig,
)

// Composable to load and remember ReticleDrawData
@Composable
fun getReticleDrawProps(density: Density): ReticleProps {
    val reticleBackgroundWidthPx = dimensionResource(
        R.dimen.reticle_magnify_view_background_width
    ).toPx(density)
    val reticleBackgroundLargeCornerRadius = dimensionResource(
        R.dimen.reticle_background_large_corner_radius
    ).toPx(density)
    val reticleBackgroundSmallCornerRadius = dimensionResource(
        R.dimen.reticle_background_small_corner_radius
    ).toPx(density)

    val reticleInnerCircleSizePx = dimensionResource(
        R.dimen.reticle_magnify_view_inner_circle_size
    ).toPx(density)
    val reticleInnerCircleOutlineWidth = dimensionResource(
        R.dimen.reticle_inner_circle_outline_width
    ).toPx(density)
    val reticlePixelBorderWidth = dimensionResource(
        R.dimen.reticle_pixel_border_width
    ).toPx(density)
    val reticleCenterPixelHighlightCornerRadius = dimensionResource(
        R.dimen.reticle_center_pixel_highlight_corner_radius
    ).toPx(density)
    val reticleCenterPixelHighlightStrokeWidth = dimensionResource(
        R.dimen.reticle_center_pixel_highlight_stroke_width
    ).toPx(density)
    val reticleHandleStrokeWidth = dimensionResource(
        R.dimen.reticle_handle_stroke_width
    ).toPx(density)
    val reticleRingWidthPx = dimensionResource(
        R.dimen.reticle_magnify_view_outer_ring_width
    ).toPx(density)

    val handleMarginTopPx = dimensionResource(R.dimen.reticle_handle_view_margin_top).toPx(density)

    val containerColor = MaterialTheme.colorScheme.surfaceVariant

    val magnifiedPatchNumPx = integerResource(R.integer.touchscreen_magnified_patch_num_px)
    val keyMoveAmountPx = integerResource(R.integer.key_move_amount_px)
    val controlPanelVerticalOffsetPx = dimensionResource(
        R.dimen.control_panel_vertical_offset
    ).toPx(density)
    val controlsHeightPx = dimensionResource(R.dimen.controls_height).toPx(density)
    val reticleOutlineColor = MaterialTheme.colorScheme.onSurface
    val reticleBackgroundColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val reticleShadowColor = colorResource(R.color.reticle_shadow_color)
    val handleSizePx = dimensionResource(R.dimen.reticle_handle_size).toPx(density)
    val handleIconSizePx = dimensionResource(R.dimen.reticle_handle_icon_size).toPx(density)

    val reticleShadowRadiusPx = dimensionResource(R.dimen.reticle_shadow_radius).toPx(density)
    val reticleShadowDyPx = dimensionResource(R.dimen.reticle_shadow_dy).toPx(density)

    val iconBitmap = ComposableDrawableLoader.drawableToBitmap(R.drawable.ic_eyedropper_icon)

    return remember(density, reticleOutlineColor, reticleBackgroundColor, containerColor) {
        ReticleProps(
            dimensions = ReticleDimensions(
                reticleBackgroundWidthPx = reticleBackgroundWidthPx,
                reticleBackgroundLargeCornerRadius = reticleBackgroundLargeCornerRadius,
                reticleBackgroundSmallCornerRadius = reticleBackgroundSmallCornerRadius,
                reticleInnerCircleSizePx = reticleInnerCircleSizePx,
                reticleInnerCircleOutlineWidth = reticleInnerCircleOutlineWidth,
                reticlePixelBorderWidth = reticlePixelBorderWidth,
                reticleCenterPixelHighlightCornerRadius = reticleCenterPixelHighlightCornerRadius,
                reticleCenterPixelHighlightStrokeWidth = reticleCenterPixelHighlightStrokeWidth,
                reticleHandleStrokeWidth = reticleHandleStrokeWidth,
                reticleRingWidthPx = reticleRingWidthPx,
                handleMarginTopPx = handleMarginTopPx,
                controlPanelVerticalOffsetPx = controlPanelVerticalOffsetPx,
                controlsHeightPx = controlsHeightPx,
                reticleHandleSizePx = handleSizePx,
                reticleHandleIconSizePx = handleIconSizePx,
                reticleShadowRadiusPx = reticleShadowRadiusPx,
                reticleShadowDyPx = reticleShadowDyPx,
            ),
            config = ReticleConfig(
                magnifiedPatchNumPx = magnifiedPatchNumPx,
                keyMoveAmountPx = keyMoveAmountPx,
                containerColor = containerColor,
                reticleOutlineColor = reticleOutlineColor,
                reticleBackgroundColor = reticleBackgroundColor,
                reticleShadowColor = reticleShadowColor,
                iconBitmap = iconBitmap,
            )
        )
    }
}

/**
 * Get coordinates for the rectangular bounding box around the reticle at [displayedPointerPosition]
 */
@VisibleForTesting
fun getReticleTotalBounds(
    displayedPointerPosition: Offset,
    dimensions: ReticleDimensions,
    reticleDirection: ReticleDirection
): Rect {
    val handleBounds = Rect(
        left = displayedPointerPosition.x - dimensions.reticleHandleSizePx / 2,
        top = displayedPointerPosition.y - dimensions.reticleHandleSizePx / 2,
        right = displayedPointerPosition.x + dimensions.reticleHandleSizePx / 2,
        bottom = displayedPointerPosition.y + dimensions.reticleHandleSizePx / 2
    )

    val angle = reticleDirection.toAngleInRadians()

    val distanceFromHandle = dimensions.reticleHandleSizePx / 2 + dimensions.handleMarginTopPx +
            dimensions.reticleBackgroundWidthPx / 2

    val reticleCenterX =
        displayedPointerPosition.x +
                (distanceFromHandle * cos(angle)).toFloat()
    val reticleCenterY =
        displayedPointerPosition.y +
                (distanceFromHandle * sin(angle)).toFloat()

    val reticleBounds = Rect(
        left = reticleCenterX - dimensions.reticleBackgroundWidthPx / 2,
        top = reticleCenterY - dimensions.reticleBackgroundWidthPx / 2,
        right = reticleCenterX + dimensions.reticleBackgroundWidthPx / 2,
        bottom = reticleCenterY + dimensions.reticleBackgroundWidthPx / 2
    )

    return Rect(
        left = min(handleBounds.left, reticleBounds.left),
        top = min(handleBounds.top, reticleBounds.top),
        right = max(handleBounds.right, reticleBounds.right),
        bottom = max(handleBounds.bottom, reticleBounds.bottom)
    )
}

/**
 * Get the top left position the [direction] arrow should be placed
 */
fun Offset.getArrowPositionAroundCenter(
    direction: ReticleDirectionButton,
    itemRadius: Int,
    arcRadius: Int
): Offset {
    val topLeftPos = when (direction) {
        ReticleDirectionButton.UP -> this.copy(y = this.y - arcRadius)
        ReticleDirectionButton.DOWN -> this.copy(y = this.y + arcRadius)
        ReticleDirectionButton.LEFT -> this.copy(x = this.x - arcRadius)
        ReticleDirectionButton.RIGHT -> this.copy(x = this.x + arcRadius)
    }
    return Offset(topLeftPos.x - itemRadius, topLeftPos.y - itemRadius)
}

/**
 * Calculates the shortest angle difference between two angles on a circle. It ensures the rotation
 * is always less than 180 degrees.
 */
fun calculateShortestAngleDifference(currentAngle: Float, targetAngle: Float): Float {
    val diff = targetAngle - currentAngle
    return (diff + 180f).mod(360f) - 180f
}

fun Dp.toPx(density: Density): Float = with(density) { this@toPx.toPx() }

fun ReticleStyle.getHandleCenterOffset(iconSizePx: Float): Offset {
    return if (this == ReticleStyle.Handle) {
        Offset.Zero
    } else {
        Offset(iconSizePx / 2, 0f)
    }
}
