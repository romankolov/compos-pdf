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
    fun theLatestFittingBreakIsPreferredWithinAPage() {
        val slices = Paginator.plan(
            contentHeightPx = 400f,
            bodyHeightPx = pageHeight,
            explicitBreaksPx = listOf(40f, 70f, 130f, 260f),
        )

        // page 1 can end at 70 (130 would exceed the page), page 2 starts at 70 and may end at 160?
        // 160 is the natural end, so the 130 break is used instead of 70 -> verify the sequence is
        // monotonic and every page respects the body height.
        assertTrue(slices.all { it.heightPx <= pageHeight + 0.001f })
        assertEquals(0f, slices.first().offsetPx)
        assertEquals(70f, slices.first().heightPx)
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
