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
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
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
        assembler.addPage(
            widthPt = pageWidthPt,
            heightPt = pageHeightPt,
            pixelWidth = pixelWidth,
            pixelHeight = pixelHeight,
            jpeg = bitmap.encodeJpeg(doc.config.jpegQuality),
        )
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

/**
 * Encodes [this] as a baseline JPEG. The raw bitmap is drawn onto an opaque `TYPE_INT_RGB` image
 * first: the JPEG writer of `javax.imageio` rejects alpha channels.
 */
private fun ImageBitmap.encodeJpeg(quality: Int): ByteArray {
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
