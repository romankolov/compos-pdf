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
package io.github.romankolov.composepdf.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import io.github.romankolov.composepdf.PdfCaptureHost
import io.github.romankolov.composepdf.PdfConfig
import io.github.romankolov.composepdf.PdfMargins
import io.github.romankolov.composepdf.PdfMetadata
import io.github.romankolov.composepdf.PdfPageBreak
import io.github.romankolov.composepdf.PdfPageSize
import io.github.romankolov.composepdf.PdfScrollHandle
import io.github.romankolov.composepdf.rememberPdfGenerator
import kotlinx.coroutines.launch
import java.io.File

private val A4 = PdfConfig(
    pageSize = PdfPageSize.A4,
    margins = PdfMargins.all(32.dp),
    renderDpi = 200,
    metadata = PdfMetadata(title = "compos-pdf sample", author = "compos-pdf"),
)

fun main() = application {
    Window(onCloseRequest = ::exitApplication, title = "compos-pdf sample") {
        MaterialTheme {
            SampleApp()
        }
    }
}

@Composable
private fun SampleApp() {
    var lastExport by remember { mutableStateOf<String?>(null) }

    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(20.dp)) {
            Text("compos-pdf", fontSize = 28.sp, fontWeight = FontWeight.Bold)
            Text(
                "Compose composables to PDF - auto paginated, no HTML, no WebView.",
                fontSize = 13.sp,
                color = Color.Gray,
            )
            Spacer(Modifier.height(16.dp))

            val scroll = rememberScrollState()
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(scroll)) {
                DemoCard(
                    title = "1 · Invoice (single page)",
                    description = "A classic invoice layout, captured exactly as it is composed.",
                    fileName = "invoice.pdf",
                    onExported = { lastExport = it },
                ) {
                    InvoiceContent()
                }

                Spacer(Modifier.height(16.dp))

                DemoCard(
                    title = "2 · Long report (auto paged)",
                    description = "40 sections plus explicit PdfPageBreak() markers; the exporter splits " +
                        "the content into as many pages as needed.",
                    fileName = "report.pdf",
                    onExported = { lastExport = it },
                ) {
                    ReportContent()
                }

                Spacer(Modifier.height(16.dp))

                DemoCard(
                    title = "3 · LazyColumn (paged by scrolling)",
                    description = "A lazy list cannot be measured without a viewport, so the exporter " +
                        "scrolls through it one page at a time.",
                    fileName = "lazy-list.pdf",
                    withScrollHandle = true,
                    onExported = { lastExport = it },
                ) {
                    LazyContent()
                }
            }

            lastExport?.let { path ->
                Spacer(Modifier.height(12.dp))
                Text("Last export: $path", fontSize = 12.sp, color = Color(0xFF2E7D32))
            }
        }
    }
}

@Composable
private fun DemoCard(
    title: String,
    description: String,
    fileName: String,
    withScrollHandle: Boolean = false,
    onExported: (String) -> Unit,
    content: @Composable () -> Unit,
) {
    val generator = rememberPdfGenerator(A4)
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var isExporting by remember { mutableStateOf(false) }

    // The capture host is invisible, so the demo documents are rendered next to it for preview.
    Box {
        PdfCaptureHost(
            generator = generator,
            scrollHandle = if (withScrollHandle) PdfScrollHandle(listState) else null,
        ) {
            if (withScrollHandle) {
                LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
                    items(200) { index -> RowRow(index) }
                }
            } else {
                content()
            }
        }
    }

    Card {
        Column(Modifier.padding(16.dp)) {
            Text(title, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(description, fontSize = 12.sp, color = Color.Gray)
            Spacer(Modifier.height(12.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Button(
                    enabled = !isExporting,
                    onClick = {
                        scope.launch {
                            isExporting = true
                            val result = generator.export(
                                decorator = { pageScope ->
                                    pageScope.drawFooterText(
                                        text = "compos-pdf · page ${pageScope.info.pageNumber} of ${pageScope.info.pageCount}",
                                        style = TextStyle(fontSize = 9.sp, color = Color.Gray),
                                    )
                                }
                            )
                            isExporting = false
                            if (result is io.github.romankolov.composepdf.PdfResult.Success) {
                                val file = File(System.getProperty("user.home"), "compos-pdf-examples/$fileName")
                                file.parentFile?.mkdirs()
                                file.writeBytes(result.bytes)
                                onExported("${file.absolutePath} (${result.pageCount} pages, ${result.bytes.size / 1024} KB)")
                            } else if (result is io.github.romankolov.composepdf.PdfResult.Failure) {
                                onExported("failed: ${result.error.message}")
                            }
                        }
                    }
                ) {
                    Text(if (isExporting) "Exporting…" else "Export PDF")
                }

                // A lifecycle demo: pages can be re-exported with different geometry at any time.
                Button(
                    enabled = !isExporting,
                    onClick = {
                        generator.config = generator.config.copy(pageSize = PdfPageSize.Letter)
                        onExported("configuration switched to US Letter - export again to compare")
                    }
                ) {
                    Text("Switch to Letter")
                }
            }
        }
    }
}

@Composable
private fun RowRow(index: Int) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier.width(24.dp).height(24.dp).background(Color(0xFFE3F2FD), RoundedCornerShape(4.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Text("${index + 1}", fontSize = 9.sp)
        }
        Spacer(Modifier.width(8.dp))
        Text("Lazy row ${index + 1}", fontSize = 11.sp)
    }
}

@Composable
private fun InvoiceContent() {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Text("compos-pdf", fontSize = 24.sp, fontWeight = FontWeight.Bold)
            Column(horizontalAlignment = Alignment.End) {
                Text("INVOICE", fontWeight = FontWeight.SemiBold)
                Text("#2026-0042", fontSize = 11.sp, color = Color.Gray)
            }
        }
        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(12.dp))
        repeat(6) { index ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
                Text("Item ${index + 1}: Compose to PDF feature", Modifier.weight(1f), fontSize = 11.sp)
                Text("${(index + 1) * 49}.00 €", fontSize = 11.sp)
            }
        }
        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Text("Rendered from a composable - no HTML involved.", fontSize = 10.sp, color = Color.Gray)
    }
}

@Composable
private fun ReportContent() {
    Column(Modifier.fillMaxWidth()) {
        Text("Engineering report", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        repeat(40) { index ->
            Text("${index + 1}. Section", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Text(
                "Content of section ${index + 1}. Page breaks are inserted automatically when this " +
                    "text would overflow the current page.",
                fontSize = 11.sp,
                color = Color(0xFF333333),
            )
            Spacer(Modifier.height(8.dp))
            if ((index + 1) % 10 == 0) {
                PdfPageBreak()
            }
        }
    }
}

@Composable
private fun LazyContent() {
    // Rendered into the invisible host, see DemoCard.
    LaunchedEffect(Unit) { }
}
