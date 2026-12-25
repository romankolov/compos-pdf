/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.examples

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import io.github.romankolov.composepdf.PdfCaptureHost
import io.github.romankolov.composepdf.PdfConfig
import io.github.romankolov.composepdf.PdfPageDecorator
import io.github.romankolov.composepdf.PdfResult
import io.github.romankolov.composepdf.rememberPdfGenerator
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import java.io.File
import javax.imageio.ImageIO

/** Directory the CI publishes as build artifacts. */
internal fun exampleOutputDir(): File = File("build/ci-out/examples").apply { mkdirs() }

/**
 * Composes [content] in a [PdfCaptureHost], exports it and stores the PDF in `build/ci-out/examples`.
 *
 * The test body has to keep drawing frames while the export runs - nothing can be recorded without a
 * draw pass - hence the pump loop in [awaitPdfExport].
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.exportSample(
    fileName: String,
    config: PdfConfig,
    decorator: PdfPageDecorator? = null,
    maxPages: Int = 500,
    content: @Composable () -> Unit,
): PdfResult.Success {
    var result: PdfResult? = null
    setContent {
        val generator = rememberPdfGenerator(config)
        PdfCaptureHost(generator) { content() }
        LaunchedEffect(Unit) { result = generator.export(decorator = decorator) }
    }
    val pdf = awaitPdfExport { result }
    check(pdf.pageCount <= maxPages) { "$fileName produced ${pdf.pageCount} pages (max $maxPages)" }
    savePdf(fileName, pdf.bytes)
    return pdf
}

/** Pumps the frame clock until the export coroutine produced a result. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.awaitPdfExport(
    timeoutMillis: Long = 180_000,
    resultProvider: () -> PdfResult?,
): PdfResult.Success {
    val deadline = System.currentTimeMillis() + timeoutMillis
    while (resultProvider() == null) {
        check(System.currentTimeMillis() < deadline) { "the export did not finish in time" }
        mainClock.advanceTimeByFrame()
        runCatching { onRoot().captureToImage() }
    }
    return when (val result = resultProvider()) {
        is PdfResult.Success -> result
        is PdfResult.Failure -> throw AssertionError("capture failed", result.error)
        null -> error("unreachable")
    }
}

internal fun savePdf(fileName: String, bytes: ByteArray): File {
    val file = File(exampleOutputDir(), fileName)
    file.writeBytes(bytes)
    println("wrote ${file.absolutePath} (${bytes.size} bytes)")
    return file
}

/**
 * Extracts the page images of a PDF written by the desktop sink. Every page is embedded as a
 * `/DCTDecode` (JPEG) stream, so `ImageIO` can read it without a PDF parser.
 */
internal fun pageImages(pdf: ByteArray): List<BufferedImage> {
    val images = ArrayList<BufferedImage>()
    var cursor = 0
    while (true) {
        val dictionary = pdf.indexOfText("/Filter /DCTDecode /Length ", cursor)
        if (dictionary < 0) break
        val lengthStart = dictionary + "/Filter /DCTDecode /Length ".length
        val lengthEnd = pdf.indexOfByte(' '.code.toByte(), lengthStart)
        val length = pdf.decodeToString(lengthStart, lengthEnd).toInt()
        val streamStart = pdf.indexOfText("stream\n", lengthStart) + "stream\n".length
        images += requireNotNull(ImageIO.read(ByteArrayInputStream(pdf, streamStart, length))) {
            "page ${images.size + 1} is not a readable JPEG"
        }
        cursor = streamStart + length
    }
    return images
}

private fun ByteArray.indexOfByte(value: Byte, from: Int): Int {
    for (index in from until size) {
        if (this[index] == value) return index
    }
    return -1
}

private fun ByteArray.indexOfText(text: String, from: Int): Int {
    val needle = text.encodeToByteArray()
    if (needle.isEmpty()) return from
    var index = from
    while (index <= size - needle.size) {
        var matched = true
        for (offset in needle.indices) {
            if (this[index + offset] != needle[offset]) {
                matched = false
                break
            }
        }
        if (matched) return index
        index++
    }
    return -1
}

/** Number of pixels in [this] equal to [color] (alpha ignored), used for content assertions. */
internal fun BufferedImage.countPixels(color: Int): Int {
    val target = color and 0xFFFFFF
    var count = 0
    for (y in 0 until height) {
        for (x in 0 until width) {
            if ((getRGB(x, y) and 0xFFFFFF) == target) count++
        }
    }
    return count
}

/** True when any pixel inside the horizontal band [fromY]..[toY] is darker than [threshold]. */
internal fun BufferedImage.hasDarkPixels(fromY: Int, toY: Int, threshold: Int = 0x80): Boolean {
    for (y in fromY.coerceAtLeast(0) until toY.coerceAtMost(height)) {
        for (x in 0 until width) {
            val rgb = getRGB(x, y)
            val luminance = ((rgb shr 16 and 0xFF) + (rgb shr 8 and 0xFF) + (rgb and 0xFF)) / 3
            if (luminance < threshold) return true
        }
    }
    return false
}

/** Pixel offset of a point given in PDF points, at [dpi]. */
internal fun BufferedImage.pxFromPoints(points: Float, dpi: Int): Int = (points * dpi / 72f).toInt()

/** Small helper so the sample tests read like assertions on the document. */
@OptIn(ExperimentalTestApi::class)
internal fun runSampleTest(block: suspend ComposeUiTest.() -> Unit) = runComposeUiTest { block() }
