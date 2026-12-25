/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.internal

import androidx.compose.ui.graphics.Canvas

/**
 * Platform PDF document under construction.
 *
 * Implementations expose a [Canvas] whose user space is measured in PDF points with the origin in
 * the top left corner and the y-axis pointing down, which is the coordinate system Compose uses.
 */
internal interface PdfPageSink {

    /** Starts a new page of [widthPt] x [heightPt] points. */
    fun beginPage(widthPt: Float, heightPt: Float)

    /** Canvas of the page that was started last. Drawing is clipped to the page. */
    val canvas: Canvas

    /** Finishes the current page. */
    fun endPage()

    /** Finishes the document and returns the produced PDF. */
    fun finish(): ByteArray
}

/** Creates the platform backend for [doc]. */
internal expect fun createPdfPageSink(doc: ResolvedDocument): PdfPageSink
