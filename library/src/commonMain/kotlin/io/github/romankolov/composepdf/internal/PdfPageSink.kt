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
