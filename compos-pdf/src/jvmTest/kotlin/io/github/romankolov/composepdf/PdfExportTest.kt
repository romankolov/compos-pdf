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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.awt.image.BufferedImage
import java.io.ByteArrayInputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

/**
 * End to end tests: a real composition is captured, paginated, rasterised and written into a PDF
 * file which is then parsed again to verify page count and rendered pixels.
 */
@OptIn(ExperimentalTestApi::class)
class PdfExportTest {

    private val config = PdfConfig(
        pageSize = PdfPageSize.A4,
        margins = PdfMargins.all(24.dp),
        // keep raster and content pixels 1:1 so pixel assertions stay simple
        renderDpi = 72,
        jpegQuality = 100,
    )

    @Test
    fun tallCompositionIsSplitIntoPages() = runComposeUiTest {
        var result: PdfResult? = null

        setContent {
            val generator = rememberPdfGenerator(config)
            PdfCaptureHost(generator) { TwoToneContent() }
            LaunchedEffect(Unit) { result = generator.export() }
        }

        val pdf = awaitExport { result }
        assertEquals(3, pdf.pageCount, "2100px of content on ~794px pages needs three pages")

        val images = decodePages(pdf.bytes)
        assertEquals(3, images.size)

        val first = images[0]
        assertColorAt(first, x = 300, y = 60, expected = Color.Red, message = "first page header")
        assertColorAt(first, x = 300, y = 400, expected = Color.Blue, message = "first page body")

        val last = images[2]
        assertColorAt(last, x = 300, y = 200, expected = Color.Blue, message = "third page body")
        assertColorAt(last, x = 300, y = 700, expected = Color.White, message = "third page tail")
    }

    @Test
    fun explicitPageBreakStartsANewPage() = runComposeUiTest {
        var result: PdfResult? = null

        setContent {
            val generator = rememberPdfGenerator(config)
            PdfCaptureHost(generator) {
                Column(Modifier.fillMaxWidth()) {
                    Box(Modifier.fillMaxWidth().height(200.dp).background(Color.Red))
                    PdfPageBreak()
                    Box(Modifier.fillMaxWidth().height(200.dp).background(Color.Blue))
                }
            }
            LaunchedEffect(Unit) { result = generator.export() }
        }

        val pdf = awaitExport { result }
        assertEquals(2, pdf.pageCount, "the break marker has to start a second page")

        val images = decodePages(pdf.bytes)
        assertColorAt(images[0], x = 300, y = 50, expected = Color.Red)
        assertColorAt(images[1], x = 300, y = 50, expected = Color.Blue)
    }

    @Test
    fun pageDecoratorDrawsPageNumbers() = runComposeUiTest {
        var result: PdfResult? = null

        setContent {
            val generator = rememberPdfGenerator(config)
            PdfCaptureHost(generator) {
                Column(Modifier.fillMaxWidth()) {
                    repeat(6) {
                        Box(Modifier.fillMaxWidth().height(300.dp).background(Color.LightGray))
                    }
                }
            }
            LaunchedEffect(Unit) {
                result = generator.export(
                    decorator = { scope ->
                        scope.drawFooterText(
                            text = "Page ${scope.info.pageNumber} / ${scope.info.pageCount}",
                            style = TextStyle(fontSize = 24.sp, color = Color.Black),
                        )
                    }
                )
            }
        }

        val pdf = awaitExport { result }
        assertTrue(pdf.pageCount >= 2)
        val images = decodePages(pdf.bytes)
        // the footer lives in the bottom margin, below the 3000px of content of the first page
        assertTrue(
            hasDarkPixels(images[0], fromY = 800, toY = 842),
            "expected footer text in the bottom margin of page 1",
        )
        assertTrue(
            hasDarkPixels(images.last(), fromY = 800, toY = 842),
            "expected footer text in the bottom margin of the last page",
        )
    }

