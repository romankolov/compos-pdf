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

import android.graphics.pdf.PdfDocument
import androidx.compose.ui.graphics.Canvas
import java.io.ByteArrayOutputStream
import kotlin.math.roundToInt

/**
 * Android backend: draws straight into [PdfDocument], which embeds true vector content (text,
 * paths, gradients) instead of rasterising it.
 */
internal class AndroidPdfPageSink : PdfPageSink {

    private val document = PdfDocument()
    private var currentPage: PdfDocument.Page? = null
    private var pageNumber = 0

    override var canvas: Canvas = Canvas(android.graphics.Canvas())
        private set

    override fun beginPage(widthPt: Float, heightPt: Float) {
        check(currentPage == null) { "beginPage() called twice without endPage()" }
        pageNumber++
        val info = PdfDocument.PageInfo.Builder(
            widthPt.roundToInt().coerceAtLeast(1),
            heightPt.roundToInt().coerceAtLeast(1),
            pageNumber,
        ).create()
        val page = document.startPage(info)
        currentPage = page
        canvas = Canvas(page.canvas)
    }

    override fun endPage() {
        val page = currentPage ?: return
        document.finishPage(page)
        currentPage = null
    }

    override fun finish(): ByteArray {
        endPage()
        val output = ByteArrayOutputStream()
        document.writeTo(output)
        document.close()
        return output.toByteArray()
    }
}

internal actual fun createPdfPageSink(doc: ResolvedDocument): PdfPageSink = AndroidPdfPageSink()
