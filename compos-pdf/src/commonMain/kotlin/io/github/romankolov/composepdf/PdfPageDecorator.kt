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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.Density

/**
 * Geometry of a single page, handed to a [PdfPageDecorator].
 *
 * All sizes are given twice: in PDF points (paper units) and in content pixels, which is the
 * coordinate system the decoration [`DrawScope`][PdfPageDecorationScope.drawScope] uses. Since
 * [PdfConfig.density] defaults to `1f`, one content pixel equals one point.
 */
public class PdfPageInfo internal constructor(
    /** Zero based index of the page. */
    public val index: Int,
    /** Total number of pages of the document. */
    public val pageCount: Int,
    /** Page width in PDF points (1/72 inch). */
    public val pageWidthPt: Float,
    /** Page height in PDF points (1/72 inch). */
    public val pageHeightPt: Float,
    /** Page width in content pixels. */
    public val pageWidthPx: Float,
    /** Page height in content pixels. */
    public val pageHeightPx: Float,
    /** Left/start margin in content pixels. */
    public val marginStartPx: Float,
    /** Top margin in content pixels. */
    public val marginTopPx: Float,
    /** Right/end margin in content pixels. */
    public val marginEndPx: Float,
    /** Bottom margin in content pixels. */
    public val marginBottomPx: Float,
) {
    /** One based page number, handy for footers. */
    public val pageNumber: Int get() = index + 1

    override fun toString(): String = "PdfPageInfo($pageNumber/$pageCount)"
}

/**
 * Draws on top of every page of the document: page numbers, headers, watermarks, rules, ...
 *
 * ```kotlin
 * val result = generator.export(
 *     config = PdfConfig(pageSize = PdfPageSize.A4),
 *     decorator = { scope ->
 *         scope.drawFooterText("Page ${scope.info.pageNumber} of ${scope.info.pageCount}")
 *     }
 * )
 * ```
 */
public fun interface PdfPageDecorator {
    /** Called once per page, after the captured content has been drawn. */
    public fun decorate(scope: PdfPageDecorationScope)
}

/**
 * The drawing surface handed to a [PdfPageDecorator].
 *
 * Coordinates are content pixels with the origin in the top left corner of the page. One content
 * pixel equals `1 / density` PDF points, so with the default density of `1f` coordinates can be
 * read as points.
 */
public class PdfPageDecorationScope internal constructor(
    /** Geometry of the page that is currently drawn. */
    public val info: PdfPageInfo,
    /** The Compose draw scope of the page. */
    public val drawScope: DrawScope,
    private val textMeasurer: TextMeasurer,
) : Density by drawScope {

    /** Lays out [text] without constraints; useful for custom placement. */
    public fun measureText(text: String, style: TextStyle = TextStyle.Default): TextLayoutResult =
        textMeasurer.measure(text = text, style = style)

    /** Draws [text] with its top left corner at [topLeft]. */
    public fun drawText(
        text: String,
        topLeft: Offset,
        style: TextStyle = TextStyle.Default,
    ) {
        with(drawScope) {
            drawText(textMeasurer = textMeasurer, text = text, topLeft = topLeft, style = style)
        }
    }

    /** Draws [text] centred inside the bottom margin of the page. */
    public fun drawFooterText(text: String, style: TextStyle = TextStyle.Default) {
        val layout = measureText(text, style)
        val y = info.pageHeightPx - info.marginBottomPx / 2f - layout.size.height / 2f
        drawText(text, Offset((info.pageWidthPx - layout.size.width) / 2f, y), style)
    }

    /** Draws [text] centred inside the top margin of the page. */
    public fun drawHeaderText(text: String, style: TextStyle = TextStyle.Default) {
        val layout = measureText(text, style)
        val y = info.marginTopPx / 2f - layout.size.height / 2f
        drawText(text, Offset((info.pageWidthPx - layout.size.width) / 2f, y), style)
    }

    /** Draws [text] at the bottom right corner of the content area, e.g. `"3 / 12"`. */
    public fun drawFooterRightText(text: String, style: TextStyle = TextStyle.Default) {
        val layout = measureText(text, style)
        val y = info.pageHeightPx - info.marginBottomPx / 2f - layout.size.height / 2f
        drawText(text, Offset(info.pageWidthPx - info.marginEndPx - layout.size.width, y), style)
    }
}
