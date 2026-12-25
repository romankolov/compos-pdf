/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.internal

import androidx.compose.runtime.withFrameNanos
import kotlinx.coroutines.delay

/**
 * Waits for the next Compose frame.
 *
 * Falls back to a plain delay when the calling coroutine has no [androidx.compose.runtime.MonotonicFrameClock]
 * in its context - which happens when [io.github.romankolov.composepdf.PdfGeneratorState.export] is
 * called from an arbitrary dispatcher instead of a composition scoped one.
 */
internal suspend fun awaitFrame() {
    try {
        withFrameNanos { }
    } catch (_: IllegalStateException) {
        delay(16L)
    }
}

/** Waits for [frames] Compose frames so layout, composition and drawing settle. */
internal suspend fun awaitFrames(frames: Int = 2) {
    repeat(frames.coerceAtLeast(1)) { awaitFrame() }
}
