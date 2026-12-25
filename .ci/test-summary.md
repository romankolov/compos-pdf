# Test summary

| module | suite | tests | failures | skipped | duration |
|---|---|---|---|---|---|
| compos-pdf | GraphicsLayerDiagnosticTest[jvm] | 2 | 0 | 0 | 0.876s |
| compos-pdf | PaginationTest[jvm] | 10 | 0 | 0 | 0.014s |
| compos-pdf | PdfExportTest[jvm] | 5 | 3 | 0 | 6.377s |

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.lazyListIsPagedByScrollingThroughIt[jvm]` — java.lang.AssertionError: page 1 of the lazy list capture is blank

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.explicitPageBreakStartsANewPage[jvm]` — java.lang.AssertionError: : expected Color(1.0, 0.0, 0.0, 1.0, sRGB IEC61966-2.1) at (300, 50) but found Color(1.0, 1.0, 1.0, 1.0, sRGB IEC61966-2.1)

**FAILED** `io.github.romankolov.composepdf.PdfExportTest.tallCompositionIsSplitIntoPages[jvm]` — java.lang.AssertionError: first page header: expected Color(1.0, 0.0, 0.0, 1.0, sRGB IEC61966-2.1) at (300, 60) but found Color(1.0, 1.0, 1.0, 1.0, sRGB IEC61966-2.1)
| compos-pdf | PdfFileAssemblerTest[jvm] | 6 | 0 | 0 | 0.008s |
| compos-pdf | PdfPageSizeTest[jvm] | 8 | 0 | 0 | 0.003s |
| compos-pdf | ExamplePdfTest[jvm] | 3 | 0 | 0 | 2.431s |

## Diagnostics

```
DIAG offscreen: size=80 x 80 center=0x0 nonWhite=0
DIAG onscreen: size=80 x 80 center=0x0 nonWhite=0
```
