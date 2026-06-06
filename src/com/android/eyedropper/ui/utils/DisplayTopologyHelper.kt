/*
 * Copyright (C) 2026 The Android Open Source Project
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

import android.graphics.RectF
import android.hardware.display.DisplayManager
import android.util.DisplayMetrics
import android.util.Log
import android.util.SparseArray
import android.view.Display
import androidx.compose.ui.geometry.Offset
import androidx.core.util.forEach
import com.android.eyedropper.DisplayComponents
import javax.inject.Inject
import kotlin.math.abs

private const val TAG = "DisplayTopologyHelper"
private const val ADJACENCY_THRESHOLD_DP = 5f

private data class TraversalContext(
    val absoluteBounds: SparseArray<RectF>,
    val sourceDisplayId: Int,
    val sourceBounds: RectF,
    val direction: ReticleDirectionButton,
    val globalX: Float,
    val globalY: Float,
    val componentMap: Map<Int, DisplayComponents>
)

/**
 * Result of a topology lookup.
 */
sealed class TopologyResult {
    data class Found(val displayId: Int, val position: Offset) : TopologyResult()
    data object WallHit : TopologyResult()
    data object Unavailable : TopologyResult()
}

/**
 * Helper class to calculate adjacent display targets using real display topology.
 */
class DisplayTopologyHelper @Inject constructor(
    private val displayManager: DisplayManager
) {
    fun findAdjacentDisplay(
        sourceDisplayId: Int,
        direction: ReticleDirectionButton,
        currentPos: Offset,
        displayIdToDisplayComponentsMapping: Map<Int, DisplayComponents>
    ): TopologyResult {
        return runCatching {
            val topology = displayManager.displayTopology ?: return TopologyResult.Unavailable

            val absoluteBounds = topology.absoluteBounds
            val sourceBounds = absoluteBounds[sourceDisplayId] ?: return TopologyResult.Unavailable

            val sourceDensity = displayManager.getDisplay(sourceDisplayId)?.metrics?.density
            if (sourceDensity == null) {
                Log.e(TAG, "Source display $sourceDisplayId density not found")
                return TopologyResult.Unavailable
            }

            // Current position in global Dp
            val currentGlobalX = sourceBounds.left + currentPos.x / sourceDensity
            val currentGlobalY = sourceBounds.top + currentPos.y / sourceDensity

            val context = TraversalContext(
                absoluteBounds,
                sourceDisplayId,
                sourceBounds,
                direction,
                currentGlobalX,
                currentGlobalY,
                displayIdToDisplayComponentsMapping
            )

            val targetDisplayId = findCandidate(context)

            if (targetDisplayId != Display.INVALID_DISPLAY) {
                calculateTargetPosition(
                    targetDisplayId,
                    absoluteBounds[targetDisplayId],
                    context
                )?.let { targetPos ->
                    return TopologyResult.Found(targetDisplayId, targetPos)
                }
            }

            TopologyResult.WallHit
        }.getOrElse {
            TopologyResult.Unavailable
        }
    }

    private fun findCandidate(context: TraversalContext): Int {
        var candidateId = Display.INVALID_DISPLAY

        context.absoluteBounds.forEach { id, bounds ->
            if (id != context.sourceDisplayId) {
                if (isAdjacent(bounds, context)) {
                    val hasBitmap = context.componentMap[id]
                        ?.touchscreenViewModel?.androidBitmap != null

                    if (hasBitmap) {
                        candidateId = id
                        return@forEach
                    }
                }
            }
        }
        return candidateId
    }

    private fun isAdjacent(targetBounds: RectF, context: TraversalContext): Boolean {
        // targetBounds and context.sourceBounds are in the shared global Dp coordinate system
        // provided by DisplayTopology, so we can meaningfully compare their edges.
        return when (context.direction) {
            ReticleDirectionButton.LEFT ->
                abs(targetBounds.right - context.sourceBounds.left) < ADJACENCY_THRESHOLD_DP &&
                        context.globalY >= targetBounds.top &&
                        context.globalY <= targetBounds.bottom

            ReticleDirectionButton.RIGHT ->
                abs(targetBounds.left - context.sourceBounds.right) < ADJACENCY_THRESHOLD_DP &&
                        context.globalY >= targetBounds.top &&
                        context.globalY <= targetBounds.bottom

            ReticleDirectionButton.UP ->
                abs(targetBounds.bottom - context.sourceBounds.top) < ADJACENCY_THRESHOLD_DP &&
                        context.globalX >= targetBounds.left &&
                        context.globalX <= targetBounds.right

            ReticleDirectionButton.DOWN ->
                abs(targetBounds.top - context.sourceBounds.bottom) < ADJACENCY_THRESHOLD_DP &&
                        context.globalX >= targetBounds.left &&
                        context.globalX <= targetBounds.right
        }
    }

    private fun calculateTargetPosition(
        targetDisplayId: Int,
        targetBounds: RectF,
        context: TraversalContext
    ): Offset? {
        val targetDensity = displayManager.getDisplay(targetDisplayId)?.metrics?.density
        if (targetDensity == null) {
            Log.e(TAG, "Target display $targetDisplayId density not found")
            return null
        }
        val targetBitmap = context.componentMap[targetDisplayId]
            ?.touchscreenViewModel?.androidBitmap ?: return null

        // Map global Dp back to local pixels
        // We clamp to target bitmap bounds
        val relativeX = (context.globalX - targetBounds.left) * targetDensity
        val relativeY = (context.globalY - targetBounds.top) * targetDensity

        val width = (targetBitmap.width - 1).toFloat()
        val height = (targetBitmap.height - 1).toFloat()

        val clampedX = relativeX.coerceIn(0f, width)
        val clampedY = relativeY.coerceIn(0f, height)

        // Adjust for entry edge
        return when (context.direction) {
            ReticleDirectionButton.LEFT -> Offset(width, clampedY)
            ReticleDirectionButton.RIGHT -> Offset(0f, clampedY)
            ReticleDirectionButton.UP -> Offset(clampedX, height)
            ReticleDirectionButton.DOWN -> Offset(clampedX, 0f)
        }
    }

    private val Display.metrics: DisplayMetrics?
        get() {
            val metrics = DisplayMetrics()
            return try {
                getRealMetrics(metrics)
                metrics
            } catch (e: Exception) {
                null
            }
        }
}
