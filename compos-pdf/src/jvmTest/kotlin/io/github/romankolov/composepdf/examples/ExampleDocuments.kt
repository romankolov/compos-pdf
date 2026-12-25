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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.romankolov.composepdf.PdfPageBreak

/**
 * A one page document: a simple invoice. Shows that plain Compose UI turns into a print ready
 * document without any HTML/XML in between.
 */
@Composable
fun InvoiceDocument() {
    Column(Modifier.fillMaxWidth()) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column {
                Text("compos-pdf", fontSize = 28.sp, fontWeight = FontWeight.Bold)
                Text("Compose to PDF, without HTML", fontSize = 12.sp, color = Color.Gray)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("INVOICE", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
                Text("#2026-0042", fontSize = 12.sp, color = Color.Gray)
                Text("December 25, 2026", fontSize = 12.sp, color = Color.Gray)
            }
        }

        Spacer(Modifier.height(24.dp))
        HorizontalDivider()
        Spacer(Modifier.height(16.dp))

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(48.dp)) {
            Column {
                Text("Billed to", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text("Arena Labs", fontSize = 12.sp)
                Text("Some Street 1", fontSize = 12.sp)
                Text("50667 Köln, Germany", fontSize = 12.sp)
            }
            Column {
                Text("Payment", fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                Spacer(Modifier.height(4.dp))
                Text("Due within 14 days", fontSize = 12.sp)
                Text("IBAN DE00 0000 0000 0000", fontSize = 12.sp)
            }
        }

        Spacer(Modifier.height(28.dp))

        Row(Modifier.fillMaxWidth().background(Color(0xFFF2F2F7)).padding(8.dp)) {
            Text("Description", Modifier.weight(1f), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Qty", Modifier.width(60.dp), fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
            Text("Amount", Modifier.width(90.dp), fontWeight = FontWeight.SemiBold, fontSize = 12.sp, textAlign = TextAlign.End)
        }

        listOf(
            Triple("PDF renderer license", "1", "199.00 €"),
            Triple("Auto pagination module", "1", "99.00 €"),
            Triple("Support (12 months)", "1", "149.00 €"),
        ).forEach { (description, quantity, amount) ->
            Row(Modifier.fillMaxWidth().padding(vertical = 6.dp, horizontal = 8.dp)) {
                Text(description, Modifier.weight(1f), fontSize = 12.sp)
                Text(quantity, Modifier.width(60.dp), fontSize = 12.sp)
                Text(amount, Modifier.width(90.dp), fontSize = 12.sp, textAlign = TextAlign.End)
            }
        }

        HorizontalDivider()
        Spacer(Modifier.height(8.dp))
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
            Spacer(Modifier.weight(1f))
            Column(horizontalAlignment = Alignment.End) {
                Text("Total", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text("447.00 €", fontWeight = FontWeight.Bold, fontSize = 20.sp)
            }
        }

        Spacer(Modifier.height(32.dp))
        Box(
            Modifier.fillMaxWidth().background(Color(0xFFEAF3FF), RoundedCornerShape(8.dp)).padding(12.dp)
        ) {
            Text(
                "This document was rendered from a Compose composable tree - no WebView, no HTML, " +
                    "no external PDF service.",
                fontSize = 11.sp,
            )
        }
    }
}

/**
 * A long document that is automatically paginated: 40 sections, each with a heading and a
 * paragraph. Nothing in this composable knows about pages.
 */
@Composable
fun LongReportDocument(sections: Int = 40) {
    Column(Modifier.fillMaxWidth()) {
        Text("Engineering report", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "Automatically paginated into A4 pages",
            fontSize = 12.sp,
            color = Color.Gray,
        )
        Spacer(Modifier.height(16.dp))

        repeat(sections) { index ->
            Column(Modifier.fillMaxWidth().padding(vertical = 10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.width(6.dp).height(18.dp).background(Color(0xFF3D7EFF), RoundedCornerShape(3.dp))
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "${index + 1}. Section title of chapter ${index + 1}",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "This paragraph is part of the automatically paginated report. A page break is " +
                        "inserted whenever the content would overflow the current page, and the next " +
                        "page continues exactly where the previous one stopped.",
                    fontSize = 11.sp,
                    color = Color(0xFF333333),
                )
            }
            if ((index + 1) % 10 == 0) {
                PdfPageBreak()
                Text("Chapter marker after section ${index + 1}", fontSize = 10.sp, color = Color.Gray)
            }
            HorizontalDivider(color = Color(0xFFEEEEEE))
        }
    }
}

/** Material 3 typography is picked up by the capture automatically. */
@Composable
fun ThemedLongReport() {
    MaterialTheme {
        LongReportDocument()
    }
}
