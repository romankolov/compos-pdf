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

import androidx.compose.ui.text.font.FontFamily
import io.github.romankolov.composepdf.PdfCaptureException
import io.github.romankolov.composepdf.PdfConfig
import io.github.romankolov.composepdf.PdfPageDecorator
import io.github.romankolov.composepdf.PdfResult
import io.github.romankolov.composepdf.PdfScrollHandle
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Runs a complete capture: waits for the host to settle, records the composition and writes every
 * page into a platform [PdfPageSink].
 */
internal suspend fun renderDocument(
    session: CaptureSession,
    config: PdfConfig,
    decorator: PdfPageDecorator?,
    recordTimeoutMillis: Long = 10_000,
    layoutTimeoutMillis: Long = 10_000,
    hostTimeoutMillis: Long = 5_000,
): PdfResult {
    awaitHostAttached(session, hostTimeoutMillis)
    val fontFamilyResolver: FontFamily.Resolver = session.fontFamilyResolver
        ?: throw PdfCaptureException("The PdfCaptureHost was never composed")
    val scrollHandle = session.scrollHandle
    val doc = ResolvedDocument(config)

    session.applyLayout(
        widthPx = doc.bodyWidthPx,
        bodyHeightPx = doc.bodyHeightPx,
        viewportMode = scrollHandle != null,
    )
    session.updateCaptureActive(true)
    try {
        awaitContentSettled(session, doc.bodyWidthPx, layoutTimeoutMillis)
        return if (scrollHandle == null) {
            renderUnbounded(session, doc, decorator, fontFamilyResolver, recordTimeoutMillis)
        } else {
            renderScrollable(session, doc, decorator, fontFamilyResolver, scrollHandle, recordTimeoutMillis)
        }
    } finally {
        session.clearRecordRequest()
        session.updateCaptureActive(false)
    }
}

/**
 * Captures a composition that can be measured at its full height (anything that is not a lazy
 * list): the recording is sliced into pages by [Paginator].
 */
private suspend fun renderUnbounded(
    session: CaptureSession,
    doc: ResolvedDocument,
    decorator: PdfPageDecorator?,
    fontFamilyResolver: FontFamily.Resolver,
    recordTimeoutMillis: Long,
): PdfResult {
    session.taskTracker.awaitIdle()
    awaitFrames(2)

    val recorded = recordOnce(session, recordTimeoutMillis)
    val contentHeightPx = recorded.size.height.toFloat()
    val slices = Paginator.plan(
        contentHeightPx = contentHeightPx,
        bodyHeightPx = doc.bodyHeightPx,
        explicitBreaksPx = session.explicitBreaks(),
        policy = doc.config.pageBreakPolicy,
    )

    val sink = createPdfPageSink(doc)
    val renderer = PdfRenderer(doc, decorator, fontFamilyResolver)
    for (slice in slices) {
        renderer.drawPage(
            sink = sink,
            recorded = recorded,
            sliceOffsetPx = slice.offsetPx,
            sliceHeightPx = slice.heightPx,
            pageIndex = slice.index,
            pageCount = slices.size,
        )
    }
    return PdfResult.Success(
        bytes = sink.finish(),
        pageCount = slices.size,
        pageSizePt = doc.config.effectivePageSize,
    )
}

/**
 * Captures a composition that only exposes a viewport (`LazyColumn`, `LazyRow`, ...): the exporter
 * scrolls through it one page at a time and records every page.
 */
private suspend fun renderScrollable(
    session: CaptureSession,
    doc: ResolvedDocument,
    decorator: PdfPageDecorator?,
    fontFamilyResolver: FontFamily.Resolver,
    scrollHandle: PdfScrollHandle,
    recordTimeoutMillis: Long,
): PdfResult {
    val pageStepPx = doc.bodyHeightPx

    // Pass 1 - discover the scroll offset of every page.
    session.taskTracker.awaitIdle()
    scrollHandle.scrollToStart()
    awaitFrames(2)

    val offsets = ArrayList<Float>()
    var offset = 0f
    while (true) {
        offsets += offset
        if (offsets.size > MAX_PAGES) {
            throw PdfCaptureException(
                "Capture produced more than $MAX_PAGES pages, aborting. " +
                    "Check that the scroll handle of the captured content scrolls forward."
            )
        }
        val consumed = scrollForward(scrollHandle, session, pageStepPx)
        if (consumed <= STALL_THRESHOLD_PX) break
        offset += consumed
    }

    // Pass 2 - draw every page at its scroll offset.
    val sink = createPdfPageSink(doc)
    val renderer = PdfRenderer(doc, decorator, fontFamilyResolver)
    offsets.forEachIndexed { index, pageOffset ->
        scrollToOffset(scrollHandle, session, pageOffset)
        awaitFrames(2)
        val recorded = recordOnce(session, recordTimeoutMillis)
        renderer.drawPage(
            sink = sink,
            recorded = recorded,
            sliceOffsetPx = 0f,
            sliceHeightPx = pageStepPx,
            pageIndex = index,
            pageCount = offsets.size,
        )
    }

    return PdfResult.Success(
        bytes = sink.finish(),
        pageCount = offsets.size,
        pageSizePt = doc.config.effectivePageSize,
    )
}

