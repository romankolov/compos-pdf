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

import androidx.compose.ui.unit.dp
import io.github.romankolov.composepdf.internal.Paginator
import io.github.romankolov.composepdf.internal.ResolvedDocument
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PdfPageSizeTest {

    @Test
    fun a4IsTheIsoSizeInPoints() {
        // 210mm x 297mm expressed in points
        assertTrue(abs(PdfPageSize.A4.widthPt - 595.28f) < 0.5f, "${PdfPageSize.A4.widthPt}")
        assertTrue(abs(PdfPageSize.A4.heightPt - 841.89f) < 0.5f, "${PdfPageSize.A4.heightPt}")
    }

    @Test
    fun letterIsEightAndAHalfByElevenInches() {
        assertEquals(612f, PdfPageSize.Letter.widthPt)
        assertEquals(792f, PdfPageSize.Letter.heightPt)
    }

    @Test
    fun rotationSwapsTheDimensions() {
        val landscape = PdfPageSize.A4.rotated(PdfOrientation.Landscape)

        assertEquals(PdfPageSize.A4.heightPt, landscape.widthPt)
        assertEquals(PdfPageSize.A4.widthPt, landscape.heightPt)

        val backToPortrait = landscape.rotated(PdfOrientation.Portrait)
        assertEquals(PdfPageSize.A4, backToPortrait)
    }

    @Test
    fun rotationIsIdempotent() {
        val portrait = PdfPageSize.A4.rotated(PdfOrientation.Portrait)
        assertEquals(PdfPageSize.A4, portrait)
    }

    @Test
    fun customSizesCanBeCreatedFromWithDifferentUnits() {
        val fromInches = PdfPageSize.ofInches(4f, 6f)
        assertEquals(288f, fromInches.widthPt)
        assertEquals(432f, fromInches.heightPt)

        val fromMillimeters = PdfPageSize.ofMillimeters(25.4f, 50.8f)
        assertEquals(72f, fromMillimeters.widthPt, 0.01f)
        assertEquals(fromInches.widthPt / 4f, fromMillimeters.widthPt, 0.01f)
    }

    @Test
    fun resolvedDocumentConvertsMarginsToPointsAndContentPixels() {
        val config = PdfConfig(
            pageSize = PdfPageSize.A4,
            margins = PdfMargins.all(24.dp),
            density = 2f,
        )

        val doc = ResolvedDocument(config)

        assertEquals(24f, doc.leftPt)
        assertEquals(PdfPageSize.A4.widthPt - 48f, doc.bodyWidthPt)
        // density 2 => two content pixels per point
        assertEquals((PdfPageSize.A4.widthPt - 48f) * 2f, doc.bodyWidthPx.toFloat(), 1f)
        assertEquals(doc.bodyHeightPt * 2f, doc.bodyHeightPx, 0.01f)
    }

    @Test
    fun marginsNeverEatTheWholePage() {
        val config = PdfConfig(margins = PdfMargins.all(600.dp))
        val doc = ResolvedDocument(config)

        assertTrue(doc.bodyWidthPt >= 1f)
        assertTrue(doc.bodyHeightPt >= 1f)
        assertTrue(doc.bodyWidthPx >= 1)
    }

    @Test
    fun a4PageFitsAboutThreeThousandPixelsOfContent() {
        val doc = ResolvedDocument(PdfConfig(pageSize = PdfPageSize.A4, margins = PdfMargins.all(24.dp)))
        val slices = Paginator.plan(contentHeightPx = doc.bodyHeightPx * 3f, bodyHeightPx = doc.bodyHeightPx)

        assertEquals(3, slices.size)
    }
}
