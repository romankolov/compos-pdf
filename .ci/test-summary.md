# Test summary

| module | suite | tests | failures | skipped | duration |
|---|---|---|---|---|---|
| compos-pdf | PaginationTest[jvm] | 10 | 0 | 0 | 0.027s |
| compos-pdf | PdfExportTest[jvm] | 5 | 4 | 0 | 1.165s |

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.lazyListIsPagedByScrollingThroughIt[jvm]` — io.github.romankolov.composepdf.PdfCaptureException: The PdfCaptureHost was never composed

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.pageDecoratorDrawsPageNumbers[jvm]` — io.github.romankolov.composepdf.PdfCaptureException: The PdfCaptureHost was never composed

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.explicitPageBreakStartsANewPage[jvm]` — io.github.romankolov.composepdf.PdfCaptureException: The PdfCaptureHost was never composed

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.tallCompositionIsSplitIntoPages[jvm]` — io.github.romankolov.composepdf.PdfCaptureException: The PdfCaptureHost was never composed
| compos-pdf | PdfFileAssemblerTest[jvm] | 6 | 1 | 0 | 0.033s |

**FAILED** `io.github.romankolov.composepdf.PdfFileAssemblerTest.storesTheImageStreamWithItsLength[jvm]` — java.lang.AssertionError: Expected value to be true.
| compos-pdf | PdfPageSizeTest[jvm] | 8 | 1 | 0 | 0.006s |

**FAILED** `io.github.romankolov.composepdf.PdfPageSizeTest.customSizesCanBeCreatedFromWithDifferentUnits[jvm]` — java.lang.AssertionError: Expected <288.0> with absolute tolerance <0.01>, actual <72.0>.
| compos-pdf | ExamplePdfTest[jvm] | 3 | 3 | 0 | 0.183s |

**FAILED** `io.github.romankolov.composepdf.examples.ExamplePdfTest.invoiceExample[jvm]` — java.lang.AssertionError: capture failed

**FAILED** `io.github.romankolov.composepdf.examples.ExamplePdfTest.lazyListExample[jvm]` — java.lang.IllegalStateException: Vertically scrollable component was measured with an infinity maximum height constraints, which is disallowed. One of the common reasons is nesting layouts like LazyColumn and Column(Modifier.verticalScroll()). If you want to add a header before the list of items please add a header as a separate item() before the main items() inside the LazyColumn scope. There cou

**FAILED** `io.github.romankolov.composepdf.examples.ExamplePdfTest.longReportExample[jvm]` — java.lang.AssertionError: capture failed