// ---------------------------------------------------------------------------------------------
// plumbing
// ---------------------------------------------------------------------------------------------

private const val MAX_PAGES = 500
private const val STALL_THRESHOLD_PX = 0.5f
private const val MAX_STALLS = 8

/**
 * Waits until [PdfCaptureHost][io.github.romankolov.composepdf.PdfCaptureHost] has been composed and
 * applied. Exporting from the very first composition pass (for example in a `LaunchedEffect` next
 * to the host) is a common pattern, so the exporter waits for it instead of failing.
 */
private suspend fun awaitHostAttached(session: CaptureSession, timeoutMillis: Long) {
    if (session.isHostAttached) return
    val attached = withTimeoutOrNull(timeoutMillis) {
        while (!session.isHostAttached) {
            awaitFrame()
        }
        true
    }
    if (attached != true) {
        throw PdfCaptureException(
            "No PdfCaptureHost in the composition. Add `PdfCaptureHost(generator) { content() }` " +
                "to the same composition that triggers the export."
        )
    }
}

private suspend fun awaitContentSettled(
    session: CaptureSession,
    expectedWidthPx: Int,
    timeoutMillis: Long,
) {
    val result = withTimeoutOrNull(timeoutMillis) {
        var frames = 0
        while (true) {
            awaitFrame()
            frames++
            val size = session.contentSize
            if (size.width == expectedWidthPx) return@withTimeoutOrNull true
            if (frames > 600) return@withTimeoutOrNull false
        }
        @Suppress("UNREACHABLE_CODE")
        false
    }
    if (result != true) {
        throw PdfCaptureException(
            "The captured composition did not lay out at ${expectedWidthPx}px within " +
                "${timeoutMillis}ms (measured width: ${session.contentSize.width}px)."
        )
    }
}

private suspend fun recordOnce(
    session: CaptureSession,
    timeoutMillis: Long,
): RecordedContent {
    val deferred = session.requestRecord()
    val recorded = withTimeoutOrNull(timeoutMillis) {
        while (!deferred.isCompleted) {
            awaitFrame()
        }
        deferred.await()
    }
    session.clearRecordRequest()
    return recorded ?: throw PdfCaptureException(
        "The PdfCaptureHost did not draw within ${timeoutMillis}ms, so the composition could not " +
            "be recorded. Make sure the host is part of a composition that receives frames."
    )
}

private suspend fun scrollForward(
    handle: PdfScrollHandle,
    session: CaptureSession,
    deltaPx: Float,
): Float {
    var remaining = deltaPx
    var consumedTotal = 0f
    var stalls = 0
    while (remaining > STALL_THRESHOLD_PX && stalls < MAX_STALLS) {
        val consumed = handle.scrollBy(remaining)
        consumedTotal += consumed
        remaining -= consumed
        if (consumed <= STALL_THRESHOLD_PX) stalls++ else stalls = 0
        awaitFrames(1)
        session.taskTracker.awaitIdle(timeoutMillis = 2_000)
    }
    return consumedTotal
}

private suspend fun scrollToOffset(
    handle: PdfScrollHandle,
    session: CaptureSession,
    offsetPx: Float,
) {
    if (offsetPx <= STALL_THRESHOLD_PX) {
        handle.scrollToStart()
        awaitFrames(1)
        return
    }
    handle.scrollToStart()
    awaitFrames(1)
    var remaining = offsetPx
    var stalls = 0
    while (remaining > STALL_THRESHOLD_PX && stalls < MAX_STALLS) {
        val consumed = handle.scrollBy(remaining)
        remaining -= consumed
        if (consumed <= STALL_THRESHOLD_PX) stalls++ else stalls = 0
        awaitFrame()
    }
    session.taskTracker.awaitIdle(timeoutMillis = 2_000)
}
