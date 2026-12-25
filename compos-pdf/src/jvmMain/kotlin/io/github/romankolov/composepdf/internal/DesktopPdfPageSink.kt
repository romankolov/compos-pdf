/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.internal

import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.asComposeCanvas
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Surface
import kotlin.math.roundToInt

/**
 * Desktop backend.
 *
 * Compose for Desktop draws through Skia, whose PDF backend is not exposed by skiko. Pages are
 * therefore rasterised with Skia at [io.github.romankolov.composepdf.PdfConfig.renderDpi] and
 * embedded into a hand written PDF file (see [PdfFileAssembler]).
 */
internal class DesktopPdfPageSink(private val doc: ResolvedDocument) : PdfPageSink {

    private val assembler = PdfFileAssembler(doc.config.metadata)

    private var surface: Surface? = null
    private var pageWidthPt: Float = 0f
    private var pageHeightPt: Float = 0f

    override var canvas: Canvas = surfaceCanvasStub.asComposeCanvas()
        private set

    override fun beginPage(widthPt: Float, heightPt: Float) {
        check(surface == null) { "beginPage() called twice without endPage()" }
        pageWidthPt = widthPt
        pageHeightPt = heightPt
        val pixelWidth = (widthPt * doc.renderScale).roundToInt().coerceAtLeast(1)
        val pixelHeight = (heightPt * doc.renderScale).roundToInt().coerceAtLeast(1)
        val newSurface = Surface.makeRasterN32Premul(pixelWidth, pixelHeight)
        newSurface.canvas.clear(0xFFFFFFFF.toInt())
        val composeCanvas = newSurface.canvas.asComposeCanvas()
        // One unit of the Compose canvas is a PDF point while the surface is rasterised.
        composeCanvas.scale(doc.renderScale, doc.renderScale)
        surface = newSurface
        canvas = composeCanvas
    }

    override fun endPage() {
        val current = surface ?: return
        surface = null
        try {
            val image = current.makeImageSnapshot()
            try {
                val encoded = image.encodeToData(EncodedImageFormat.JPEG, doc.config.jpegQuality)
                    ?: error("Could not encode page ${assembler.pageCount + 1} as JPEG")
                try {
                    val pixelWidth = (pageWidthPt * doc.renderScale).roundToInt().coerceAtLeast(1)
                    val pixelHeight = (pageHeightPt * doc.renderScale).roundToInt().coerceAtLeast(1)
                    assembler.addPage(
                        widthPt = pageWidthPt,
                        heightPt = pageHeightPt,
                        pixelWidth = pixelWidth,
                        pixelHeight = pixelHeight,
                        jpeg = encoded.bytes,
                    )
                } finally {
                    encoded.close()
                }
            } finally {
                image.close()
            }
        } finally {
            current.close()
        }
    }

    override fun finish(): ByteArray {
        endPage()
        return assembler.build()
    }

    private companion object {
        /** Placeholder canvas that is replaced as soon as a page is started. */
        val surfaceCanvasStub: org.jetbrains.skia.Canvas by lazy {
            Surface.makeRasterN32Premul(1, 1).canvas
        }
    }
}

internal actual fun createPdfPageSink(doc: ResolvedDocument): PdfPageSink = DesktopPdfPageSink(doc)
