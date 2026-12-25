/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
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

            val naturalEnd = minOf(offset + bodyHeightPx, contentHeightPx)
            // Honour the *first* break on this page that still fills it enough: an explicit marker
            // means "start a new page here", so ignoring it in favour of a later marker would put
            // content the author wanted separated onto the same page.
            val explicitEnd = breaks
                .asSequence()
                .filter { it > offset + minFill && it <= naturalEnd + EPSILON }
                .minOrNull()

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
