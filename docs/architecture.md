# Architecture

`compos-pdf` turns a composable tree into a PDF in three stages: **capture** (record the tree once
into a `GraphicsLayer`), **paginate** (decide which slice of the recording goes to which page) and
**emit** (replay the recording into a page-sized canvas and write the PDF).

```
                        ┌──────────────────────────────────────────┐
                        │ PdfCaptureHost (invisible, 0x0 in layout)│
 composition ──────────►│  CaptureLayout: measure at body width    │
                        │  Modifier.drawWithContent {              │
                        │      layer.record { drawContent() }      │
                        │  }                                       │
                        └───────────────┬──────────────────────────┘
                                        │ RecordedContent(layer, size, density)
                                        ▼
   PdfGeneratorState.export() ──► renderDocument()
                                        │
                ┌───────────────────────┴─────────────────────────┐
                ▼                                                 ▼
      renderUnbounded()                                  renderScrollable()
   Paginator.plan(contentHeight…)                   scroll one viewport at a time,
   one recording, N slices                          one recording per page
                └───────────────────────┬─────────────────────────┘
                                        ▼
                              PdfRenderer.drawPage()  × N
                                        │
                    ┌───────────────────┴───────────────────┐
                    ▼                                       ▼
        AndroidPdfPageSink                        DesktopPdfPageSink
        (PdfDocument, vector)                     (Skia raster → JPEG)
                    └───────────────────┬───────────────────┘
                                        ▼
                              PdfFileAssembler (JVM)
                                        ▼
                                   ByteArray
```

## Source sets

| path | contents |
|---|---|
| `commonMain/…/composepdf` | public API: `PdfConfig`, `PdfPageSize`, `PdfResult`, `PdfGeneratorState`, `PdfCaptureHost`, `PdfPageDecorator`, `PdfPageBreak`, `PdfScrollHandle`, `PdfTaskTracker` |
| `commonMain/…/internal` | capture session, record protocol, paginator, renderer, pipeline |
| `androidMain/…/internal` | `AndroidPdfPageSink` (vector) |
| `jvmMain/…/internal` | `DesktopPdfPageSink` (raster) + `PdfFileAssembler` (PDF writer) |
| `commonTest` | pure tests: paginator, page sizes |
| `jvmTest` | end-to-end tests via `runComposeUiTest`, PDF parsing helpers, example documents |

## The capture protocol

Recording has to happen **inside Compose's draw phase**: only there does a node have a canvas and a
`drawContent()` that dispatches to its children. `CaptureSession` bridges the coroutine that exports
and the draw phase that records:

1. `export()` calls `session.requestRecord()`, which creates a `CompletableDeferred` and bumps
   `recordRequest` (a `mutableStateOf`, so it invalidates drawing of the host).
2. Compose draws the host; `Modifier.drawWithContent` sees a pending request, records the children
   and calls `session.completeRecord(...)` — which completes the deferred.
3. The exporter awaits the deferred and clears the request.

Two details matter and are easy to get wrong:

- Record through **`DrawScope.record(size) { drawContent() }`**, not through
  `GraphicsLayer.record(density, direction, size)`. Compose overrides the former so `drawContent()`
  writes into the layer's recording canvas; the latter compiles as well but produces an **empty
  layer** (the content is drawn to the surrounding canvas instead). `GraphicsLayerCaptureTest`
  guards this.
- The host reports a **0×0 size** to the surrounding layout and clips itself, so it neither shifts
  the UI nor paints anything on screen. Recording still works because `drawWithContent` runs on the
  node's own (0×0) canvas and writes into the layer instead of the screen.

Content is measured by a custom `Layout` with `Constraints(maxWidth = bodyWidthPx, maxHeight = ∞)` in
unbounded mode, or `maxHeight = bodyHeightPx` in viewport mode. A `Density(config.density)` and a
`LocalPdfCaptureSession` (and `LocalPdfTaskTracker`) are provided around the content, so the same
composable can be used in the app UI and in the export.

### Waiting for content to settle

