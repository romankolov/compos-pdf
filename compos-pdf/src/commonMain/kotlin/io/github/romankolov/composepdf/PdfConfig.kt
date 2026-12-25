/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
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
 * @property imageFormat page image encoding of the JVM backend ([PdfImageFormat.Lossless] lossless by
 *   default, [PdfImageFormat.Jpeg] for photos). Ignored on Android, which writes vector pages.
 * @property renderDpi rasterisation resolution of the desktop backend. Ignored on Android, where
 *   the PDF is fully vector based.
 * @property metadata document metadata (title, author, ...).
 * @property pageBreakPolicy how page boundaries are chosen.
 * @property jpegQuality image quality of the desktop backend, `1..100`.
 */
/**
 * How the JVM target stores a rendered page inside the PDF.
 *
 * The Android target ignores this setting: it draws into `android.graphics.pdf.PdfDocument`, so text
 * and shapes stay **vector** (selectable, zoomable, print sharp at any size).
 *
 * On the JVM the page has to be rasterised first, because the Compose desktop renderer (skiko) does
 * not expose Skia's PDF backend. [Lossless] keeps that raster free of compression artefacts (no JPEG
 * ringing around glyphs, exact flat colours); prefer [Jpeg] for photo-heavy pages or when the smallest
 * possible file matters.
 */
public enum class PdfImageFormat {
    /**
     * Lossless page images, stored as `/FlateDecode` (zlib compressed `DeviceRGB`) streams. Recommended
     * for documents, line art and screenshots - it is the closest thing to vector output that the
     * desktop renderer can produce: no ringing around glyphs, exact flat colours, and for text pages
     * usually smaller than JPEG.
     */
    Lossless,

    /**
     * Lossy `/DCTDecode` streams with [PdfConfig.jpegQuality]. Smaller for photographic content.
     */
    Jpeg,
}

@Immutable
public data class PdfConfig(
    public val pageSize: PdfPageSize = PdfPageSize.A4,
    public val orientation: PdfOrientation = PdfOrientation.Portrait,
    public val margins: PdfMargins = PdfMargins.all(24.dp),
    public val density: Float = 1f,
    public val renderDpi: Int = 200,
    public val imageFormat: PdfImageFormat = PdfImageFormat.Lossless,
    public val metadata: PdfMetadata = PdfMetadata(),
    public val pageBreakPolicy: PageBreakPolicy = PageBreakPolicy.Smart,
    /** JPEG quality, only used when [imageFormat] is [PdfImageFormat.Jpeg]. */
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
