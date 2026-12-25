/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.internal

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.toAwtImage
import io.github.romankolov.composepdf.PdfImageFormat
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import java.util.zip.Deflater
import javax.imageio.IIOImage
import javax.imageio.ImageIO
import javax.imageio.ImageWriteParam
import javax.imageio.stream.MemoryCacheImageOutputStream
import kotlin.math.roundToInt

/**
 * Desktop backend.
 *
 * Compose for Desktop draws through Skia, whose PDF backend is not exposed to applications, so pages
 * are rasterised at [io.github.romankolov.composepdf.PdfConfig.renderDpi] and embedded into a hand
 * written PDF file (see [PdfFileAssembler]).
 *
 * The implementation deliberately uses only multiplatform Compose APIs plus `java.desktop`
 * ([ImageBitmap], [toAwtImage], `javax.imageio`), so the published module does not depend on a
 * platform specific Skia runtime - the application that renders the PDF brings its own.
 */
internal class DesktopPdfPageSink(private val doc: ResolvedDocument) : PdfPageSink {

    private val assembler = PdfFileAssembler(doc.config.metadata)
    private val backgroundPaint = Paint().apply { color = Color.White }

    private var page: ImageBitmap? = null
    private var pageWidthPt: Float = 0f
    private var pageHeightPt: Float = 0f

    override var canvas: Canvas = Canvas(ImageBitmap(1, 1))
        private set

    override fun beginPage(widthPt: Float, heightPt: Float) {
        check(page == null) { "beginPage() called twice without endPage()" }
        pageWidthPt = widthPt
        pageHeightPt = heightPt
        val pixelWidth = pixelWidth(widthPt)
        val pixelHeight = pixelHeight(heightPt)
        val bitmap = ImageBitmap(pixelWidth, pixelHeight)
        val pageCanvas = Canvas(bitmap)
        // JPEG has no alpha channel: paint an opaque background first.
        pageCanvas.drawRect(0f, 0f, pixelWidth.toFloat(), pixelHeight.toFloat(), backgroundPaint)
        // One unit of the Compose canvas is a PDF point while the bitmap is rasterised.
        pageCanvas.scale(doc.renderScale, doc.renderScale)
        page = bitmap
        canvas = pageCanvas
    }

    override fun endPage() {
        val bitmap = page ?: return
        page = null
        val pixelWidth = pixelWidth(pageWidthPt)
        val pixelHeight = pixelHeight(pageHeightPt)
        val rgb = bitmap.toRgbImage()
        when (doc.config.imageFormat) {
            // Lossless: raw RGB scanlines compressed with zlib, the closest a rasterised page gets to
            // vector output (no ringing around glyphs, exact flat colours).
            PdfImageFormat.Lossless -> assembler.addPage(
                widthPt = pageWidthPt,
                heightPt = pageHeightPt,
                pixelWidth = pixelWidth,
                pixelHeight = pixelHeight,
                image = rgb.flateCompress(),
                filter = "FlateDecode",
            )

            PdfImageFormat.Jpeg -> assembler.addPage(
                widthPt = pageWidthPt,
                heightPt = pageHeightPt,
                pixelWidth = pixelWidth,
                pixelHeight = pixelHeight,
                image = rgb.encodeJpeg(doc.config.jpegQuality),
                filter = "DCTDecode",
            )
        }
    }

    override fun finish(): ByteArray {
        endPage()
        return assembler.build()
    }

    private fun pixelWidth(widthPt: Float): Int =
        (widthPt * doc.renderScale).roundToInt().coerceAtLeast(1)

    private fun pixelHeight(heightPt: Float): Int =
        (heightPt * doc.renderScale).roundToInt().coerceAtLeast(1)
}

/** Draws [this] onto an opaque RGB image, because neither JPEG nor `DeviceRGB` PDF images carry alpha. */
private fun ImageBitmap.toRgbImage(): BufferedImage {
    val source = toAwtImage()
    val rgb = BufferedImage(source.width, source.height, BufferedImage.TYPE_INT_RGB)
    val graphics = rgb.createGraphics()
    try {
        graphics.color = java.awt.Color.WHITE
        graphics.fillRect(0, 0, rgb.width, rgb.height)
        graphics.drawImage(source, 0, 0, null)
    } finally {
        graphics.dispose()
    }
    return rgb
}

/**
 * Packs the pixels of [this] as 8 bit `DeviceRGB` scanlines and compresses them with zlib, which is
 * exactly what a `/FlateDecode` PDF image expects (no PNG container, no filter/colour type bytes).
 */
private fun BufferedImage.flateCompress(): ByteArray {
    val pixels = IntArray(width * height)
    getRGB(0, 0, width, height, pixels, 0, width)
    val raw = ByteArray(pixels.size * 3)
    var index = 0
    for (pixel in pixels) {
        raw[index++] = (pixel shr 16 and 0xFF).toByte()
        raw[index++] = (pixel shr 8 and 0xFF).toByte()
        raw[index++] = (pixel and 0xFF).toByte()
    }

    val deflater = Deflater(Deflater.BEST_COMPRESSION)
    try {
        deflater.setInput(raw)
        deflater.finish()
        val output = ByteArrayOutputStream(raw.size / 3)
        val buffer = ByteArray(64 * 1024)
        while (!deflater.finished()) {
            val written = deflater.deflate(buffer)
            output.write(buffer, 0, written)
        }
        return output.toByteArray()
    } finally {
        deflater.end()
    }
}

/** Encodes [this] as a baseline JPEG. */
private fun BufferedImage.encodeJpeg(quality: Int): ByteArray {
    val rgb = this
    val writer = requireNotNull(ImageIO.getImageWritersByFormatName("jpeg").takeIf { it.hasNext() }?.next()) {
        "No JPEG encoder is available in this Java runtime"
    }
    val output = ByteArrayOutputStream()
    try {
        val params = writer.defaultWriteParam.apply {
            compressionMode = ImageWriteParam.MODE_EXPLICIT
            compressionQuality = (quality.coerceIn(1, 100)) / 100f
        }
        MemoryCacheImageOutputStream(output).use { imageOutput ->
            writer.output = imageOutput
            writer.write(null, IIOImage(rgb, null, null), params)
        }
    } finally {
        writer.dispose()
    }
    return output.toByteArray()
}

internal actual fun createPdfPageSink(doc: ResolvedDocument): PdfPageSink = DesktopPdfPageSink(doc)
