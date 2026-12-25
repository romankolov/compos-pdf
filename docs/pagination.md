# Pagination

The paginator is a pure function (`internal object Paginator`), fully unit tested, with no Compose
dependency. It receives the measured content height and produces the list of page slices.

## Units

All pagination maths happens in **content pixels**:

```
content px = pt × PdfConfig.density        (density = 1f → 1 dp == 1 pt)
body height px = (pageHeightPt - topPt - bottomPt) × density
```

The renderer converts back to points with `scale(1 / density)` when drawing, so decoration and page
geometry are always in points.

## `Paginator.plan`

```kotlin
Paginator.plan(
    contentHeightPx = recorded.size.height.toFloat(),
    bodyHeightPx = doc.bodyHeightPx,
    explicitBreaksPx = session.explicitBreaks(),
    policy = config.pageBreakPolicy,
): List<PageSlice>          // PageSlice(index, offsetPx, heightPx)
```

Algorithm:

```
offset = 0
while remaining = contentHeight - offset > 0.5px:
    naturalEnd = min(offset + bodyHeight, contentHeight)
    candidates = breaks where break > offset + minFill and break <= naturalEnd
    end = min(candidates) ?? naturalEnd          # first break that is allowed on this page
    emit slice(offset, end - offset)
    offset = end
```

Properties:

- **No empty pages**: every slice has a positive height.
- **No stretched pages**: the last slice keeps its natural height; the renderer clips, it never scales.
- **Content is never lost**: slices are contiguous (`slice[i].offset + slice[i].height == slice[i+1].offset`).
- **Monotonic**: breaks before the current offset or beyond the content are ignored.

## Explicit breaks

`PdfPageBreak()` places a zero-height marker in the composition. `onGloballyPositioned` stores the
`LayoutCoordinates`; the offset is resolved **on demand** relative to the content root
(`root.localPositionOf(marker, Offset.Zero).y`), so a marker placed before the root has been positioned
still works.

The paginator uses a break only if it lies inside the current page *and* the page is filled to at
least `minFillRatio` of the body height:

| case | result |
|---|---|
| break at 10 % of the page | ignored (page would be nearly empty) |
| break at 60 % of the page | page ends there |
| two breaks on one page | the page ends at the *earlier* one - a marker always starts a new page |
| break exactly at the page end | identical to a natural break |
| break at 0 or at the content end | ignored (it would create an empty page) |

`PageBreakPolicy.Smart` (default) honours markers; `PageBreakPolicy.FillPages` ignores them
(`honorExplicitBreaks = false`, `minFillRatio = 0f`).

### Worked example

A4 portrait (842 pt), 24 pt margins → body height 794 pt. Content is 2000 pt tall with markers at
300 pt and 1500 pt:

| page | content range | reason |
|---|---|---|
| 1 | 0 – 300 | marker at 300 (38 % filled → honoured) |
| 2 | 300 – 1094 | no marker inside → natural break |
| 3 | 1094 – 1500 | marker at 1500 (51 % filled → honoured) |
| 4 | 1500 – 2000 | remainder |

The same content with `PageBreakPolicy.FillPages` yields three pages (0–794, 794–1588, 1588–2000).

## Viewport mode (scrollables)

With a `PdfScrollHandle` the paginator is not used: the content has no measurable height. Instead the
page offsets come from scrolling:

```
offsets = [0]
loop:
    consumed = scrollForward(handle, bodyHeightPx)   # retries clamped scrolls, max 8 stalls
    if consumed <= 0.5px: break                      # end of the list
    offsets += offsets.last() + consumed
```

Each page then renders the recording of that viewport with
`sliceOffsetPx = 0`, `sliceHeightPx = bodyHeightPx`, so pages tile the scroll without gaps or overlap.
`PdfScrollHandle.scrollBy` reports the *actually consumed* distance, which is why clamped scrolls
(bounce, end of content) cannot produce duplicated pages.

Limits and failure modes:

- more than **500 pages** → `PdfCaptureException` (guards against a list that never stops growing).
- a handle that never moves → the stall counter ends the loop and the document ends (a warning-worthy
  but valid PDF) — check that the handle is attached to the scrolling state used by the content.
- `LazyColumn` captured **without** a handle → Compose throws
  "Vertically scrollable component was measured with an infinity maximum height" and the export
  returns `PdfResult.Failure` wrapping that error.

## Design notes

- The layout is measured **once** in unbounded mode; only drawing is repeated per page. Exporting a
  40 page report therefore costs 40 draw passes, not 40 measures.
- Slicing at exact multiples of the body height means a page never shows a fraction of a pixel row
  that belongs to the next page; a text line that straddles a boundary is cut, exactly like a printer
  would. Use `PdfPageBreak()` where that matters.
- Page breaks are advisory: they never re-flow content. If a single composable is taller than one
  page it is cut at the page boundary (Compose has no notion of "keep together").
