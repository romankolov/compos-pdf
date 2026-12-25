# Recipes

Short, copy-pasteable patterns. All snippets assume
`import io.github.romankolov.composepdf.*`.

## 1. Export a document and save it

```kotlin
val generator = rememberPdfGenerator()
val scope = rememberCoroutineScope()
var status by remember { mutableStateOf<String?>(null) }

Box {
    PdfCaptureHost(generator) { MyDocument() }
}
Button(onClick = {
    scope.launch {
        when (val pdf = generator.export()) {
            is PdfResult.Success -> {
                File("build/out/my-document.pdf").apply { parentFile?.mkdirs() }
                    .writeBytes(pdf.bytes)
                status = "${pdf.pageCount} pages, ${pdf.bytes.size / 1024} KB"
            }
            is PdfResult.Failure -> status = pdf.error.message
        }
    }
}) { Text("Export") }
```

`export()` never throws for capture problems — it returns `PdfResult.Failure(error)`. Only
cancellation propagates. Use `export().getOrThrow()` to turn a failure into an exception
(`PdfCaptureException` or the wrapped Compose error).

## 2. Letterhead / footer with page numbers

```kotlin
val pdf = generator.export(
    decorator = { page ->
        // The scope implements Density, so sp sizes are converted for you.
        page.drawHeaderText("Arena Labs", TextStyle(fontSize = 8.sp, color = Color.Gray))
        page.drawFooterRightText(
            "page ${page.info.pageNumber} / ${page.info.pageCount}",
            TextStyle(fontSize = 8.sp, color = Color.Gray),
        )
        // Raw drawing in page pixels:
        page.drawScope.drawLine(
            color = Color(0xFFDDDDDD),
            start = Offset(page.info.marginStartPx, page.info.marginTopPx - 12f),
            end = Offset(page.info.pageWidthPx - page.info.marginEndPx, page.info.marginTopPx - 12f),
            strokeWidth = 1f,
        )
    }
).getOrThrow()
```

Rule of thumb: put page furniture in the decorator, not in the content — that keeps the content
paginated without repeating headers.

## 3. Skip the first page (cover) decorations

```kotlin
decorator = { page ->
    if (page.info.index > 0) {
        page.drawFooterRightText("${page.info.pageNumber}", TextStyle(fontSize = 8.sp))
    }
}
```

## 4. Letter page in landscape, custom margins

```kotlin
val config = PdfConfig(
    pageSize = PdfPageSize.Letter,
    orientation = PdfOrientation.Landscape,
    margins = PdfMargins.symmetric(horizontal = 36.dp, vertical = 24.dp),
)
val generator = rememberPdfGenerator(config)

// later, a one-off export with a different geometry
generator.export(config = config.copy(pageSize = PdfPageSize.A4, orientation = PdfOrientation.Portrait))
```

## 5. A `LazyColumn` with 500 rows

```kotlin
val listState = rememberLazyListState()
val generator = rememberPdfGenerator()

PdfCaptureHost(
    generator = generator,
    scrollHandle = PdfScrollHandle(listState),
) {
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxWidth().fillMaxHeight(),
    ) {
        items(500) { index -> Row(index) }
    }
}
```

`Modifier.fillMaxHeight()` is important: the viewport is the page body, so the list must fill it.

## 6. `Column` with `verticalScroll`

```kotlin
val scrollState = rememberScrollState()

PdfCaptureHost(
    generator = generator,
    scrollHandle = PdfScrollHandle(scrollState),
) {
    Column(Modifier.fillMaxWidth().fillMaxHeight().verticalScroll(scrollState)) {
        repeat(300) { Text("Line $it") }
    }
}
```

Plain (non-scrolling) columns do **not** need a handle — they are measured with an unbounded height
and paginated by slicing.

## 7. Wait for images before capturing

```kotlin
@Composable
fun DocWithImage(url: String) {
    val tracker = LocalPdfTaskTracker.current
    var image by remember(url) { mutableStateOf<ImageBitmap?>(null) }

    LaunchedEffect(url) {
        tracker?.runTask(url) {
            image = loadImage(url)   // suspend until decoded
        }
    }
    image?.let { Image(it, contentDescription = null) }
}
```

The exporter waits up to 10 s for the tracker to drain before recording.

## 8. Two documents from one screen

Each `PdfCaptureHost` needs its own generator, and each generator must be remembered separately:

```kotlin
val invoice = rememberPdfGenerator()
val report = rememberPdfGenerator()

Column {
    PdfCaptureHost(invoice) { InvoiceDocument() }
    PdfCaptureHost(report) { ReportDocument() }
}
```

`export()` on one generator does not disturb the other; both are serialised by their own export lock.

## 9. Keeping the exported content out of the UI

`PdfCaptureHost` is invisible and consumes no layout space, so its content never appears on screen.
If you want a preview, compose the same document a second time in the visible tree:

```kotlin
Row {
    PdfCaptureHost(generator) { InvoiceDocument() }   // 0x0, invisible
    Box(Modifier.weight(1f)) { InvoiceDocument() }    // visible preview
}
```

The content is composed twice, so keep it free of side effects that must happen only once.

## 10. Testing an export in a unit test

```kotlin
@OptIn(ExperimentalTestApi::class)
class MyPdfTest {
    @Test fun exports() = runComposeUiTest {
        var result: PdfResult? = null
        setContent {
            val generator = rememberPdfGenerator()
            PdfCaptureHost(generator) { MyDocument() }
            LaunchedEffect(Unit) { result = generator.export() }
        }
        val success = awaitPdf { result }.getOrThrow()   // helper: pumps mainClock + captureToImage
        assertEquals(2, success.pageCount)
        assertTrue(success.bytes.startsWith("%PDF-1.4".encodeToByteArray()))
    }
}
```

The helper used by this repository (see `PdfExportTest.awaitResult`) pumps frames with
`mainClock.advanceTimeByFrame()` and calls `onRoot().captureToImage()` so the host actually draws —
without drawing, nothing can be recorded.

## 11. Fail fast when a host is missing

```kotlin
val pdf = generator.export()
if (pdf is PdfResult.Failure) {
    // "No PdfCaptureHost in the composition. Add `PdfCaptureHost(generator) { content() }` …"
    Log.w("pdf", "export failed", pdf.error)
}
```

The exporter waits 5 s for the host to appear before giving up, so triggering an export from the very
first frame (before the host is composed) is fine.

## 12. Print-ready vs small files (JVM target)

```kotlin
// Print: 300 dpi, lossless page images, keep everything else default.
val print = PdfConfig(renderDpi = 300, imageFormat = PdfImageFormat.Lossless)

// Screen / e-mail: 150 dpi, JPEG keeps photo-heavy documents small.
val screen = PdfConfig(
    renderDpi = 150,
    imageFormat = PdfImageFormat.Jpeg,
    jpegQuality = 85,
)
```

On Android both settings are ignored: the page is written as vector PDF through
`android.graphics.pdf.PdfDocument`, so text stays selectable at any zoom. See the README section
"Vector vs raster" for why the JVM target cannot do the same.

## 13. Debugging: inspect the output

The JVM tests ship tiny helpers you can copy:

```kotlin
val pages = pageImages(success.bytes)     // decodes /FlateDecode and /DCTDecode page images
val rgb = pages.first().getRGB(100, 100)
```

Each page is a single image XObject, so the test helpers in this repository can decode it without a
PDF parser and assert exact pixel colours.
