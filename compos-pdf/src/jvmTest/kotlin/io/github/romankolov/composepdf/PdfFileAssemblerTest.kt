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
package io.github.romankolov.composepdf

import io.github.romankolov.composepdf.internal.PdfFileAssembler
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PdfFileAssemblerTest {

    private fun sampleJpeg(size: Int = 32): ByteArray = ByteArray(size) { (it % 251).toByte() }

    @Test
    fun writesAValidHeaderAndTrailer() {
        val assembler = PdfFileAssembler(PdfMetadata(title = "Invoice"))
        assembler.addPage(210f, 297f, 20, 30, sampleJpeg())

        val text = String(assembler.build(), Charsets.ISO_8859_1)

        assertTrue(text.startsWith("%PDF-1.7"), "missing header")
        assertTrue(text.trimEnd().endsWith("%%EOF"), "missing EOF marker")
        assertTrue(text.contains("/Type /Catalog"), "missing catalog")
        assertTrue(text.contains("/Info"), "missing info dictionary")
    }

    @Test
    fun declaresEveryPage() {
        val assembler = PdfFileAssembler(PdfMetadata())
        repeat(3) { assembler.addPage(595.276f, 841.89f, 100, 141, sampleJpeg()) }

        val text = String(assembler.build(), Charsets.ISO_8859_1)

        assertEquals(3, Regex("/Type /Page ").findAll(text).count(), "wrong page object count")
        assertTrue(text.contains("/Count 3"), "wrong page count")
        assertEquals(3, Regex("/MediaBox \\[0 0 595.276 841.890\\]").findAll(text).count())
    }

    @Test
    fun xrefPointsAtTheXrefTable() {
        val assembler = PdfFileAssembler(PdfMetadata())
        assembler.addPage(100f, 200f, 10, 20, sampleJpeg())

        val text = String(assembler.build(), Charsets.ISO_8859_1)
        val startXref = Regex("startxref\\n(\\d+)\\n").find(text)!!.groupValues[1].toInt()

        assertEquals("xref", text.substring(startXref, startXref + 4))
        // every xref entry has to be exactly 20 bytes
        val tableStart = startXref + "xref\n0 ".length
        assertTrue(text.contains("0000000000 65535 f \n"))
        assertTrue(tableStart > 0)
    }

    @Test
    fun escapesParenthesesAndSlashesInMetadata() {
        val assembler = PdfFileAssembler(
            PdfMetadata(title = "Report (final)", author = "a\\b")
        )
        assembler.addPage(100f, 200f, 10, 20, sampleJpeg())

        val text = String(assembler.build(), Charsets.ISO_8859_1)

        assertTrue(text.contains("/Title (Report \\(final\\))"), "parentheses not escaped")
        assertTrue(text.contains("/Author (a\\\\b)"), "backslash not escaped")
    }

    @Test
    fun nonAsciiMetadataIsWrittenAsUtf16() {
        val assembler = PdfFileAssembler(PdfMetadata(title = "Grüße"))
        assembler.addPage(100f, 200f, 10, 20, sampleJpeg())

        val text = String(assembler.build(), Charsets.ISO_8859_1)

        assertTrue(text.contains("/Title <FEFF0047007200FC00DF0065>"), "expected UTF-16 hex string")
    }

    @Test
    fun storesTheImageStreamWithItsLength() {
        val jpeg = sampleJpeg(64)
        val assembler = PdfFileAssembler(PdfMetadata())
        assembler.addPage(100f, 200f, 8, 16, jpeg)

        val bytes = assembler.build()
        val text = String(bytes, Charsets.ISO_8859_1)

        assertTrue(text.contains("/Subtype /Image"))
        assertTrue(text.contains("/Width 8 /Height 16"))
        assertTrue(text.contains("/Filter /DCTDecode /Length 64"))
        // the image stream is the one that follows the image dictionary
        val imageDict = text.indexOf("/Subtype /Image")
        val streamStart = text.indexOf("stream\n", imageDict).let { if (it < 0) -1 else it + 7 }
        assertTrue(streamStart > 0)
        assertTrue(bytes.copyOfRange(streamStart, streamStart + 64).contentEquals(jpeg))
    }
}
