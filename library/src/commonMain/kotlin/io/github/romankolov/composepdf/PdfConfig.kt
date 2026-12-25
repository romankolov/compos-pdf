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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.dp

/** Document metadata written into the PDF info dictionary (desktop targets). */
@Immutable
public data class PdfMetadata(
    public val title: String? = null,
    public val author: String? = null,
    public val subject: String? = null,
    public val keywords: List<String> = emptyList(),
    public val creator: String = "compos-pdf",
)

/**
 * Controls how a tall composition is split into pages.
 *
 * @property honorExplicitBreaks when `true`, [PdfPageBreak] markers are used as page boundaries.
 * @property minFillRatio the minimum fraction of a page that has to be filled before an explicit
 *   break marker is honoured. Prevents nearly empty pages when a marker lands right after a
 *   previous break.
 */
@Immutable
public data class PageBreakPolicy(
    public val honorExplicitBreaks: Boolean = true,
    public val minFillRatio: Float = 0.15f,
) {
    public companion object {
        /** Splits content exactly every page height, ignoring [PdfPageBreak] markers. */
        public val FillPages: PageBreakPolicy =
            PageBreakPolicy(honorExplicitBreaks = false, minFillRatio = 0f)

        /** Honours explicit markers as long as at least 15% of the page is filled. */
        public val Smart: PageBreakPolicy = PageBreakPolicy()
    }
}

/**
 * Everything that describes the produced PDF document.
 *
 * @property pageSize size of a single page before [orientation] is applied.
 * @property orientation page orientation.
 * @property margins empty space around the captured composition on every page.
 * @property density layout density of the captured composition. A density of `1f` means that one
 *   `dp` of your composition equals one PDF point (1/72 inch), which is a good default for print.
 *   Increase it if your layouts need more granular rounding; the output stays resolution
 *   independent on Android and is rasterized at [renderDpi] on desktop.
 * @property renderDpi rasterisation resolution of the desktop backend. Ignored on Android, where
 *   the PDF is fully vector based.
 * @property metadata document metadata (title, author, ...).
 * @property pageBreakPolicy how page boundaries are chosen.
 * @property jpegQuality image quality of the desktop backend, `1..100`.
 */
@Immutable
public data class PdfConfig(
    public val pageSize: PdfPageSize = PdfPageSize.A4,
    public val orientation: PdfOrientation = PdfOrientation.Portrait,
    public val margins: PdfMargins = PdfMargins.all(24.dp),
    public val density: Float = 1f,
    public val renderDpi: Int = 200,
    public val metadata: PdfMetadata = PdfMetadata(),
    public val pageBreakPolicy: PageBreakPolicy = PageBreakPolicy.Smart,
    public val jpegQuality: Int = 90,
) {
    init {
        require(density > 0f) { "density must be > 0" }
        require(renderDpi in 36..1200) { "renderDpi must be in 36..1200" }
        require(jpegQuality in 1..100) { "jpegQuality must be in 1..100" }
    }

    /** The page size with [orientation] applied. */
    public val effectivePageSize: PdfPageSize get() = pageSize.rotated(orientation)
}
