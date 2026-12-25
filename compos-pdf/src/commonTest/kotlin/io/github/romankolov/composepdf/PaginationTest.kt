/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf

import io.github.romankolov.composepdf.internal.Paginator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PaginationTest {

    private val pageHeight = 100f

    @Test
    fun contentSmallerThanPageProducesOneSlice() {
        val slices = Paginator.plan(contentHeightPx = 40f, bodyHeightPx = pageHeight)

        assertEquals(1, slices.size)
        assertEquals(0f, slices.single().offsetPx)
        assertEquals(40f, slices.single().heightPx)
    }

    @Test
    fun emptyContentStillProducesOnePage() {
        val slices = Paginator.plan(contentHeightPx = 0f, bodyHeightPx = pageHeight)

        assertEquals(1, slices.size)
        assertEquals(pageHeight, slices.single().heightPx)
    }

    @Test
    fun contentOfExactlyOnePageProducesOneSlice() {
        val slices = Paginator.plan(contentHeightPx = 100f, bodyHeightPx = pageHeight)

        assertEquals(1, slices.size)
        assertEquals(100f, slices.single().heightPx)
    }

    @Test
    fun tallContentIsSlicedIntoFullPagesAndARemainder() {
        val slices = Paginator.plan(contentHeightPx = 250f, bodyHeightPx = pageHeight)

        assertEquals(3, slices.size)
        assertEquals(listOf(0f, 100f, 200f), slices.map { it.offsetPx })
        assertEquals(listOf(100f, 100f, 50f), slices.map { it.heightPx })
        assertEquals(listOf(0, 1, 2), slices.map { it.index })
    }

    @Test
    fun slicesNeverOverlapAndCoverTheWholeContent() {
        val slices = Paginator.plan(contentHeightPx = 1234.5f, bodyHeightPx = pageHeight)

        var covered = 0f
        slices.forEachIndexed { index, slice ->
            assertEquals(index, slice.index)
            assertEquals(covered, slice.offsetPx)
            assertTrue(slice.heightPx <= pageHeight + 0.001f, "page $index is too tall")
            covered += slice.heightPx
        }
        assertEquals(1234.5f, covered)
    }

    @Test
    fun explicitBreakIsHonouredWhenItFillsEnoughOfThePage() {
        val slices = Paginator.plan(
            contentHeightPx = 250f,
            bodyHeightPx = pageHeight,
            explicitBreaksPx = listOf(60f),
            policy = PageBreakPolicy.Smart,
        )

        assertEquals(3, slices.size)
        // minFillRatio of 15% => 60 > 15, so the break is used
        assertEquals(listOf(0f, 60f, 160f), slices.map { it.offsetPx })
        assertEquals(listOf(60f, 100f, 90f), slices.map { it.heightPx })
    }

    @Test
    fun explicitBreakIsIgnoredWhenItWouldCreateAnAlmostEmptyPage() {
        val slices = Paginator.plan(
            contentHeightPx = 250f,
            bodyHeightPx = pageHeight,
            explicitBreaksPx = listOf(5f),
            policy = PageBreakPolicy.Smart,
        )

        assertEquals(listOf(0f, 100f, 200f), slices.map { it.offsetPx })
    }

    @Test
    fun explicitBreaksCanBeDisabled() {
        val slices = Paginator.plan(
            contentHeightPx = 250f,
            bodyHeightPx = pageHeight,
            explicitBreaksPx = listOf(60f),
            policy = PageBreakPolicy.FillPages,
        )

        assertEquals(listOf(0f, 100f, 200f), slices.map { it.offsetPx })
    }

    @Test
    fun theEarliestFittingBreakIsPreferredWithinAPage() {
        val slices = Paginator.plan(
            contentHeightPx = 400f,
            bodyHeightPx = pageHeight,
            explicitBreaksPx = listOf(40f, 70f, 130f, 260f),
        )

        // Every marker ends the page it appears on (all of them fill more than the 15% minimum),
        // so a document with `PdfPageBreak()` after each section gets one page per section.
        // 40 and 70 share page 1, 70 and 130 share page 2, 260 lands on page 5 - the earliest
        // marker wins and the page ends there; 230 and 360 are natural breaks.
        assertEquals(listOf(0f, 40f, 70f, 130f, 230f, 260f, 360f), slices.map { it.offsetPx })
        assertTrue(slices.all { it.heightPx <= pageHeight + 0.001f })
        assertEquals(listOf(40f, 30f, 60f, 100f, 30f, 100f, 40f), slices.map { it.heightPx })
    }

    @Test
    fun breaksOutsideTheContentAreIgnored() {
        val slices = Paginator.plan(
            contentHeightPx = 150f,
            bodyHeightPx = pageHeight,
            explicitBreaksPx = listOf(-10f, 0f, 150f, 900f, Float.NaN),
        )

        assertEquals(2, slices.size)
        assertEquals(listOf(0f, 100f), slices.map { it.offsetPx })
    }
}
