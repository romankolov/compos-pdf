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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import io.github.romankolov.composepdf.internal.CaptureSession

/**
 * Marks an explicit page boundary inside a captured composition.
 *
 * The marker itself is zero sized, it only tells the paginator that the next page should start
 * here - provided that at least [PageBreakPolicy.minFillRatio] of the current page has been
 * filled, so a marker never produces a nearly empty page.
 *
 * ```kotlin
 * Column {
 *     CoverPage()
 *     PdfPageBreak()
 *     TableOfContents()
 * }
 * ```
 */
@Composable
public fun PdfPageBreak() {
    val session = LocalPdfCaptureSession.current
    if (session == null) {
        Spacer(Modifier.height(0.dp))
        return
    }
    val id = remember { nextBreakId() }
    DisposableEffect(session, id) {
        onDispose { session.onBreakRemoved(id) }
    }
    Spacer(
        Modifier
            .height(0.dp)
            .onGloballyPositioned { coordinates: LayoutCoordinates ->
                session.onBreakPlaced(id, coordinates)
            }
    )
}

private var breakIdCounter: Int = 0

private fun nextBreakId(): Int = ++breakIdCounter

/** Session of the enclosing [PdfCaptureHost]; `null` outside of a capture. */
internal val LocalPdfCaptureSession: ProvidableCompositionLocal<CaptureSession?> =
    staticCompositionLocalOf { null }
