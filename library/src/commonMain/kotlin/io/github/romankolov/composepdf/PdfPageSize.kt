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

import androidx.compose.runtime.Immutable
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Page orientation of a PDF document. */
public enum class PdfOrientation {
    Portrait,
    Landscape,
}

/**
 * The size of a PDF page, stored in PDF points (1 pt = 1/72 inch).
 *
 * All predefined sizes are portrait. Use [rotated] (or [PdfConfig.orientation]) to obtain a
 * landscape page.
 */
@Immutable
public class PdfPageSize(public val widthPt: Float, public val heightPt: Float) {

    init {
        require(widthPt > 0f && heightPt > 0f) {
            "Page size must be positive, got ${widthPt}x${heightPt}pt"
        }
    }

    /** Width / height ratio of this page. */
    public val aspectRatio: Float get() = widthPt / heightPt

    /** Returns this page size with the requested [orientation] applied. */
    public fun rotated(orientation: PdfOrientation): PdfPageSize = when (orientation) {
        PdfOrientation.Portrait -> if (widthPt <= heightPt) this else PdfPageSize(heightPt, widthPt)
        PdfOrientation.Landscape -> if (widthPt >= heightPt) this else PdfPageSize(heightPt, widthPt)
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is PdfPageSize) return false
        return widthPt == other.widthPt && heightPt == other.heightPt
    }

    override fun hashCode(): Int = 31 * widthPt.hashCode() + heightPt.hashCode()

    override fun toString(): String = "PdfPageSize(${widthPt}x${heightPt}pt)"

    public companion object {
        private fun millimeters(widthMm: Float, heightMm: Float): PdfPageSize =
            PdfPageSize(widthMm / 25.4f * 72f, heightMm / 25.4f * 72f)

        private fun inches(widthIn: Float, heightIn: Float): PdfPageSize =
            PdfPageSize(widthIn * 72f, heightIn * 72f)

        /** ISO A3 (297 x 420 mm). */
        public val A3: PdfPageSize = millimeters(297f, 420f)

        /** ISO A4 (210 x 297 mm) - the default. */
        public val A4: PdfPageSize = millimeters(210f, 297f)

        /** ISO A5 (148 x 210 mm). */
        public val A5: PdfPageSize = millimeters(148f, 210f)

        /** ISO A6 (105 x 148 mm). */
        public val A6: PdfPageSize = millimeters(105f, 148f)

        /** ISO B5 (176 x 250 mm). */
        public val B5: PdfPageSize = millimeters(176f, 250f)

        /** ISO B4 (250 x 353 mm). */
        public val B4: PdfPageSize = millimeters(250f, 353f)

        /** US Letter (8.5 x 11 in). */
        public val Letter: PdfPageSize = inches(8.5f, 11f)

        /** US Legal (8.5 x 14 in). */
        public val Legal: PdfPageSize = inches(8.5f, 14f)

        /** US Tabloid / Ledger (11 x 17 in). */
        public val Tabloid: PdfPageSize = inches(11f, 17f)

        /** US Executive (7.25 x 10.5 in). */
        public val Executive: PdfPageSize = inches(7.25f, 10.5f)

        /** DL envelope (110 x 220 mm). */
        public val EnvelopeDL: PdfPageSize = millimeters(110f, 220f)

        /** Creates a page size from millimetre dimensions. */
        public fun ofMillimeters(widthMm: Float, heightMm: Float): PdfPageSize =
            millimeters(widthMm, heightMm)

        /** Creates a page size from inch dimensions. */
        public fun ofInches(widthIn: Float, heightIn: Float): PdfPageSize = inches(widthIn, heightIn)

        /** Creates a page size from points (1/72 inch). */
        public fun ofPoints(widthPt: Float, heightPt: Float): PdfPageSize =
            PdfPageSize(widthPt, heightPt)
    }
}

/** Margins of a captured page. */
@Immutable
public data class PdfMargins(
    public val start: Dp = 0.dp,
    public val top: Dp = 0.dp,
    public val end: Dp = 0.dp,
    public val bottom: Dp = 0.dp,
) {
    public companion object {
        /** No margins at all. */
        public val None: PdfMargins = PdfMargins()

        /** The same margin on all four edges. */
        public fun all(all: Dp): PdfMargins = PdfMargins(start = all, top = all, end = all, bottom = all)

        /** A margin that is equal on the horizontal and on the vertical axis. */
        public fun symmetric(horizontal: Dp = 0.dp, vertical: Dp = 0.dp): PdfMargins =
            PdfMargins(start = horizontal, top = vertical, end = horizontal, bottom = vertical)

        /** A margin described by individual values. */
        public fun of(start: Dp = 0.dp, top: Dp = 0.dp, end: Dp = 0.dp, bottom: Dp = 0.dp): PdfMargins =
            PdfMargins(start = start, top = top, end = end, bottom = bottom)
    }
}
