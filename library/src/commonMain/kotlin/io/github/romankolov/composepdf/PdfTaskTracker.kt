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
