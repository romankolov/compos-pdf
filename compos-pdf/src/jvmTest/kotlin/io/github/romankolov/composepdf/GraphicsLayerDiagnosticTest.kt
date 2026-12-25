/*
 * Copyright 2026 Roman Kolov
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package io.github.romankolov.composepdf

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class GraphicsLayerDiagnosticTest {

    private fun report(name: String, layer: GraphicsLayer, size: IntSize) {
        if (size.width <= 0 || size.height <= 0) {
            println("DIAG $name: empty size $size")
            return
        }
        val bitmap = ImageBitmap(size.width, size.height)
        val canvas = Canvas(bitmap)
        CanvasDrawScope().draw(
            Density(1f),
            LayoutDirection.Ltr,
            canvas,
            androidx.compose.ui.geometry.Size(size.width.toFloat(), size.height.toFloat()),
        ) {
            drawLayer(layer)
        }
        val pixels = IntArray(size.width * size.height)
        bitmap.readPixels(pixels)
        val center = pixels[(size.height / 2) * size.width + size.width / 2]
        val nonWhite = pixels.count { it != 0 && it != -1 }
        println("DIAG $name: size=$size center=0x${center.toUInt().toString(16)} nonWhite=$nonWhite")
    }

    @Test
    fun recordsIntoLayerWithoutDrawingItOnScreen() = runComposeUiTest {
        var layer: GraphicsLayer? = null
        var recorded = IntSize.Zero
        setContent {
            val context = LocalGraphicsContext.current
            val localDensity = LocalDensity.current
            val remembered = remember { context.createGraphicsLayer() }
            layer = remembered
            Box(
                Modifier
                    .testTag("captured")
                    .size(80.dp, 80.dp)
                    .drawWithContent {
                        recorded = IntSize(size.width.roundToInt(), size.height.roundToInt())
                        remembered.record(localDensity, layoutDirection, recorded) {
                            this@drawWithContent.drawContent()
                        }
                    },
            ) {
                Box(Modifier.fillMaxSize().background(Color.Red))
            }
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()
        report("offscreen", layer!!, recorded)
    }

    @Test
    fun recordsIntoLayerAndDrawsItOnScreen() = runComposeUiTest {
        var layer: GraphicsLayer? = null
        var recorded = IntSize.Zero
        setContent {
            val context = LocalGraphicsContext.current
            val localDensity = LocalDensity.current
            val remembered = remember { context.createGraphicsLayer() }
            layer = remembered
            Box(
                Modifier
                    .size(80.dp, 80.dp)
                    .drawWithContent {
                        recorded = IntSize(size.width.roundToInt(), size.height.roundToInt())
                        remembered.record(localDensity, layoutDirection, recorded) {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(remembered)
                    },
            ) {
                Box(Modifier.fillMaxSize().background(Color.Red))
            }
        }
        mainClock.advanceTimeByFrame()
        waitForIdle()
        report("onscreen", layer!!, recorded)
    }
}
