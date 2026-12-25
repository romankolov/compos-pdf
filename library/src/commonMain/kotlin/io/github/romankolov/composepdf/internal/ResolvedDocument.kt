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
