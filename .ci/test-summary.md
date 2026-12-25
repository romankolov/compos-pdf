# Test summary

| module | suite | tests | failures | skipped | duration |
|---|---|---|---|---|---|
| compos-pdf | GraphicsLayerCaptureTest[jvm] | 1 | 0 | 0 | 0.627s |
| compos-pdf | PaginationTest[jvm] | 10 | 0 | 0 | 0.005s |
| compos-pdf | PdfExportTest[jvm] | 5 | 0 | 0 | 6.271s |
| compos-pdf | PdfFileAssemblerTest[jvm] | 6 | 0 | 0 | 0.006s |
| compos-pdf | PdfPageSizeTest[jvm] | 8 | 0 | 0 | 0.003s |
| compos-pdf | ExamplePdfTest[jvm] | 3 | 0 | 0 | 2.388s |
| compos-pdf | SampleCatalogTest[jvm] | 9 | 1 | 0 | 1.682s |

**FAILED** `io.github.romankolov.composepdf.examples.SampleCatalogTest.explicitBreakSamplesComparePolicies[jvm]` — java.lang.AssertionError: honouring breaks costs extra pages

## Diagnostics

```
DIAG fill: pages=3 breaks=[520.0, 775.0] content=531 x 1867
DIAG smart: pages=3 breaks=[520.0, 775.0] content=531 x 1867
```
