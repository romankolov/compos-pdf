/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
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
