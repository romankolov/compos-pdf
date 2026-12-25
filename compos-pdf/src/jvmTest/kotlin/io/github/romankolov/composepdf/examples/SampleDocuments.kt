/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.examples

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.romankolov.composepdf.LocalPdfTaskTracker
import io.github.romankolov.composepdf.PdfPageBreak
import io.github.romankolov.composepdf.PdfPageDecorator
import kotlinx.coroutines.delay

// ---------------------------------------------------------------------------------------------
// Documents
// ---------------------------------------------------------------------------------------------

/**
 * Letter landscape showcase: a wide table with zebra stripes and a repeated header row.
 *
 * Covers `PdfOrientation.Landscape`, `PdfMargins.symmetric` and pagination of a table that is wider
 * than it is tall - each page continues the table where the previous one stopped.
 */
@Composable
fun LandscapeTableDocument() {
    Column(Modifier.fillMaxWidth()) {
        Text("Warehouse inventory", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "US Letter · landscape · symmetric margins · zebra striped table",
            fontSize = 11.sp,
            color = Color(0xFF64748B),
        )
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth().background(Color(0xFF1E3A8A)).padding(8.dp)) {
            Text("SKU", Modifier.weight(0.9f), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("Description", Modifier.weight(3f), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("Qty", Modifier.weight(0.6f), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("Unit", Modifier.weight(0.9f), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
            Text("Total", Modifier.weight(0.9f), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
        }

        repeat(44) { index ->
            val quantity = (index % 7) + 1
            val unit = 12 + index
            Row(
                Modifier
                    .fillMaxWidth()
                    .background(if (index % 2 == 0) Color(0xFFF1F5F9) else Color.White)
                    .padding(horizontal = 8.dp, vertical = 6.dp),
            ) {
                Text("SKU-${1000 + index}", Modifier.weight(0.9f), fontSize = 10.sp)
                Text("Replacement part ${index + 1} for the pagination module", Modifier.weight(3f), fontSize = 10.sp)
                Text("$quantity", Modifier.weight(0.6f), fontSize = 10.sp)
                Text("$unit.50 €", Modifier.weight(0.9f), fontSize = 10.sp)
                Text("${unit * quantity}.00 €", Modifier.weight(0.9f), fontSize = 10.sp)
            }
        }

        Spacer(Modifier.height(12.dp))
        HorizontalDivider()
        Spacer(Modifier.height(6.dp))
        Text("44 line items · paginated automatically", fontSize = 10.sp, color = Color(0xFF64748B))
    }
}

/**
 * A brochure with a full bleed cover page, a table of contents and a `PdfPageBreak()` after every
 * chapter.
 *
 * Exported twice in the sample catalogue - once with
 * [io.github.romankolov.composepdf.PageBreakPolicy.Smart] and once with `FillPages` - to show what
 * honouring explicit breaks changes: `Smart` produces one page per chapter, `FillPages` packs the
 * same content into as few pages as possible.
 */
@Composable
fun BrochureDocument() {
    Column(Modifier.fillMaxWidth()) {
        Column(
            Modifier
                .fillMaxWidth()
                .height(520.dp)
                .background(Color(0xFF0F172A))
                .padding(36.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            Text("compos-pdf", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(8.dp))
            Text("sample catalogue · 2026", color = Color(0xFF93C5FD), fontSize = 15.sp)
            Spacer(Modifier.height(24.dp))
            Text(
                "This cover page is followed by an explicit PdfPageBreak(), so it always stands on its own.",
                color = Color(0xFFCBD5E1),
                fontSize = 11.sp,
            )
        }

        PdfPageBreak()

        Text("Contents", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        repeat(6) { index ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                Text("Chapter ${index + 1}", Modifier.weight(1f), fontSize = 12.sp)
                Text("page ${index + 3}", fontSize = 12.sp, color = Color(0xFF64748B))
            }
        }

        PdfPageBreak()

        repeat(6) { chapter ->
            Column(Modifier.fillMaxWidth().padding(top = 12.dp)) {
                Text("Chapter ${chapter + 1}", fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(6.dp))
                Text(
                    "Every chapter ends with a PdfPageBreak(): with PageBreakPolicy.Smart the " +
                        "paginator starts a new page at each marker (as long as the page it ends is " +
                        "filled to at least 15 %), while PageBreakPolicy.FillPages ignores the " +
                        "markers and cuts wherever the page body ends.",
                    fontSize = 11.sp,
                    color = Color(0xFF334155),
                )
                Spacer(Modifier.height(10.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .background(Color(0xFFEFF6FF), RoundedCornerShape(6.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("chapter ${chapter + 1} illustration", fontSize = 10.sp, color = Color(0xFF3B82F6))
                }
            }
            PdfPageBreak()
        }
    }
}

/**
 * A plain report used to demonstrate header/rule/footer decorations on every page.
 */
@Composable
fun LetterheadReportDocument() {
    Column(Modifier.fillMaxWidth()) {
        Text("Quarterly engineering report", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text("Q4 2026 · Arena Labs", fontSize = 11.sp, color = Color(0xFF64748B))
        Spacer(Modifier.height(16.dp))
        repeat(18) { index ->
            Text("${index + 1}. Highlights", fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                "The capture pipeline records the composition once and replays it for every page, so " +
                    "the cost of a 20 page document is 20 draw passes rather than 20 layout passes. " +
                    "Decorations are drawn afterwards, in PDF points, which keeps page numbers crisp " +
                    "at any render resolution.",
                fontSize = 11.sp,
                color = Color(0xFF334155),
            )
            Spacer(Modifier.height(14.dp))
            HorizontalDivider(color = Color(0xFFE2E8F0))
            Spacer(Modifier.height(14.dp))
        }
    }
}

/**
 * Small one page document, reused by the page size showcase and the multi document sample.
 */
@Composable
fun MenuDocument() {
    Column(Modifier.fillMaxWidth()) {
        Text("compos-pdf", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text("one composable, any page geometry", fontSize = 11.sp, color = Color(0xFF64748B))
        Spacer(Modifier.height(16.dp))
        listOf(
            "Automatic pagination" to "tall content is sliced, never clipped",
            "Explicit breaks" to "PdfPageBreak() + PageBreakPolicy",
            "Scroll & lazy capture" to "PdfScrollHandle(LazyListState | ScrollState)",
            "Decorations" to "headers, footers, page numbers, raw DrawScope",
            "Metadata" to "title, author, subject, keywords, creator",
            "Raster control" to "renderDpi + jpegQuality on the JVM target",
        ).forEach { (feature, detail) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(6.dp).height(24.dp).background(Color(0xFF2563EB), RoundedCornerShape(3.dp)))
                Spacer(Modifier.width(10.dp))
                Column {
                    Text(feature, fontSize = 12.sp, fontWeight = FontWeight.Medium)
                    Text(detail, fontSize = 10.sp, color = Color(0xFF64748B))
                }
            }
        }
    }
}

/**
 * Content inside `Modifier.verticalScroll`, captured through a
 * [io.github.romankolov.composepdf.PdfScrollHandle] built from the [scrollState].
 */
@Composable
fun ScrolledColumnDocument(scrollState: ScrollState) {
    Column(
        Modifier
            .fillMaxWidth()
            .fillMaxHeight()
            .verticalScroll(scrollState),
    ) {
        Text("Scrollable column", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "Captured through PdfScrollHandle(ScrollState) - one page per viewport.",
            fontSize = 11.sp,
            color = Color(0xFF64748B),
        )
        Spacer(Modifier.height(16.dp))
        repeat(160) { index ->
            Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", Modifier.width(34.dp), fontSize = 10.sp, color = Color(0xFF94A3B8))
                Text("Timeline entry ${index + 1}: the export scrolls this column one page at a time.", fontSize = 11.sp)
            }
        }
    }
}

/**
 * Content that only becomes visible after asynchronous work, registered with
 * [io.github.romankolov.composepdf.PdfTaskTracker] - the exporter waits for it before recording.
 */
@Composable
fun AsyncBadgeDocument() {
    val tracker = LocalPdfTaskTracker.current
    var loaded by remember { mutableStateOf(false) }

    LaunchedEffect(tracker) {
        if (tracker == null) {
            loaded = true
        } else {
            tracker.runTask("badge") {
                delay(250)
                loaded = true
            }
        }
    }

    Column(Modifier.fillMaxWidth()) {
        Text("Asynchronous content", fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Text(
            "The green panel below only exists after a 250 ms delay that is registered with " +
                "LocalPdfTaskTracker, so the export waits for it.",
            fontSize = 11.sp,
            color = Color(0xFF64748B),
        )
        Spacer(Modifier.height(16.dp))
        if (loaded) {
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(160.dp)
                    .background(Color(0xFF16A34A)),
                contentAlignment = Alignment.Center,
            ) {
                Text("loaded asynchronously", color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
            }
        } else {
            Text("loading…", fontSize = 12.sp, color = Color(0xFF94A3B8))
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Decorators
// ---------------------------------------------------------------------------------------------

/** Header rule, centred footer label and right aligned page numbers, drawn in PDF points. */
fun letterheadDecorator(): PdfPageDecorator = PdfPageDecorator { scope ->
    val info = scope.info
    val label = TextStyle(fontSize = 8.sp, color = Color(0xFF64748B))

    scope.drawHeaderText("compos-pdf · sample catalogue", label)
    scope.drawScope.drawLine(
        color = Color(0xFFCBD5E1),
        start = Offset(info.marginStartPx, info.marginTopPx - 10f),
        end = Offset(info.pageWidthPx - info.marginEndPx, info.marginTopPx - 10f),
        strokeWidth = 1f,
    )
    scope.drawScope.drawLine(
        color = Color(0xFFCBD5E1),
        start = Offset(info.marginStartPx, info.pageHeightPx - info.marginBottomPx + 10f),
        end = Offset(info.pageWidthPx - info.marginEndPx, info.pageHeightPx - info.marginBottomPx + 10f),
        strokeWidth = 1f,
    )
    scope.drawFooterText("rendered from a composable", label)
    scope.drawFooterRightText("${info.pageNumber} / ${info.pageCount}", label)
}

/** Page numbers only, skipping the cover page - the usual "no decoration on page 1" rule. */
fun numberedPagesExceptCoverDecorator(): PdfPageDecorator = PdfPageDecorator { scope ->
    if (scope.info.index == 0) return@PdfPageDecorator
    scope.drawFooterRightText(
        "page ${scope.info.pageNumber} of ${scope.info.pageCount}",
        TextStyle(fontSize = 9.sp, color = Color(0xFF1E293B)),
    )
}

/** Small helper for documents that only need a page number in the bottom right corner. */
fun pageNumberDecorator(): PdfPageDecorator = PdfPageDecorator { scope ->
    scope.drawFooterRightText(
        "${scope.info.pageNumber} / ${scope.info.pageCount}",
        TextStyle(fontSize = 10.sp),
    )
}
