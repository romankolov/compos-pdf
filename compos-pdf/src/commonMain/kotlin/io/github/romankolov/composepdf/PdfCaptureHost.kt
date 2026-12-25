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

import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFontFamilyResolver
import androidx.compose.ui.platform.LocalGraphicsContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.romankolov.composepdf.internal.CaptureSession
import io.github.romankolov.composepdf.internal.RecordedContent
import kotlin.math.roundToInt

/**
 * Hosts the composition that [PdfGeneratorState] captures.
 *
 * The host is invisible and does not take part in the layout of the surrounding UI: it lays the
 * content out off-screen at the width of a page body and records it into a vector display list
 * whenever an export asks for it.
 *
 * ```kotlin
 * val generator = rememberPdfGenerator()
 *
 * Column {
 *     PdfCaptureHost(generator) { ReportContent() }
 *     Button(onClick = { scope.launch { generator.export() } }) { Text("Export PDF") }
 * }
 * ```
 *
 * Content that is taller than a page is paged automatically. Lazy lists - which cannot be measured
 * without a viewport - additionally need a [PdfScrollHandle] (see [PdfScrollHandle] overloads for
 * `LazyListState` and `ScrollState`).
 *
 * @param generator the state object that drives the capture.
 * @param modifier modifier applied to the (invisible) host node.
 * @param scrollHandle enables viewport based capturing for lazy lists and other scroll containers.
 * @param content the composition that is turned into a PDF.
 */
@Composable
public fun PdfCaptureHost(
    generator: PdfGeneratorState,
    modifier: Modifier = Modifier,
    scrollHandle: PdfScrollHandle? = null,
    content: @Composable () -> Unit,
) {
    val session = generator.session
    val config = generator.config
    val graphicsContext = LocalGraphicsContext.current
    val layoutDirection = LocalLayoutDirection.current
    val fontFamilyResolver = LocalFontFamilyResolver.current

    val density = remember(config.density) { Density(config.density, fontScale = 1f) }
    val layer: GraphicsLayer = remember(graphicsContext) { graphicsContext.createGraphicsLayer() }
    DisposableEffect(graphicsContext, layer) {
        onDispose { graphicsContext.releaseGraphicsLayer(layer) }
    }

    // Keep the session wired even before side effects run: an export can be triggered from the very
    // first composition pass.
    session.fontFamilyResolver = fontFamilyResolver
    session.scrollHandle = scrollHandle
    SideEffect {
        session.fontFamilyResolver = fontFamilyResolver
        session.scrollHandle = scrollHandle
    }
    DisposableEffect(session) {
        session.onHostAttached()
        onDispose { session.onHostDetached() }
    }

    CompositionLocalProvider(
        LocalPdfTaskTracker provides session.taskTracker,
        LocalPdfCaptureSession provides session,
        LocalDensity provides density,
    ) {
        Box(modifier = modifier.clipToBounds()) {
            CaptureLayout(
                session = session,
                layer = layer,
                density = density,
                layoutDirection = layoutDirection,
                content = content,
            )
        }
    }
}

/**
 * Lays the captured composition out at page width with an unbounded (or, in viewport mode, fixed)
 * height and records it into [layer] whenever a capture is requested.
 */
@Composable
private fun CaptureLayout(
    session: CaptureSession,
    layer: GraphicsLayer,
    density: Density,
    layoutDirection: LayoutDirection,
    content: @Composable () -> Unit,
) {
    Layout(
        content = {
            Box(
                modifier = Modifier
                    .onGloballyPositioned { session.onContentRootCoordinates(it) }
                    .onSizeChanged { size ->
                        session.onContentLaidOut(size)
                    }
                    .drawWithContent {
                        if (session.recordRequest != 0L) {
                            val recordedSize = IntSize(
                                size.width.roundToInt().coerceAtLeast(1),
                                size.height.roundToInt().coerceAtLeast(1),
                            )
                            // `DrawScope.record` (not `GraphicsLayer.record`) is required: Compose
                            // overrides it so that `drawContent()` draws into the layer instead of
                            // the canvas that is currently being drawn to.
                            layer.record(size = recordedSize) {
                                this@drawWithContent.drawContent()
                            }
                            session.completeRecord(
                                RecordedContent(
                                    layer = layer,
                                    size = recordedSize,
                                    density = density,
                                    layoutDirection = layoutDirection,
                                )
                            )
                        }
                        // The host deliberately draws nothing on screen - the content only ever
                        // ends up in the recording, never in the surrounding UI.
                    },
                content = { content() },
            )
        },
        measurePolicy = { measurables, _ ->
            val widthPx = session.layoutWidthPx.coerceAtLeast(1)
            val heightPx = if (session.viewportMode) {
                session.layoutBodyHeightPx.roundToInt().coerceAtLeast(1)
            } else {
                Constraints.Infinity
            }
            val placeable = measurables.first().measure(
                Constraints(maxWidth = widthPx, maxHeight = heightPx)
            )
            // Report an empty node so the host never influences the surrounding layout.
            layout(0, 0) {
                placeable.place(0, 0)
            }
        },
    )
}
