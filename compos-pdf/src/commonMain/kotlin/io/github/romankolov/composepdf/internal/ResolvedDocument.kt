/*
 * Copyright 2026 Roman Kolov
 * Copyright 2025 Jaressen Kyle Salcedo (compose-to-pdf)
 *
 * Licensed under the MIT License. See the LICENSE file for details.
 */
package io.github.romankolov.composepdf.internal

import io.github.romankolov.composepdf.PdfConfig
import kotlin.math.roundToInt

/**
 * Page geometry resolved for a concrete export.
 *
 * Content is laid out in *content pixels*: `px = pt * density`, where [density] mirrors
 * [PdfConfig.density]. Margins are expressed in `dp` by the user, which equals points under this
 * mapping, so a `24.dp` margin really is 24pt (8.5mm) on paper.
 */
internal class ResolvedDocument(val config: PdfConfig) {

    val density: Float = config.density

    val pageWidthPt: Float = config.effectivePageSize.widthPt
    val pageHeightPt: Float = config.effectivePageSize.heightPt

    val leftPt: Float = config.margins.start.value
    val rightPt: Float = config.margins.end.value
    val topPt: Float = config.margins.top.value
    val bottomPt: Float = config.margins.bottom.value

    val bodyWidthPt: Float = (pageWidthPt - leftPt - rightPt).coerceAtLeast(1f)
    val bodyHeightPt: Float = (pageHeightPt - topPt - bottomPt).coerceAtLeast(1f)

    /** Width of the captured composition in content pixels (rounded, >= 1). */
    val bodyWidthPx: Int = (bodyWidthPt * density).roundToInt().coerceAtLeast(1)

    /** Height of a page body in content pixels. */
    val bodyHeightPx: Float = bodyHeightPt * density

    /** Rasterisation factor used by backends that need pixels per point. */
    val renderScale: Float = config.renderDpi / 72f
}
