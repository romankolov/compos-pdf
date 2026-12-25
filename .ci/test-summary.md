# Test summary

| module | suite | tests | failures | skipped | duration |
|---|---|---|---|---|---|
| compos-pdf | GraphicsLayerDiagnosticTest[jvm] | 2 | 0 | 0 | 0.736s |
| compos-pdf | PaginationTest[jvm] | 10 | 0 | 0 | 0.008s |
| compos-pdf | PdfExportTest[jvm] | 5 | 3 | 0 | 6.04s |

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.lazyListIsPagedByScrollingThroughIt[jvm]` — java.lang.AssertionError: page 1 of the lazy list capture is blank

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.explicitPageBreakStartsANewPage[jvm]` — java.lang.AssertionError: the break marker has to start a second page expected:<2> but was:<1>

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.tallCompositionIsSplitIntoPages[jvm]` — java.lang.AssertionError: first page header: expected Color(1.0, 0.0, 0.0, 1.0, sRGB IEC61966-2.1) at (300, 60) but found Color(1.0, 1.0, 1.0, 1.0, sRGB IEC61966-2.1)
| compos-pdf | PdfFileAssemblerTest[jvm] | 6 | 0 | 0 | 0.005s |
| compos-pdf | PdfPageSizeTest[jvm] | 8 | 0 | 0 | 0.002s |
| compos-pdf | ExamplePdfTest[jvm] | 3 | 0 | 0 | 1.943s |
