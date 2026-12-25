/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.examples

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.romankolov.composepdf.PageBreakPolicy
import io.github.romankolov.composepdf.PdfCaptureHost
import io.github.romankolov.composepdf.PdfConfig
import io.github.romankolov.composepdf.PdfImageFormat
import io.github.romankolov.composepdf.PdfMetadata
import io.github.romankolov.composepdf.PdfMargins
import io.github.romankolov.composepdf.PdfOrientation
import io.github.romankolov.composepdf.PdfPageSize
import io.github.romankolov.composepdf.PdfResult
import io.github.romankolov.composepdf.PdfScrollHandle
import io.github.romankolov.composepdf.pageImages
import io.github.romankolov.composepdf.rememberPdfGenerator
import kotlin.math.roundToInt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * The sample catalogue: one exported PDF per library capability, written to `build/ci-out/examples`
 * and published as a CI artifact. Every sample also asserts the properties it demonstrates, so a
 * regression in pagination, decoration or rasterisation fails the build.
 */
@OptIn(ExperimentalTestApi::class)
class SampleCatalogTest {

    // ---- geometry ---------------------------------------------------------------

    @Test
    fun landscapeTableSample() = runSampleTest {
        val config = PdfConfig(
            pageSize = PdfPageSize.Letter,
            orientation = PdfOrientation.Landscape,
            margins = PdfMargins.symmetric(horizontal = 36.dp, vertical = 30.dp),
            renderDpi = 150,
            metadata = PdfMetadata(title = "Warehouse inventory", author = "compos-pdf"),
        )
        val pdf = exportSample("landscape-table.pdf", config) { LandscapeTableDocument() }

        assertEquals(config.effectivePageSize, pdf.pageSizePt, "landscape letter keeps 792x612 pt")
        assertTrue(pdf.pageCount >= 2, "44 rows do not fit on one landscape page: ${pdf.pageCount}")
        val page = pageImages(pdf.bytes).first()
        assertTrue(page.width > page.height, "landscape pages are wider than tall")
        assertTrue(
            page.countPixelsNear(0xFF1E3A8A) > 500,
            "the table header band is drawn in navy",
        )
    }

    @Test
    fun pageSizeShowcaseSample() = runSampleTest {
        val a4 = PdfConfig(pageSize = PdfPageSize.A4, renderDpi = 150, metadata = PdfMetadata(title = "Menu · A4"))
        val letter = a4.copy(pageSize = PdfPageSize.Letter, metadata = PdfMetadata(title = "Menu · Letter"))
        val custom = a4.copy(
            pageSize = PdfPageSize.ofMillimeters(120f, 200f),
            metadata = PdfMetadata(title = "Menu · custom"),
        )

        // One composition, three exports: the same content re-rendered with different geometry.
        var a4Result: PdfResult? = null
        var letterResult: PdfResult? = null
        var customResult: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator(a4)
            PdfCaptureHost(generator) { MenuDocument() }
            LaunchedEffect(Unit) {
                a4Result = generator.export(config = a4, decorator = pageNumberDecorator())
                letterResult = generator.export(config = letter, decorator = pageNumberDecorator())
                customResult = generator.export(config = custom, decorator = pageNumberDecorator())
            }
        }
        val a4Pdf = awaitPdfExport { a4Result }
        val letterPdf = awaitPdfExport { letterResult }
        val customPdf = awaitPdfExport { customResult }
        savePdf("page-sizes-a4.pdf", a4Pdf.bytes)
        savePdf("page-sizes-letter.pdf", letterPdf.bytes)
        savePdf("page-sizes-custom.pdf", customPdf.bytes)

        assertEquals(PdfPageSize.A4, a4Pdf.pageSizePt)
        assertEquals(PdfPageSize.Letter, letterPdf.pageSizePt)
        assertEquals(120f / 25.4f * 72f, customPdf.pageSizePt.widthPt, 0.01f)

