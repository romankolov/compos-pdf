# Migrating from compose-to-pdf

`compos-pdf` is an extended fork of [jksalcedo/compose-to-pdf](https://github.com/jksalcedo/compose-to-pdf).
The idea is unchanged — a composable is drawn into a `GraphicsLayer` and replayed into a PDF page —
but almost everything around it was rebuilt: the reference renders a single Android page from an
inflated `ComposeView`, while `compos-pdf` records a composition that lives inside your own Compose
tree, paginates it, and writes the PDF itself.

## API mapping

| compose-to-pdf (Android) | compos-pdf |
|---|---|
| `ComposePDFGenerator<T : ComposeView>` | `PdfGeneratorState` from `rememberPdfGenerator(config)` |
| `generator.convertToPdf(config)` | `generator.export(config, decorator)` (suspend, returns `PdfResult`) |
| `generator.printPDF(config)` (uses `PrintManager`) | not needed — `PdfResult.Success.bytes` is the file |
| `ComposeView` placed in the activity's `decorView` | `PdfCaptureHost(generator) { content() }` in your composition |
| `PdfConfig(pageSize = PageSize.A4)` | `PdfConfig(pageSize = PdfPageSize.A4, …)` |
| `PageSize.A4` (fixed enum) | `PdfPageSize.A4/Letter/Legal/…` + `ofMillimeters/ofInches/ofPoints` |
| `dpi / 72` scaling | `PdfConfig.density` (content px per pt) and `PdfConfig.renderDpi` (raster) |
| one page, content clipped | automatic pagination, `PdfPageBreak()`, `PageBreakPolicy` |
| `LazyColumn` unsupported | `PdfScrollHandle(listState)` |
| — | `PdfPageDecorator` (headers, footers, page numbers) |
| exceptions from the view layer | `PdfResult.Success/Failure`, `PdfCaptureException`, 120 s timeout |
| Android only | Android + JVM/desktop (`commonMain` API) |

## Before

```kotlin
// reference implementation, Android only
val generator = ComposePDFGenerator<ComposeView>(context)
val config = PdfConfig(pageSize = PageSize.A4, dpi = 300, ...)
generator.convertToPdf(config)   // writes a file / prints
```

## After

```kotlin
@Composable
fun Screen() {
    val generator = rememberPdfGenerator(PdfConfig(pageSize = PdfPageSize.A4))
    val scope = rememberCoroutineScope()

    Column {
        PdfCaptureHost(generator) { InvoiceDocument() }
        Button(onClick = {
            scope.launch {
                val pdf = generator.export().getOrThrow()
                save(pdf.bytes, pdf.pageCount)   // Android: context.contentResolver / File
            }
        }) { Text("Export") }
    }
}
```

## Behavioural differences to be aware of

1. **The content is a normal composable.** It does not live in a separate `ComposeView`; it is part of
   the same composition, provided with `Density(config.density)` and the host's composition locals.
   Anything it reads from a composition local (theme, fonts) is whatever the host sees.
2. **The host is invisible.** It reports a 0×0 size, so it does not shift your UI. Compose the content
   a second time if you want a preview.
3. **Tall content is paged, not clipped.** Previously everything beyond the first page was lost. A
   `LazyColumn` now needs `PdfScrollHandle`; without it the export fails with a clear message (Compose
   cannot measure a lazy list with an infinite height).
4. **Exports are asynchronous and cancellable** (`suspend fun`, 120 s timeout, `isCapturing` guard).
   Cancelling the coroutine cancels the capture.
5. **Failures are values.** Nothing throws unless you call `getOrThrow()` — useful in UI code.
6. **Desktop output is raster.** Android keeps vector output through `android.graphics.pdf.PdfDocument`;
   the JVM target renders at `renderDpi` and embeds JPEGs (see `docs/architecture.md`).
7. **Licence and attribution.** The project stays MIT; the original copyright is preserved in
   `LICENSE` and in the source headers.