    @Test
    fun lazyListIsPagedByScrollingThroughIt() = runComposeUiTest {
        var result: PdfResult? = null

        setContent {
            val generator = rememberPdfGenerator(config)
            val listState = rememberLazyListState()
            PdfCaptureHost(generator, scrollHandle = PdfScrollHandle(listState)) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().height(794.dp)) {
                    items(60) { index ->
                        Box(
                            Modifier.fillMaxWidth().height(100.dp).background(
                                if (index % 2 == 0) Color.Green else Color.Blue
                            )
                        ) {
                            Text("Row $index")
                        }
                    }
                }
            }
            LaunchedEffect(Unit) { result = generator.export() }
        }

        val pdf = awaitExport { result }
        assertTrue(pdf.pageCount >= 5, "expected several pages, got ${pdf.pageCount}")

        val images = decodePages(pdf.bytes)
        assertEquals(pdf.pageCount, images.size)
        // every page has to contain content (a non white pixel somewhere in the body)
        images.forEachIndexed { index, image ->
            assertTrue(
                hasNonWhitePixels(image, fromY = 30, toY = 700),
                "page ${index + 1} of the lazy list capture is blank",
            )
        }
    }

    @Test
    fun exportWithoutHostFailsGracefully() = runComposeUiTest {
        var result: PdfResult? = null

        setContent {
            val generator = rememberPdfGenerator()
            LaunchedEffect(Unit) { result = generator.export() }
        }

        val failure = awaitResult { result }
        assertTrue(failure is PdfResult.Failure, "expected a failure, got $failure")
        assertTrue(failure.error is PdfCaptureException)
    }

    // ---------------------------------------------------------------------------------------

    @Composable
    private fun TwoToneContent() {
        Column(Modifier.fillMaxWidth().width(400.dp)) {
            Box(Modifier.fillMaxWidth().height(100.dp).background(Color.Red))
            Box(Modifier.fillMaxWidth().height(2000.dp).background(Color.Blue))
        }
    }

    private fun androidx.compose.ui.test.ComposeUiTest.awaitExport(
        resultProvider: () -> PdfResult?,
    ): PdfResult.Success = awaitResult(resultProvider = resultProvider).getOrThrow()

    /** Advances frames and forces renders until the export coroutine produced a result. */
    private fun androidx.compose.ui.test.ComposeUiTest.awaitResult(
        timeoutMillis: Long = 60_000,
        resultProvider: () -> PdfResult?,
    ): PdfResult {
        val deadline = System.currentTimeMillis() + timeoutMillis
        while (resultProvider() == null) {
            check(System.currentTimeMillis() < deadline) { "the export did not finish in time" }
            mainClock.advanceTimeByFrame()
            runCatching { onRoot().captureToImage() }
        }
        return assertNotNull(resultProvider())
    }

    private fun decodePages(pdf: ByteArray): List<BufferedImage> =
        extractJpegs(pdf).map { bytes ->
            assertNotNull(ImageIO.read(ByteArrayInputStream(bytes)), "could not decode page image")
        }

    private fun extractJpegs(pdf: ByteArray): List<ByteArray> {
        val text = String(pdf, Charsets.ISO_8859_1)
        val marker = "/Filter /DCTDecode /Length "
        val images = mutableListOf<ByteArray>()
        var index = 0
        while (true) {
            val dictIndex = text.indexOf(marker, index)
            if (dictIndex < 0) break
            val lengthStart = dictIndex + marker.length
            val lengthEnd = text.indexOf(' ', lengthStart)
            val length = text.substring(lengthStart, lengthEnd).toInt()
            val streamStart = text.indexOf("stream\n", lengthEnd) + "stream\n".length
            images += pdf.copyOfRange(streamStart, streamStart + length)
            index = streamStart + length
        }
        return images
    }

    private fun assertColorAt(
        image: BufferedImage,
        x: Int,
        y: Int,
        expected: Color,
        tolerance: Int = 40,
        message: String = "",
    ) {
        val rgb = image.getRGB(x.coerceIn(0, image.width - 1), y.coerceIn(0, image.height - 1))
        val actual = Color(rgb)
        val matches = kotlin.math.abs(actual.red - expected.red) * 255 < tolerance &&
            kotlin.math.abs(actual.green - expected.green) * 255 < tolerance &&
            kotlin.math.abs(actual.blue - expected.blue) * 255 < tolerance
        assertTrue(
            matches,
            "$message: expected $expected at ($x, $y) but found $actual",
        )
    }

    private fun hasDarkPixels(image: BufferedImage, fromY: Int, toY: Int): Boolean {
        for (y in fromY until minOf(toY, image.height)) {
            for (x in 0 until image.width step 2) {
                val color = Color(image.getRGB(x, y))
                if (color.red < 0.3f && color.green < 0.3f && color.blue < 0.3f) return true
            }
        }
        return false
    }

    private fun hasNonWhitePixels(image: BufferedImage, fromY: Int, toY: Int): Boolean {
        for (y in fromY until minOf(toY, image.height)) {
            for (x in 0 until image.width step 2) {
                val color = Color(image.getRGB(x, y))
                if (color.red < 0.95f || color.green < 0.95f || color.blue < 0.95f) return true
            }
        }
        return false
    }
}
