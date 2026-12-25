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