        val a4Image = pageImages(a4Pdf.bytes).first()
        val letterImage = pageImages(letterPdf.bytes).first()
        assertEquals(pixels(a4.pageSize.widthPt, 150), a4Image.width, "A4 width at 150 dpi")
        assertEquals(pixels(letter.pageSize.widthPt, 150), letterImage.width, "Letter width at 150 dpi")
        assertTrue(letterImage.width > a4Image.width, "Letter is wider than A4")
    }

    @Test
    fun metadataAndQualitySample() = runSampleTest {
        val config = PdfConfig(
            pageSize = PdfPageSize.A5,
            renderDpi = 300,
            jpegQuality = 95,
            margins = PdfMargins.all(20.dp),
            metadata = PdfMetadata(
                title = "Quality showcase",
                author = "Arena Labs",
                subject = "High resolution raster",
                keywords = listOf("compose", "pdf", "sample"),
                creator = "compos-pdf sample catalogue",
            ),
        )
        val pdf = exportSample("metadata-quality.pdf", config) { MenuDocument() }

        val raw = pdf.bytes.decodeToString()
        assertTrue(raw.contains("/Title (Quality showcase)"), "the title reaches the PDF info dictionary")
        assertTrue(raw.contains("/Author (Arena Labs)"), "the author reaches the PDF info dictionary")
        assertTrue(raw.contains("/Keywords (compose, pdf, sample)"), "keywords are comma joined")
        assertTrue(raw.contains("/Producer (compos-pdf)"), "the producer is always compos-pdf")

        val page = pageImages(pdf.bytes).first()
        assertEquals(pixels(config.pageSize.widthPt, 300), page.width, "renderDpi drives the raster size")
        assertEquals(pixels(config.pageSize.heightPt, 300), page.height)
    }

    @Test
    fun losslessFormatSampleKeepsColoursExact() = runSampleTest {
        val base = PdfConfig(
            pageSize = PdfPageSize.A4,
            renderDpi = 150,
            metadata = PdfMetadata(title = "Format showcase"),
        )

        // Same document, two page encodings: lossless FlateDecode (default) and JPEG.
        var lossless: PdfResult? = null
        var jpeg: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator(base)
            PdfCaptureHost(generator) { MenuDocument() }
            LaunchedEffect(Unit) {
                lossless = generator.export(config = base)
                jpeg = generator.export(config = base.copy(imageFormat = PdfImageFormat.Jpeg))
            }
        }
        val losslessPdf = awaitPdfExport { lossless }
        val jpegPdf = awaitPdfExport { jpeg }
        savePdf("format-lossless.pdf", losslessPdf.bytes)
        savePdf("format-jpeg.pdf", jpegPdf.bytes)

        assertTrue(
            losslessPdf.bytes.decodeToString().contains("/Filter /FlateDecode"),
            "the default format stores lossless FlateDecode page images",
        )
        assertTrue(
            jpegPdf.bytes.decodeToString().contains("/Filter /DCTDecode"),
            "the JPEG format stores DCTDecode page images",
        )

        val losslessPage = pageImages(losslessPdf.bytes).first()
        val jpegPage = pageImages(jpegPdf.bytes).first()
        assertEquals(losslessPage.width, jpegPage.width, "both formats rasterise at the same size")

        // Flat areas stay *exactly* flat with the lossless stream: no ringing around glyphs, no drift
        // of the accent colour. JPEG blurs every edge, so it keeps fewer exact pixels.
        val accent = Color(0xFF2563EB)
        val exactAccent = losslessPage.countPixelsNear(accent, tolerance = 0)
        assertTrue(exactAccent > 3_000, "the accent bars survive losslessly, found $exactAccent pixels")

        val white = Color.White
        val losslessWhite = losslessPage.countPixelsNear(white, tolerance = 0)
        val jpegWhite = jpegPage.countPixelsNear(white, tolerance = 0)
        assertTrue(
            losslessWhite > losslessPage.width * losslessPage.height / 2,
            "a text page is mostly exact white, found $losslessWhite pixels",
        )
        assertTrue(jpegWhite < losslessWhite, "JPEG bleeds around glyphs, FlateDecode does not")
        assertTrue(
            losslessPdf.bytes.size < jpegPdf.bytes.size,
            "for text pages the lossless stream is also smaller " +
                "(${losslessPdf.bytes.size} vs ${jpegPdf.bytes.size} bytes)",
        )
    }

    // ---- pagination -------------------------------------------------------------

    @Test
    fun explicitBreakSamplesComparePolicies() = runSampleTest {
        val smart = PdfConfig(
            pageSize = PdfPageSize.A4,
            margins = PdfMargins.all(32.dp),
            renderDpi = 150,
            pageBreakPolicy = PageBreakPolicy.Smart,
            metadata = PdfMetadata(title = "Brochure · Smart"),
        )
        val fill = smart.copy(
            pageBreakPolicy = PageBreakPolicy.FillPages,
            metadata = PdfMetadata(title = "Brochure · FillPages"),
        )

        // One composition, two exports: only the page break policy differs.
        var smartResult: PdfResult? = null
        var fillResult: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator(smart)
            PdfCaptureHost(generator) { BrochureDocument() }
            LaunchedEffect(Unit) {
                smartResult = generator.export(
                    config = smart,
                    decorator = numberedPagesExceptCoverDecorator(),
                )
                fillResult = generator.export(config = fill)
            }
        }

        val smartPdf = awaitPdfExport { smartResult }
        val fillPdf = awaitPdfExport { fillResult }
        savePdf("page-breaks-smart.pdf", smartPdf.bytes)
        savePdf("page-breaks-fill-pages.pdf", fillPdf.bytes)

        assertTrue(
            smartPdf.pageCount >= fillPdf.pageCount + 2,
            "one page per chapter vs packed pages: smart=${smartPdf.pageCount} fill=${fillPdf.pageCount}",
        )
        assertTrue(fillPdf.pageCount >= 2, "the brochure is longer than one page")

        // Page 1 of the smart variant is the cover only: dark navy block, then white until the
        // body ends, and no page number in the footer.
        val cover = pageImages(smartPdf.bytes).first()
        assertTrue(cover.countPixelsNear(0xFF0F172A) > 10_000, "the cover is a dark block")
        val coverBottom = cover.pxFromPoints(32f + 520f + 24f, 150)
        val bodyBottom = cover.pxFromPoints(smart.pageSize.heightPt - 32f, 150)
        assertTrue(
            !cover.hasDarkPixels(coverBottom, bodyBottom),
            "the cover page does not continue with the table of contents",
        )
        val footerTop = cover.pxFromPoints(smart.pageSize.heightPt - 20f, 150)
        assertTrue(
            !cover.hasDarkPixels(footerTop, cover.height, threshold = 0x60),
            "the cover carries no page number",
        )
        val secondPage = pageImages(smartPdf.bytes)[1]
        assertTrue(
            secondPage.hasDarkPixels(footerTop, secondPage.height, threshold = 0x60),
            "the following page does carry its page number",
        )
    }

    @Test
    fun decoratedReportSample() = runSampleTest {
        val config = PdfConfig(
            pageSize = PdfPageSize.A4,
            margins = PdfMargins.all(32.dp),
            renderDpi = 150,
            metadata = PdfMetadata(title = "Quarterly engineering report"),
        )
        val pdf = exportSample("letterhead-report.pdf", config, letterheadDecorator()) {
            LetterheadReportDocument()
        }

        assertTrue(pdf.pageCount >= 2, "18 sections span several pages: ${pdf.pageCount}")
        val pages = pageImages(pdf.bytes)
        assertEquals(pdf.pageCount, pages.size, "every page carries one image")

        val dpi = 150
        pages.forEachIndexed { index, page ->
            val marginPx = pixels(32f, dpi)
            assertTrue(
                page.hasDarkPixels(0, marginPx - 2),
                "page ${index + 1} has the header label in its top margin",
            )
            assertTrue(
                page.hasDarkPixels(page.height - marginPx + 2, page.height),
                "page ${index + 1} has the footer in its bottom margin",
            )
        }
    }

    // ---- scrollables ------------------------------------------------------------

    @Test
    fun scrolledColumnSample() = runSampleTest {
        var result: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator(
                PdfConfig(pageSize = PdfPageSize.A4, renderDpi = 150, metadata = PdfMetadata(title = "Scrolled column")),
            )
            val scrollState = rememberScrollState()
            PdfCaptureHost(generator, scrollHandle = PdfScrollHandle(scrollState)) {
                ScrolledColumnDocument(scrollState)
            }
            LaunchedEffect(Unit) { result = generator.export(decorator = pageNumberDecorator()) }
        }

        val pdf = awaitPdfExport { result }
        savePdf("scrolled-column.pdf", pdf.bytes)

        assertTrue(pdf.pageCount >= 3, "160 rows need several viewports: ${pdf.pageCount}")
        pageImages(pdf.bytes).forEachIndexed { index, page ->
            assertTrue(page.hasDarkPixels(0, page.height), "page ${index + 1} is not blank")
        }
    }

    @Test
    fun lazyListWithoutDecoratorSample() = runSampleTest {
        var result: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator(
                PdfConfig(pageSize = PdfPageSize.A5, renderDpi = 120, metadata = PdfMetadata(title = "Lazy A5")),
            )
            val listState = rememberLazyListState()
            PdfCaptureHost(generator, scrollHandle = PdfScrollHandle(listState)) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    items(120) { index -> Text("${index + 1}. compact lazy row", fontSize = 11.sp) }
                }
            }
            LaunchedEffect(Unit) { result = generator.export() }
        }

        val pdf = awaitPdfExport { result }
        savePdf("lazy-list-a5.pdf", pdf.bytes)
        assertTrue(pdf.pageCount >= 2, "120 rows in A5 need several pages: ${pdf.pageCount}")
    }

    // ---- async content ----------------------------------------------------------

    @Test
    fun asyncContentSample() = runSampleTest {
        val pdf = exportSample(
            "async-content.pdf",
            PdfConfig(pageSize = PdfPageSize.A4, renderDpi = 150, metadata = PdfMetadata(title = "Async content")),
        ) { AsyncBadgeDocument() }

        assertEquals(1, pdf.pageCount)
        val page = pageImages(pdf.bytes).first()
        assertTrue(
            page.countPixelsNear(0xFF16A34A) > 5_000,
            "the asynchronously loaded panel made it into the PDF",
        )
    }

    // ---- multiple documents -----------------------------------------------------

    @Test
    fun twoDocumentsFromOneCompositionSample() = runSampleTest {
        var invoice: PdfResult? = null
        var menu: PdfResult? = null
        setContent {
            val invoiceGenerator = rememberPdfGenerator(
                PdfConfig(renderDpi = 150, metadata = PdfMetadata(title = "Multi · invoice")),
            )
            val menuGenerator = rememberPdfGenerator(
                PdfConfig(pageSize = PdfPageSize.A5, renderDpi = 150, metadata = PdfMetadata(title = "Multi · menu")),
            )
            PdfCaptureHost(invoiceGenerator) { InvoiceDocument() }
            PdfCaptureHost(menuGenerator) { MenuDocument() }
            LaunchedEffect(Unit) {
                invoice = invoiceGenerator.export()
                menu = menuGenerator.export(decorator = pageNumberDecorator())
            }
        }

        val invoicePdf = awaitPdfExport { invoice }
        val menuPdf = awaitPdfExport { menu }
        savePdf("multi-invoice.pdf", invoicePdf.bytes)
        savePdf("multi-menu.pdf", menuPdf.bytes)

        assertEquals(1, invoicePdf.pageCount)
        assertEquals(PdfPageSize.A5, menuPdf.pageSizePt, "each generator keeps its own configuration")
        assertNotNull(pageImages(invoicePdf.bytes).firstOrNull())
        assertNotNull(pageImages(menuPdf.bytes).firstOrNull())
    }

    // ---- helpers ----------------------------------------------------------------

    private fun pixels(points: Float, dpi: Int): Int = (points * dpi / 72f).roundToInt()
}

/** Pixel count of a colour with JPEG tolerant matching (the desktop sink embeds JPEG). */
private fun java.awt.image.BufferedImage.countPixelsNear(argb: Color, tolerance: Int = 24): Int {
    val target = argb.toArgb()
    val tr = target shr 16 and 0xFF
    val tg = target shr 8 and 0xFF
    val tb = target and 0xFF
    var count = 0
    for (y in 0 until height) {
        for (x in 0 until width) {
            val rgb = getRGB(x, y)
            val r = rgb shr 16 and 0xFF
            val g = rgb shr 8 and 0xFF
            val b = rgb and 0xFF
            if (kotlin.math.abs(r - tr) <= tolerance && kotlin.math.abs(g - tg) <= tolerance && kotlin.math.abs(b - tb) <= tolerance) {
                count++
            }
        }
    }
    return count
}

private fun java.awt.image.BufferedImage.countPixelsNear(rgb: Long): Int =
    countPixelsNear(Color(rgb.toInt()))
