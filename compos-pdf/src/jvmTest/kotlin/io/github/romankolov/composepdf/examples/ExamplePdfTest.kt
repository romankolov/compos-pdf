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
package io.github.romankolov.composepdf.examples

import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.runComposeUiTest
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.romankolov.composepdf.PdfCaptureHost
import io.github.romankolov.composepdf.PdfConfig
import io.github.romankolov.composepdf.PdfMargins
import io.github.romankolov.composepdf.PdfMetadata
import io.github.romankolov.composepdf.PdfPageSize
import io.github.romankolov.composepdf.PdfResult
import io.github.romankolov.composepdf.PdfScrollHandle
import io.github.romankolov.composepdf.rememberPdfGenerator
import java.io.File
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Renders the example documents and writes them to `build/ci-out`, where CI picks them up and
 * publishes them as build artifacts.
 */
@OptIn(ExperimentalTestApi::class)
class ExamplePdfTest {

    private val outputDir: File = File("build/ci-out/examples").apply { mkdirs() }

    @Test
    fun invoiceExample() = runComposeUiTest {
        val pdf = export("invoice.pdf", config = a4("Invoice #2026-0042")) { InvoiceDocument() }

        assertTrue(pdf.pageCount == 1, "the invoice fits on a single page, got ${pdf.pageCount}")
    }

    @Test
    fun longReportExample() = runComposeUiTest {
        val pdf = export("long-report.pdf", config = a4("Engineering report")) {
            ThemedLongReport()
        }

        assertTrue(pdf.pageCount >= 4, "the report should span several pages, got ${pdf.pageCount}")
    }

    @Test
    fun lazyListExample() = runComposeUiTest {
        var result: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator(a4("Lazy list capture"))
            val listState = rememberLazyListState()
            PdfCaptureHost(generator, scrollHandle = PdfScrollHandle(listState)) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    items(200) { index ->
                        Text("Row ${index + 1}: captured by scrolling through the lazy list")
                        Button(onClick = {}) { Text("Action") }
                    }
                }
            }
            LaunchedEffect(Unit) {
                result = generator.export(
                    decorator = { scope ->
                        scope.drawFooterText(
                            "Page ${scope.info.pageNumber} of ${scope.info.pageCount}",
                            TextStyle(fontSize = 10.sp, fontWeight = FontWeight.Medium),
                        )
                    }
                )
            }
        }

        val pdf = awaitExport { result }
        write("lazy-list.pdf", pdf.bytes)
        assertTrue(pdf.pageCount >= 5, "expected multiple pages, got ${pdf.pageCount}")
    }

    // ---------------------------------------------------------------------------------------

    private fun a4(title: String) = PdfConfig(
        pageSize = PdfPageSize.A4,
        margins = PdfMargins.all(32.dp),
        renderDpi = 150,
        metadata = PdfMetadata(title = title, author = "compos-pdf", subject = "Example document"),
    )

    private fun androidx.compose.ui.test.ComposeUiTest.export(
        fileName: String,
        config: PdfConfig,
        content: @Composable () -> Unit,
    ): PdfResult.Success {
        var result: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator(config)
            PdfCaptureHost(generator) { content() }
            LaunchedEffect(Unit) {
                result = generator.export(
                    decorator = { scope ->
                        scope.drawFooterRightText(
                            "${scope.info.pageNumber} / ${scope.info.pageCount}",
                            TextStyle(fontSize = 10.sp),
                        )
                    }
                )
            }
        }
        val pdf = awaitExport { result }
        write(fileName, pdf.bytes)
        return pdf
    }

    private fun androidx.compose.ui.test.ComposeUiTest.awaitExport(
        timeoutMillis: Long = 120_000,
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

    private fun write(fileName: String, bytes: ByteArray) {
        val file = File(outputDir, fileName)
        file.writeBytes(bytes)
        println("wrote ${file.absolutePath} (${bytes.size} bytes)")
    }
}
