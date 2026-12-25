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

import io.github.romankolov.composepdf.PdfMetadata
import java.io.ByteArrayOutputStream
import java.time.Instant
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

/**
 * Minimal, dependency free PDF 1.7 writer.
 *
 * The desktop backend cannot embed Skia display lists into a PDF (Skia's PDF backend is not part of
 * skiko), so every page is rasterised with Skia and stored as a JPEG image. Writing the file
 * structure ourselves keeps the library free of third party dependencies and gives full control
 * over metadata, page boxes and page count.
 */
internal class PdfFileAssembler(private val metadata: PdfMetadata) {

    private class PageImage(
        val widthPt: Float,
        val heightPt: Float,
        val pixelWidth: Int,
        val pixelHeight: Int,
        val jpeg: ByteArray,
    )

    private val pages = ArrayList<PageImage>()

    val pageCount: Int get() = pages.size

    fun addPage(
        widthPt: Float,
        heightPt: Float,
        pixelWidth: Int,
        pixelHeight: Int,
        jpeg: ByteArray,
    ) {
        pages += PageImage(widthPt, heightPt, pixelWidth, pixelHeight, jpeg)
    }

    fun build(): ByteArray {
        require(pages.isNotEmpty()) { "A PDF document needs at least one page" }

        val out = ByteArrayOutputStream(1024 * 64)
        val offsets = HashMap<Int, Int>()

        val pageIds = IntArray(pages.size)
        val contentIds = IntArray(pages.size)
        val imageIds = IntArray(pages.size)
        var nextId = 3
        for (index in pages.indices) {
            pageIds[index] = nextId++
            contentIds[index] = nextId++
            imageIds[index] = nextId++
        }
        val infoId = nextId
        val maxId = infoId

        fun write(text: String) = out.write(text.toByteArray(Charsets.ISO_8859_1))
        fun beginObject(id: Int) {
            offsets[id] = out.size()
            write("$id 0 obj\n")
        }

        fun endObject() = write("endobj\n")

        write("%PDF-1.7\n")
        out.write(byteArrayOf(0x25, 0xE2.toByte(), 0xE3.toByte(), 0xCF.toByte(), 0xD3.toByte(), 0x0A))

        // 1: catalog
        beginObject(1)
        write("<< /Type /Catalog /Pages 2 0 R >>\n")
        endObject()

        // 2: page tree
        beginObject(2)
        write("<< /Type /Pages /Count ${pages.size} /Kids [")
        pageIds.forEach { write(" $it 0 R") }
        write(" ] >>\n")
        endObject()

        pages.forEachIndexed { index, page ->
            val widthPt = fmt(page.widthPt)
            val heightPt = fmt(page.heightPt)

            beginObject(pageIds[index])
            write(
                "<< /Type /Page /Parent 2 0 R /MediaBox [0 0 $widthPt $heightPt] " +
                    "/Resources << /XObject << /Im0 ${imageIds[index]} 0 R >> " +
                    "/ProcSet [/PDF /ImageC] >> /Contents ${contentIds[index]} 0 R >>\n"
            )
            endObject()

            val content = "q $widthPt 0 0 $heightPt 0 0 cm /Im0 Do Q\n".toByteArray(Charsets.ISO_8859_1)
            beginObject(contentIds[index])
            write("<< /Length ${content.size} >>\nstream\n")
            out.write(content)
            write("endstream\n")
            endObject()

            beginObject(imageIds[index])
            write(
                "<< /Type /XObject /Subtype /Image " +
                    "/Width ${page.pixelWidth} /Height ${page.pixelHeight} " +
                    "/ColorSpace /DeviceRGB /BitsPerComponent 8 " +
                    "/Filter /DCTDecode /Length ${page.jpeg.size} >>\nstream\n"
            )
            out.write(page.jpeg)
            write("\nendstream\n")
            endObject()
        }

        // document information dictionary
        beginObject(infoId)
        write("<<")
        metadata.title?.let { write(" /Title ${pdfString(it)}") }
        metadata.author?.let { write(" /Author ${pdfString(it)}") }
        metadata.subject?.let { write(" /Subject ${pdfString(it)}") }
        if (metadata.keywords.isNotEmpty()) {
            write(" /Keywords ${pdfString(metadata.keywords.joinToString(", "))}")
        }
        write(" /Creator ${pdfString(metadata.creator)}")
        write(" /Producer ${pdfString("compos-pdf")}")
        write(" /CreationDate ${pdfString(pdfDate())}")
        write(" >>\n")
        endObject()

        val xrefOffset = out.size()
        write("xref\n0 ${maxId + 1}\n")
        write("0000000000 65535 f \n")
        for (id in 1..maxId) {
            val offset = offsets[id] ?: 0
            write(String.format(Locale.US, "%010d 00000 n \n", offset))
        }
        write("trailer\n<< /Size ${maxId + 1} /Root 1 0 R /Info $infoId 0 R >>\n")
        write("startxref\n$xrefOffset\n%%EOF\n")

        return out.toByteArray()
    }

    private fun fmt(value: Float): String = String.format(Locale.US, "%.3f", value)

    private fun pdfDate(): String {
        val formatter = DateTimeFormatter.ofPattern("yyyyMMddHHmmss", Locale.US)
            .withZone(ZoneOffset.UTC)
        return "D:${formatter.format(Instant.now())}Z"
    }

    /** ASCII strings are written literally, everything else as UTF-16BE hex string. */
    private fun pdfString(value: String): String {
        val ascii = value.all { it.code in 32..126 }
        if (ascii) {
            val escaped = buildString {
                value.forEach { char ->
                    when (char) {
                        '(', ')', '\\' -> append('\\').append(char)
                        else -> append(char)
                    }
                }
            }
            return "($escaped)"
        }
        val builder = StringBuilder("<FEFF")
        value.forEach { char ->
            builder.append(String.format(Locale.US, "%04X", char.code))
        }
        return builder.append('>').toString()
    }
}
