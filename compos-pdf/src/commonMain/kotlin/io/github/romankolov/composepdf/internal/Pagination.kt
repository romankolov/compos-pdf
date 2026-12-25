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

import io.github.romankolov.composepdf.PageBreakPolicy

/**
 * A single slice of the captured composition, expressed in *content pixels* (see
 * [io.github.romankolov.composepdf.PdfConfig.density]).
 */
internal data class PageSlice(
    val index: Int,
    val offsetPx: Float,
    val heightPx: Float,
)

/**
 * Pure pagination maths - no Compose dependency, fully unit tested.
 */
internal object Paginator {

    private const val EPSILON = 0.5f

    /**
     * Splits a composition of [contentHeightPx] into slices of at most [bodyHeightPx].
     *
     * [explicitBreaksPx] are content offsets contributed by
     * [io.github.romankolov.composepdf.PdfPageBreak] markers; they are turned into page boundaries
     * when [policy] allows it.
     */
    fun plan(
        contentHeightPx: Float,
        bodyHeightPx: Float,
        explicitBreaksPx: List<Float> = emptyList(),
        policy: PageBreakPolicy = PageBreakPolicy.Smart,
    ): List<PageSlice> {
        require(bodyHeightPx > 0f) { "bodyHeightPx must be > 0" }
        if (contentHeightPx <= 0f) {
            return listOf(PageSlice(index = 0, offsetPx = 0f, heightPx = bodyHeightPx))
        }

        val breaks = if (policy.honorExplicitBreaks) {
            explicitBreaksPx
                .filter { it.isFinite() && it > EPSILON && it < contentHeightPx - EPSILON }
                .distinct()
                .sorted()
        } else {
            emptyList()
        }

        val slices = ArrayList<PageSlice>(maxOf(1, (contentHeightPx / bodyHeightPx).toInt() + 1))
        val minFill = (policy.minFillRatio.coerceIn(0f, 0.95f)) * bodyHeightPx
        var offset = 0f
        var index = 0

        while (true) {
            val remaining = contentHeightPx - offset
            if (remaining <= EPSILON) break

            if (remaining <= bodyHeightPx + EPSILON) {
                slices += PageSlice(index, offset, remaining)
                break
            }

            val naturalEnd = offset + bodyHeightPx
            // Prefer the latest explicit break that fits on this page and still fills it enough.
            val explicitEnd = breaks
                .asSequence()
                .filter { it > offset + minFill && it <= naturalEnd + EPSILON }
                .maxOrNull()

            val end = explicitEnd ?: naturalEnd
            slices += PageSlice(index, offset, end - offset)
            offset = end
            index++
        }

        if (slices.isEmpty()) {
            slices += PageSlice(index = 0, offsetPx = 0f, heightPx = bodyHeightPx)
        }
        return slices
    }
}