`renderDocument` runs these barriers before recording:

1. `awaitHostAttached` — export can be triggered from the first composition pass.
2. `awaitContentSettled` — waits until the content is measured at exactly the body width.
3. `taskTracker.awaitIdle()` — waits for work registered through `LocalPdfTaskTracker`.
4. Two frames of grace, then the recording request.

## Viewport capture (scrollables)

`LazyColumn` and `Modifier.verticalScroll` cannot be measured with an infinite height; they also only
compose visible items. When a `PdfScrollHandle` is supplied:

1. The content is measured with the page body as its viewport height.
2. **Discovery pass**: scroll to the start, then scroll forward by exactly one body height at a time
   (repeating when a scroll is clamped), collecting offsets until the scroll no longer moves
   (`<= 0.5px`) — this is the page count.
3. **Drawing pass**: for every offset, scroll to it, wait two frames, record, and draw the recording
   clipped to the viewport.

Guards: at most 500 pages, at most 8 consecutive stalls per scroll, per-scroll `awaitIdle(2s)`.

## Rendering and the PDF backends

`PdfRenderer.drawPage` builds the page:

1. Fill the page centre with white (`sink.canvas` is a page-sized canvas in **pixels**).
2. `scale(1/density)` → coordinates are now PDF points.
3. `translate(bodyLeft, bodyTop - sliceOffset)` and `clipRect(0, sliceOffset, bodyWidth, sliceOffset + sliceHeight)`
   → the slice of the recording that belongs to this page. Clipping in *content* space keeps the
   arithmetic independent of the page index.
4. `drawLayer(recorded.layer)`.
5. The decorator, as a second draw pass in page coordinates (only when one was passed).
6. `sink.endPage()`.

`PdfPageSink` has two implementations:

- **Android** — `android.graphics.pdf.PdfDocument`; `Canvas(page.canvas)` per page, real vector output.
- **JVM** — an `ImageBitmap` at `renderDpi` (page points × dpi / 72), the layer is replayed at that
  scale, then encoded either losslessly (`/FlateDecode`, raw `DeviceRGB` scanlines deflated with
  `java.util.zip.Deflater` — the default) or as JPEG (`/DCTDecode`), and appended by
  `PdfFileAssembler`.

Skia (through skiko) does not expose its PDF backend, so a vector sink is not possible on the JVM;
the lossless encoding is the closest the platform allows — see the README section
"Vector vs raster".

### PdfFileAssembler

A small, dependency-free PDF writer:

- Header `%PDF-1.4`, one `/Type /Page` per page, `/Type /Pages` tree, `/Type /Catalog`, `/Info` from
  `PdfMetadata`, `MediaBox` in points.
- Page images are embedded as `/Subtype /Image` streams with either `/Filter /FlateDecode` (lossless
  `DeviceRGB`, the default) or `/Filter /DCTDecode` (JPEG bytes, copied verbatim — no re-encoding).
- A classic cross-reference table plus trailer is written last; object offsets are accumulated while
  emitting.

Empty documents are rejected (`IllegalStateException`) instead of producing an invalid file.

## Testing strategy

Everything runs on the JVM in GitHub Actions (no emulator required):

| test | what it protects |
|---|---|
| `PaginationTest` | paginator rules: slicing, explicit breaks, minFill, edge cases |
| `PdfPageSizeTest` | mm/inch/pt conversions, orientation, margins |
| `PdfFileAssemblerTest` | PDF structure: page count, `/MediaBox`, image stream length, xref offsets |
| `GraphicsLayerCaptureTest` | the record protocol (`DrawScope.record` + `drawContent()`) |
| `PdfExportTest` | end-to-end: paging by colour bands, explicit breaks, decorated page numbers, `LazyColumn` paging, missing host |
| `ExamplePdfTest` | three realistic documents written to `build/ci-out/examples` |

The end-to-end tests parse the produced PDF, extract the JPEG streams and assert pixel colours, so a
regression in the renderer (wrong slice offset, missing decoration, blank layer) fails the build
instead of silently producing bad output.
