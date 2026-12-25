# compos-pdf

[![build](https://github.com/romankolov/compos-pdf/actions/workflows/ci.yml/badge.svg)](https://github.com/romankolov/compos-pdf/actions/workflows/ci.yml)
[![license](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)

Render **Jetpack Compose / Compose Multiplatform** composables into **PDF documents** — no HTML, no
WebView, no headless browser, no server round trip.

`compos-pdf` is a Kotlin Multiplatform library and an extended fork of
[jksalcedo/compose-to-pdf](https://github.com/jksalcedo/compose-to-pdf). It keeps the idea (draw a
composable tree into a `GraphicsLayer`, replay it into a PDF page) and rebuilds the surrounding
machinery: **automatic pagination of tall and scrollable content**, page decorations, lazy-list
paging, a public multiplatform API, and a test suite that renders real PDFs on every commit.

```kotlin
val generator = rememberPdfGenerator()

Column {
    PdfCaptureHost(generator) { InvoiceDocument() }

    Button(onClick = {
        scope.launch {
            val pdf = generator.export().getOrThrow()
            File("invoice.pdf").writeBytes(pdf.bytes)
        }
    }) { Text("Export PDF") }
}
```

---

## Contents

- [Why a fork?](#why-a-fork)
- [Features](#features)
- [Install](#install)
- [Quick start](#quick-start)
- [Automatic pagination](#automatic-pagination)
- [Scrollable and lazy content](#scrollable-and-lazy-content)
- [Page decorations](#page-decorations)
- [Page geometry, metadata and quality](#page-geometry-metadata-and-quality)
- [API reference](#api-reference)
- [Output quality](#output-quality)
- [Examples](#examples)
- [Building and testing](#building-and-testing)
- [Limitations](#limitations)
- [Documentation](#documentation)
- [License](#license)

## Why a fork?

The reference project proved that the idea works on Android. It is, however, Android-only, renders
exactly one page, and measures the whole composition with an unbounded height — which is why tall
documents get clipped and lazy lists cannot be captured at all.

| | compose-to-pdf | **compos-pdf** |
|---|---|---|
| Targets | Android | Android + JVM/desktop (Kotlin Multiplatform source set: `commonMain`) |
| Content taller than a page | clipped | **auto-paginated**, sliced at exact page-body heights |
| Manual breaks | – | `PdfPageBreak()` + `PageBreakPolicy` (`Smart` / `FillPages`) |
| `LazyColumn` / `verticalScroll` | not supported | **paged by scrolling** through the viewport (`PdfScrollHandle`) |
| Page decorations | – | `PdfPageDecorator` with measured text helpers (page numbers, headers, footers) |
| Page geometry | `A4`, `dpi/72` | all common sizes + custom mm/inch/pt, orientation, margins, metadata |
| Repeated captures | re-inflates a `ComposeView` | records once into a `GraphicsLayer`, replays it per page |
| Error handling | exceptions thrown from the view layer | `PdfResult.Success/Failure`, `PdfCaptureException`, timeouts |
| Tests | – | unit + end-to-end tests that parse the produced PDFs |

The pagination, capture protocol and page sinks were rewritten; see
[docs/architecture.md](docs/architecture.md) and [docs/compose-to-pdf-migration.md](docs/compose-to-pdf-migration.md).

## Features

- **Vector capture on Android** — content is drawn into `android.graphics.pdf.PdfDocument`, so text
  and shapes stay vector.
- **Raster capture on the JVM** — the current Compose desktop renderer cannot record Skia display
  lists into a `PdfDocument`, so pages are drawn with Skia and embedded as JPEG images at a
  configurable DPI (default 200).
- **Automatic paging** of arbitrarily tall compositions, with a pure, unit-tested paginator.
- **Scrollable and lazy content**: `LazyColumn`, `Column(Modifier.verticalScroll(...))`, and anything
  else exposing a `ScrollState`/`LazyListState`.
- **Page decorations** drawn in PDF points, with a `TextMeasurer` and helpers for centred footers,
  right-aligned page numbers and headers.
- **Sensible defaults**: A4 portrait, 24 dp margins, 1 dp = 1 pt mapping, "compos-pdf" as producer.
- **Multiplatform API**: `commonMain` code can drive an export on Android and on the desktop.
- **Deterministic tests** in CI that produce real PDFs and inspect their pixels.

## Install

`compos-pdf` is published to `mavenLocal()` by the CI build. Build it once:

```bash
./gradlew :compos-pdf:publishToMavenLocal
```

then depend on it:

```kotlin
// build.gradle.kts
repositories {
    mavenLocal()
    mavenCentral()   // plus google() for the Android target
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.romankolov:compos-pdf:1.0.0")
        }
    }
}
```

The coordinates are `io.github.romankolov:compos-pdf` with the usual KMP artifacts
(`-jvm`, `-android`, plus the Gradle metadata module for source-set resolution).

Requirements: Kotlin 2.4+, Compose Multiplatform 1.13+, JDK 17+, `compileSdk 37` on Android
(`minSdk 24`).

## Quick start

```kotlin
@Composable
fun ReportScreen() {
    val generator = rememberPdfGenerator(
        PdfConfig(
            pageSize = PdfPageSize.A4,
            margins = PdfMargins.all(32.dp),
            metadata = PdfMetadata(title = "Quarterly report", author = "Arena Labs"),
        )
    )
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize()) {
        // 1. The content that becomes the PDF. The host itself is invisible and takes no space,
        //    so the same composable can be reused inside the visible UI if you want a preview.
        PdfCaptureHost(generator) { ReportContent() }

        Button(
            onClick = {
                scope.launch {
                    when (val result = generator.export()) {
                        is PdfResult.Success -> File("report.pdf").writeBytes(result.bytes)
                        is PdfResult.Failure -> showError(result.error)
                    }
                }
            }
        ) { Text(if (generator.isCapturing) "Exporting…" else "Export PDF") }
    }
}
```

Two rules make the capture reliable:

1. **`PdfCaptureHost` must be in the composition** when `export()` is called — it owns the layer
   where the content is recorded. The exporter waits for the host to appear, so exporting from the
   first frame works too.
2. **Keep the content stable** while exporting (no animations, no `LaunchedEffect` that changes the
   layout). The exporter waits for `PdfTaskTracker` to drain, then for the layout to settle, and
   finally records twice to make sure nothing changes in between.

Async work (remote images, data loaded in a `LaunchedEffect`) can be registered so the exporter waits
for it:

```kotlin
val tracker = LocalPdfTaskTracker.current
LaunchedEffect(url) {
    tracker?.runTask(url) { image = loadImage(url) }
}
```

## Automatic pagination

The composition is measured at the width of the page body and with an unbounded height. The
resulting content height is sliced into page-sized pieces:

```
content:  ┌───────────┐      pages:  ┌───────────┐ ┌───────────┐ ┌───────────┐
          │  header   │              │  header   │ │  section  │ │  footer   │
          │  section  │   ────►      │  section  │ │  section  │ │           │
          │  section  │              │  section  │ │           │ │           │
          │  footer   │              └───────────┘ └───────────┘ └───────────┘
          └───────────┘                page 1        page 2        page 3
```

- Each page shows a **slice** of the same recording, clipped to the page body height, so a page never
  cuts a line because of image rounding and the next page continues exactly where the previous one
  stopped.
- The last page keeps the remaining height (no stretched pages).
- The layout is measured **once**; replaying the recording per page costs only the PDF drawing.

### Explicit breaks

```kotlin
Column {
    PdfPageBreak()          // cover page on its own
    CoverPage()
    PdfPageBreak()
    TableOfContents()
    ReportBody()
}
```

`PageBreakPolicy.Smart` (default) honours a marker only when the page it would end is filled by at
least `minFillRatio` (15 %) — a marker never produces a nearly empty page.
`PageBreakPolicy.FillPages` ignores markers and cuts wherever the page ends.

> Note: a `PdfPageBreak()` is a *hint* for the paginator, not a structural element. Content is not
> re-flowed; the break simply becomes the boundary of the current page when it fits.

## Scrollable and lazy content

A lazy list cannot be measured with an infinite height constraint (Compose throws), and a scrolling
column only composes what is visible. Both are captured **through their viewport**: the exporter
scrolls the content one page at a time and records each position.

```kotlin
val listState = rememberLazyListState()
val generator = rememberPdfGenerator()

Box {
    PdfCaptureHost(
        generator = generator,
        scrollHandle = PdfScrollHandle(listState),
    ) {
        LazyColumn(state = listState, modifier = Modifier.fillMaxWidth().fillMaxHeight()) {
            items(500) { Row(it) }
        }
    }
}
```

`PdfScrollHandle(state: ScrollState)` does the same for `Modifier.verticalScroll`.

How it works:

1. The host lays the content out with the page-body height as the viewport (instead of unbounded).
2. The exporter scrolls to the top, records a page, scrolls down by exactly one page body and repeats
   until the scroll has no effect (the end of the list).
3. Each recording is clipped to the viewport, so pages are exact and never overlap.

Because the viewport is the page body, an item can be cut at a page boundary. Prefer item heights that
divide the body height if that matters, or insert `PdfPageBreak()` markers where rows must stay whole.

## Page decorations

Decorations are drawn on top of each page in **PDF points**, so they are independent of
`renderDpi` and of the captured density:

```kotlin
val pdf = generator.export(
    decorator = { page ->
        page.drawFooterText(
            "compos-pdf · page ${page.info.pageNumber} of ${page.info.pageCount}",
            style = TextStyle(fontSize = 9.sp, color = Color.Gray),
        )
        page.drawFooterRightText("Arena Labs", style = TextStyle(fontSize = 9.sp))
    }
).getOrThrow()
```

Available helpers in `PdfPageDecorationScope`:

| member | description |
|---|---|
| `info: PdfPageInfo` | page number, page count, page size in pt and px, margins in px |
| `drawScope: DrawScope` | full drawing access (`drawLine`, `drawRect`, …) in page pixels |
| `measureText(text, style)` | `TextLayoutResult` for layout decisions |
| `drawText(text, topLeft, style)` | absolute placement |
| `drawHeaderText(text, style)` | centred in the top margin |
| `drawFooterText(text, style)` | centred in the bottom margin |
| `drawFooterRightText(text, style)` | right-aligned in the bottom margin |

The scope implements `Density`, so `9.sp` becomes the right pixel size automatically.

## Page geometry, metadata and quality

```kotlin
PdfConfig(
    pageSize = PdfPageSize.Letter,            // A3 A4 A5 A6 B4 B5 Letter Legal Tabloid Executive EnvelopeDL
    orientation = PdfOrientation.Landscape,   // or Portrait (default)
    margins = PdfMargins.of(start = 40.dp, top = 32.dp, end = 40.dp, bottom = 32.dp),
    density = 1f,                             // content px per pt: 1f means 1 dp == 1 pt
    renderDpi = 200,                          // raster resolution on the JVM target
    jpegQuality = 90,                         // 1..100, JVM target only
    pageBreakPolicy = PageBreakPolicy.Smart,
    metadata = PdfMetadata(
        title = "Annual report",
        author = "Arena Labs",
        subject = "FY2026",
        keywords = listOf("report", "compose"),
        creator = "compos-pdf",
    ),
)
```

Custom sizes: `PdfPageSize.ofMillimeters(210f, 330f)`, `ofInches(8.5f, 11f)`, `ofPoints(595f, 842f)`.
Margins accept `None`, `all`, `symmetric` and `of`.

`generator.config` is observable: change it and export again to produce a second document with a
different geometry (the sample app does exactly that with a "Switch to Letter" button).

## API reference

| API | purpose |
|---|---|
| `rememberPdfGenerator(config)` | creates and remembers a `PdfGeneratorState` |
| `PdfGeneratorState.export(config, decorator)` | `suspend`, returns `PdfResult` |
| `PdfGeneratorState.isCapturing` | `true` while a capture/export is running |
| `PdfGeneratorState.config` | current `PdfConfig`, can be updated |
| `PdfCaptureHost(generator, modifier, scrollHandle, content)` | hosts and records the content |
| `PdfPageBreak()` | explicit page boundary inside the captured content |
| `PdfScrollHandle(LazyListState)` / `(ScrollState)` | viewport-based capture for scrollables |
| `PdfPageDecorator` / `PdfPageDecorationScope` / `PdfPageInfo` | per-page decoration |
| `PdfResult.Success(bytes, pageCount, pageSizePt)` / `PdfResult.Failure(error)` | export result |
| `PdfResult.getOrThrow()` | convenience unwrapping |
| `PdfCaptureException` | thrown (or wrapped in `Failure`) when a capture cannot be completed |
| `PdfTaskTracker` / `LocalPdfTaskTracker` | make the exporter wait for async content |

## Output quality

| target | rendering | text | notes |
|---|---|---|---|
| Android | `android.graphics.pdf.PdfDocument` + Compose `Canvas` | **vector**, selectable | recommended for print |
| JVM / desktop | Skia `Surface` → JPEG per page → PDF | raster | `renderDpi` controls quality; 200 dpi is a good default, 300 dpi for print |

Page sizes are always expressed in PDF points (72 per inch), independent of the raster resolution.

## Examples

`compos-pdf/src/jvmTest/.../examples` contains three documents that are exported on every CI run:

- `InvoiceDocument` — a single-page invoice with a table and a highlighted footer card.
- `LongReportDocument` — 40 sections with explicit breaks, paged automatically.
- `LazyListDocument` — a 200 row `LazyColumn` captured through a `PdfScrollHandle`.

Run `./gradlew :compos-pdf:jvmTest` and look at `compos-pdf/build/ci-out/examples/*.pdf`; the CI
publishes them as `.ci/artifacts/examples/`. The sample desktop application (`:sample`) contains
interactive versions of the same documents.

## Building and testing

```bash
./gradlew :compos-pdf:assemble             # compile all targets, build the Android AAR
./gradlew :compos-pdf:jvmTest              # unit + end-to-end tests (writes PDFs to build/ci-out)
./gradlew :compos-pdf:publishToMavenLocal  # publish to ~/.m2
./gradlew :sample:run                      # desktop demo application
```

The test suite covers the paginator, page sizes, the PDF writer (object layout, `/DCTDecode` image
streams, cross-reference table) and five end-to-end scenarios: a tall composition sliced into pages,
explicit breaks, decorated page numbers, a `LazyColumn` paged by scrolling, and the failure mode when
no host is present. `GraphicsLayerCaptureTest` pins the capture mechanism itself
(`DrawScope.record` + `drawContent()`).

CI (`.github/workflows/ci.yml`) runs assemble + jvmTest + publish + `:sample:compileKotlinJvm` on
every push and publishes the logs, the test summary and the generated PDFs back into `.ci/` on the
branch — see [.ci/README.txt](.ci/README.txt) for that read-back channel.

## Limitations

- **The captured content must not be interactive**: gestures, `Button`s and focus rings are captured
  as they are drawn, but the export only sees the state that is currently composed.
- **Animations**: `InfiniteTransition`s never settle, so the exporter records twice and uses the last
  recording after a fixed number of frames. Disable animations for production exports.
- **Lazy lists** require the `PdfScrollHandle`; without it, measuring them throws (Compose rule) and
  the export fails with a `PdfCaptureException`.
- **Desktop output is raster**. Vector output on the JVM needs a Skia display-list → PDF backend,
  which the current Compose desktop renderer does not expose.
- The **Android sink is compile-verified, not runtime-tested**: CI has no emulator, so
  `AndroidPdfPageSink` (the `PdfDocument` / vector path) is only exercised by the compiler. Everything
  the pipeline shares — capture protocol, paginator, renderer, decorations — is covered by the JVM
  end-to-end tests.
- The Android target needs `compileSdk 37`. The Kotlin Multiplatform Android DSL cannot express the
  minor version that Compose 1.13 asks for (37.1); the build works around it by generating the AAR
  metadata file itself (see `compos-pdf/build.gradle.kts`).

## Documentation

- [docs/architecture.md](docs/architecture.md) — capture pipeline, record protocol, page sinks, PDF writer
- [docs/pagination.md](docs/pagination.md) — paginator rules, policy, worked examples
- [docs/recipes.md](docs/recipes.md) — copy-paste patterns (metadata, letterheads, lazy lists, testing)
- [docs/compose-to-pdf-migration.md](docs/compose-to-pdf-migration.md) — mapping from the reference API

## License

MIT — see [LICENSE](LICENSE). Based on [jksalcedo/compose-to-pdf](https://github.com/jksalcedo/compose-to-pdf)
(MIT, © 2025 Jaressen Kyle Salcedo).
