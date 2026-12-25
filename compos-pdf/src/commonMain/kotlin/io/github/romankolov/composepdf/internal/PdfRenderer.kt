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
package io.github.romankolov.composepdf.internal

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.font.FontFamily
import io.github.romankolov.composepdf.PdfPageDecorator
import io.github.romankolov.composepdf.PdfPageDecorationScope
import io.github.romankolov.composepdf.PdfPageInfo

/**
 * Replays a recorded composition into PDF pages.
 *
 * The recording is a vector display list: shapes, gradients, images and text stay resolution
 * independent on backends that embed vectors (Android), and are rasterised at
 * [io.github.romankolov.composepdf.PdfConfig.renderDpi] on backends that cannot (desktop).
 */
internal class PdfRenderer(
    private val doc: ResolvedDocument,
    private val decorator: PdfPageDecorator?,
    private val fontFamilyResolver: FontFamily.Resolver,
) {

    private val canvasDrawScope = CanvasDrawScope()

    private val d: Float get() = doc.density

    private val bodyLeftPx: Float get() = doc.leftPt * d
    private val bodyTopPx: Float get() = doc.topPt * d
    private val bodyWidthPx: Float get() = doc.bodyWidthPt * d
    private val bodyHeightPx: Float get() = doc.bodyHeightPt * d
    private val pageWidthPx: Float get() = doc.pageWidthPt * d
    private val pageHeightPx: Float get() = doc.pageHeightPt * d

    private var textMeasurer: TextMeasurer? = null

    /** Draws one page of the document. */
    fun drawPage(
        sink: PdfPageSink,
        recorded: RecordedContent,
        sliceOffsetPx: Float,
        sliceHeightPx: Float,
        pageIndex: Int,
        pageCount: Int,
    ) {
        sink.beginPage(doc.pageWidthPt, doc.pageHeightPt)
        val density = recorded.density
        val pageSizePt = Size(doc.pageWidthPt, doc.pageHeightPt)
        val canvas = sink.canvas
        // A page slice never needs to be taller than the page body.
        val sliceHeight = sliceHeightPx.coerceAtMost(bodyHeightPx)

        canvasDrawScope.draw(
            density = density,
            layoutDirection = recorded.layoutDirection,
            canvas = canvas,
            size = pageSizePt,
        ) {
            drawRect(color = Color.White, size = pageSizePt)
            scale(scaleX = 1f / d, scaleY = 1f / d, pivot = Offset.Zero) {
                translate(left = bodyLeftPx, top = bodyTopPx - sliceOffsetPx) {
                    // Clip in content space: only the band of this page is drawn.
                    clipRect(
                        left = 0f,
                        top = sliceOffsetPx,
                        right = bodyWidthPx,
                        bottom = sliceOffsetPx + sliceHeight,
                    ) {
                        drawLayer(recorded.layer)
                    }
                }
            }
        }

        val pageDecorator = decorator
        if (pageDecorator != null) {
            val measurer = textMeasurer ?: TextMeasurer(
                defaultFontFamilyResolver = fontFamilyResolver,
                defaultDensity = density,
                defaultLayoutDirection = recorded.layoutDirection,
            ).also { textMeasurer = it }

            canvasDrawScope.draw(
                density = density,
                layoutDirection = recorded.layoutDirection,
                canvas = canvas,
                size = Size(pageWidthPx, pageHeightPx),
            ) {
                scale(scaleX = 1f / d, scaleY = 1f / d, pivot = Offset.Zero) {
                val scope: DrawScope = this
                val info = PdfPageInfo(
                    index = pageIndex,
                    pageCount = pageCount,
                    pageWidthPt = doc.pageWidthPt,
                    pageHeightPt = doc.pageHeightPt,
                    pageWidthPx = pageWidthPx,
                    pageHeightPx = pageHeightPx,
                    marginStartPx = bodyLeftPx,
                    marginTopPx = bodyTopPx,
                    marginEndPx = doc.rightPt * d,
                    marginBottomPx = doc.bottomPt * d,
                )
                pageDecorator.decorate(
                    PdfPageDecorationScope(info = info, drawScope = scope, textMeasurer = measurer)
                )
                }
            }
        }

        sink.endPage()
    }
}
