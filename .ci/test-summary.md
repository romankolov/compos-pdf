# Test summary

| module | suite | tests | failures | skipped | duration |
|---|---|---|---|---|---|
| compos-pdf | GraphicsLayerCaptureTest[jvm] | 1 | 0 | 0 | 0.649s |
| compos-pdf | PaginationTest[jvm] | 10 | 0 | 0 | 0.006s |
| compos-pdf | PdfExportTest[jvm] | 5 | 0 | 0 | 6.359s |
| compos-pdf | PdfFileAssemblerTest[jvm] | 6 | 0 | 0 | 0.008s |
| compos-pdf | PdfPageSizeTest[jvm] | 8 | 0 | 0 | 0.003s |
| compos-pdf | ExamplePdfTest[jvm] | 3 | 0 | 0 | 3.236s |
| compos-pdf | SampleCatalogTest[jvm] | 9 | 1 | 0 | 2.379s |

**FAILED** `io.github.romankolov.composepdf.examples.SampleCatalogTest.explicitBreakSamplesComparePolicies[jvm]` — java.lang.AssertionError: honouring breaks costs extra pages

## Diagnostics

```
DIAG brochure: breaks=[520.0, 775.0] smart=3 fill=3
```
