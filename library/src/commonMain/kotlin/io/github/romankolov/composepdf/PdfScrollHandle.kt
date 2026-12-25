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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.roundToInt

/**
 * Lets the exporter drive a scrollable composition.
 *
 * Content that is longer than one page does not need a scroll handle: it is measured with an
 * unbounded height and sliced into pages. A scroll handle is required when the composition only
 * exposes a viewport - most importantly for `LazyColumn`/`LazyRow`, which cannot be measured
 * without a height. With a handle the exporter scrolls through the viewport one page at a time and
 * captures every page:
 *
 * ```kotlin
 * val listState = rememberLazyListState()
 *
 * PdfCaptureHost(generator, scrollHandle = PdfScrollHandle(listState)) {
 *     LazyColumn(state = listState, modifier = Modifier.fillMaxHeight()) {
 *         items(1000) { Text("Row #$it") }
 *     }
 * }
 * ```
 */
public interface PdfScrollHandle {

    /** Scrolls back to the very beginning of the content. */
    public suspend fun scrollToStart()

    /** Scrolls by [deltaPx] and returns the distance that was actually consumed. */
    public suspend fun scrollBy(deltaPx: Float): Float
}

/** Adapts a [ScrollState] (for example from `Modifier.verticalScroll`). */
public fun PdfScrollHandle(state: ScrollState): PdfScrollHandle = ScrollStateHandle(state)

/** Adapts a [LazyListState] (for example from `LazyColumn`). */
public fun PdfScrollHandle(state: LazyListState): PdfScrollHandle = LazyListStateHandle(state)

private class ScrollStateHandle(private val state: ScrollState) : PdfScrollHandle {

    override suspend fun scrollToStart() {
        state.scrollTo(0)
    }

    override suspend fun scrollBy(deltaPx: Float): Float {
        val before = state.value
        val target = (before + deltaPx).roundToInt().coerceIn(0, state.maxValue)
        state.scrollTo(target)
        return (state.value - before).toFloat()
    }
}

private class LazyListStateHandle(private val state: LazyListState) : PdfScrollHandle {

    override suspend fun scrollToStart() {
        state.scrollToItem(0, 0)
    }

    override suspend fun scrollBy(deltaPx: Float): Float = state.scrollBy(deltaPx)
}
