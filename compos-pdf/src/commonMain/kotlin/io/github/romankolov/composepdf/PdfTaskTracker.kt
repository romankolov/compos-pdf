/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import io.github.romankolov.composepdf.internal.awaitFrame
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Tracks asynchronous work (remote images, custom fonts, ...) that has to finish before the
 * composition can be captured.
 *
 * The classic pitfall of "compose to PDF" libraries is guessing how long images need to load - a
 * fixed timeout either produces blank images or wastes time. Instead, report pending work while
 * the composition is running and the exporter waits until the counter drops to zero:
 *
 * ```kotlin
 * val tracker = LocalPdfTaskTracker.current
 * LaunchedEffect(url) {
 *     tracker?.runTask { image = loadImage(url) }
 * }
 * ```
 */
public class PdfTaskTracker internal constructor() {

    private val active = LinkedHashMap<Any, Int>()

    /** Number of distinct tasks that are currently in flight. */
    public val pendingCount: Int get() = active.size

    /** Marks a task with [id] as started. Every call must be paired with [endTask]. */
    public fun beginTask(id: Any) {
        active[id] = (active[id] ?: 0) + 1
    }

    /** Marks a task with [id] as finished. */
    public fun endTask(id: Any) {
        val count = active[id] ?: return
        if (count <= 1) active.remove(id) else active[id] = count - 1
    }

    /** Registers a task for the duration of [block]. */
    public suspend fun <T> runTask(id: Any = Any(), block: suspend () -> T): T {
        beginTask(id)
        try {
            return block()
        } finally {
            endTask(id)
        }
    }

    internal suspend fun awaitIdle(timeoutMillis: Long = 10_000) {
        if (active.isEmpty()) return
        withTimeoutOrNull(timeoutMillis) {
            while (active.isNotEmpty()) {
                awaitFrame()
            }
        }
    }
}

/**
 * Provides the [PdfTaskTracker] of the enclosing [PdfCaptureHost], or `null` when the composition
 * is not captured.
 */
public val LocalPdfTaskTracker: ProvidableCompositionLocal<PdfTaskTracker?> =
    staticCompositionLocalOf { null }
