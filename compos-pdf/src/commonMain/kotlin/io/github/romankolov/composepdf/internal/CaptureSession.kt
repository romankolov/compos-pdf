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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import io.github.romankolov.composepdf.PdfScrollHandle
import io.github.romankolov.composepdf.PdfTaskTracker
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** A composition that was recorded into a [GraphicsLayer], ready to be replayed into a page. */
internal class RecordedContent(
    val layer: GraphicsLayer,
    val size: IntSize,
    val density: Density,
    val layoutDirection: LayoutDirection,
)

/**
 * Shared state between [io.github.romankolov.composepdf.PdfCaptureHost] and
 * [io.github.romankolov.composepdf.PdfGeneratorState].
 *
 * The host owns layout + drawing, the generator owns pagination + the PDF backend. The two are
 * coupled through this object only, which keeps the whole pipeline inspectable and testable.
 */
internal class CaptureSession {

    /** Serialises exports so that two captures never fight over the same layer. */
    val exportMutex: Mutex = Mutex()

    // ---- layout configuration (written by the generator, read by the host) ----

    /** Width (px) the captured composition is laid out at. */
    var layoutWidthPx: Int by mutableStateOf(1)
        private set

    /** Height (px) of a page body. */
    var layoutBodyHeightPx: Float by mutableStateOf(1f)
        private set

    /** `true` when the composition is laid out in a fixed viewport and scrolled page by page. */
    var viewportMode: Boolean by mutableStateOf(false)
        private set

    /** Set while an export is in progress; used to keep the host composed. */
    var captureActive: Boolean by mutableStateOf(false)
        private set

    // ---- reported by the host ----

    /** Measured size of the captured composition in content pixels. */
    var contentSize: IntSize by mutableStateOf(IntSize.Zero)
        private set

    /** Incremented on every layout pass of the captured composition. */
    var layoutVersion: Int by mutableStateOf(0)
        private set

    var isHostAttached: Boolean by mutableStateOf(false)
        private set

    /** Resolver used to build a [androidx.compose.ui.text.TextMeasurer] for page decorations. */
    var fontFamilyResolver: FontFamily.Resolver? = null

    /** Pending asynchronous work reported by the captured content (images, ...). */
    val taskTracker: PdfTaskTracker = PdfTaskTracker()

    /** Scroll driver of the captured content, `null` when the content is measured unbounded. */
    var scrollHandle: PdfScrollHandle? = null

    /**
     * Identifies the content root in the layout tree. [PdfPageBreak] markers resolve their
     * position against it.
     */
    var contentRootCoordinates: LayoutCoordinates? = null

    private val breakNodes = LinkedHashMap<Int, LayoutCoordinates>()
    private var breakSnapshot: List<Float> = emptyList()

    // ---- record protocol ----

    /**
     * Non-zero while a recording is requested. Read during the draw phase, so flipping it
     * invalidates drawing of the captured composition and triggers a fresh recording.
     */
    var recordRequest: Long by mutableStateOf(0L)
        private set

    private var recordCounter: Long = 0L
    private var pendingRecord: CompletableDeferred<RecordedContent>? = null

    // ---- mutations -------------------------------------------------------

    fun applyLayout(widthPx: Int, bodyHeightPx: Float, viewportMode: Boolean) {
        layoutWidthPx = widthPx.coerceAtLeast(1)
        layoutBodyHeightPx = bodyHeightPx
        this.viewportMode = viewportMode
    }

    fun updateCaptureActive(active: Boolean) {
        captureActive = active
    }

    fun onHostAttached() {
        isHostAttached = true
    }

    fun onHostDetached() {
        isHostAttached = false
    }

    fun onContentLaidOut(size: IntSize) {
        contentSize = size
        layoutVersion++
    }

    fun onContentRootCoordinates(coordinates: LayoutCoordinates) {
        contentRootCoordinates = coordinates
    }

    /**
     * Records the [PdfPageBreak] position of [coordinates] relative to the content root.
     * Called from `onGloballyPositioned`, i.e. once the node is placed.
     */
    fun onBreakPlaced(id: Int, coordinates: LayoutCoordinates) {
        breakNodes[id] = coordinates
    }

    fun onBreakRemoved(id: Int) {
        breakNodes.remove(id)
    }

    /** Explicit page break offsets (content px, relative to the content root). */
    fun explicitBreaks(): List<Float> {
        if (breakNodes.isEmpty()) return emptyList()
        // Resolved on demand: a break can be placed before the content root is known.
        breakSnapshot = resolveBreakOffsets()
        return breakSnapshot
    }

    private fun resolveBreakOffsets(): List<Float> {
        val root = contentRootCoordinates ?: return breakSnapshot
        if (!root.isAttached) return breakSnapshot
        return breakNodes.values
            .filter { it.isAttached }
            .map { root.localPositionOf(it, Offset.Zero).y }
            .sorted()
    }

    /** Requests a recording of the captured composition. */
    fun requestRecord(): CompletableDeferred<RecordedContent> {
        val deferred = CompletableDeferred<RecordedContent>()
        pendingRecord = deferred
        recordCounter++
        recordRequest = recordCounter
        return deferred
    }

    /** Called from the draw phase once the layer holds a fresh recording. */
    fun completeRecord(content: RecordedContent) {
        val deferred = pendingRecord ?: return
        pendingRecord = null
        deferred.complete(content)
    }

    fun clearRecordRequest() {
        recordRequest = 0L
    }

    fun failPendingRecord(error: Throwable) {
        val deferred = pendingRecord ?: return
        pendingRecord = null
        deferred.completeExceptionally(error)
    }

    fun hasPendingRecord(): Boolean = pendingRecord != null

    /** Relative position of [coordinates] inside the content root, or null when not placed yet. */
    fun positionInContent(coordinates: LayoutCoordinates): Offset? {
        val root = contentRootCoordinates ?: return null
        if (!root.isAttached || !coordinates.isAttached) return null
        return root.localPositionOf(coordinates, Offset.Zero)
    }

    suspend fun <T> withExportLock(block: suspend () -> T): T = exportMutex.withLock { block() }
}
