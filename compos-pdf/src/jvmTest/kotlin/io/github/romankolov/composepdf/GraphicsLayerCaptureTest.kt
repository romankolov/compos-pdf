/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Guards the central assumption of the capture pipeline: a [GraphicsLayer] recorded through
 * [androidx.compose.ui.graphics.drawscope.record] inside `Modifier.drawWithContent` holds the
 * composable's drawing commands, and can be replayed into an arbitrary canvas afterwards - without
 * ever drawing the content on screen.
 *
 * Using `GraphicsLayer.record(density, layoutDirection, size)` instead of the `DrawScope` extension
 * compiles as well, but records an empty layer: `drawContent()` then draws to the canvas of the
 * surrounding draw pass instead of into the layer.
 */
@OptIn(ExperimentalTestApi::class)
class GraphicsLayerCaptureTest {

    private fun png(canvas: IntSize, layer: GraphicsLayer): ImageBitmap =
        ImageBitmap(canvas.width, canvas.height).also { bitmap ->
            CanvasDrawScope().draw(
                Density(1f),
                LayoutDirection.Ltr,
                Canvas(bitmap),
                Size(canvas.width.toFloat(), canvas.height.toFloat()),
            ) {
                drawLayer(layer)
            }
        }

    @Test
    fun layerRecordsContentWithoutDrawingItOnScreen() = runComposeUiTest {
        var layer: GraphicsLayer? = null
        var recorded = IntSize.Zero
        setContent {
            val context = LocalGraphicsContext.current
            val remembered = remember { context.createGraphicsLayer() }
            layer = remembered
            Box(
                Modifier
                    .size(80.dp, 80.dp)
                    .drawWithContent {
                        recorded = IntSize(size.width.roundToInt(), size.height.roundToInt())
                        remembered.record(size = recorded) {
                            this@drawWithContent.drawContent()
                        }
                    },
            ) {
                Box(Modifier.fillMaxSize().background(Color.Red))
            }
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()

        assertEquals(IntSize(80, 80), recorded)
        val pixels = IntArray(recorded.width * recorded.height)
        png(recorded, layer!!).readPixels(pixels)
        assertEquals(Color.Red.toArgb(), pixels[(recorded.height / 2) * recorded.width + recorded.width / 2])
        assertEquals(pixels.size, pixels.count { it == Color.Red.toArgb() })
    }
}
