# Test summary

| module | suite | tests | failures | skipped | duration |
|---|---|---|---|---|---|
| compos-pdf | GraphicsLayerCaptureTest[jvm] | 1 | 0 | 0 | 1.233s |
| compos-pdf | PaginationTest[jvm] | 10 | 0 | 0 | 0.007s |
| compos-pdf | PdfExportTest[jvm] | 5 | 0 | 0 | 6.681s |
| compos-pdf | PdfFileAssemblerTest[jvm] | 6 | 0 | 0 | 0.006s |
| compos-pdf | PdfPageSizeTest[jvm] | 8 | 0 | 0 | 0.002s |
| compos-pdf | ExamplePdfTest[jvm] | 3 | 0 | 0 | 3.335s |
| compos-pdf | SampleCatalogTest[jvm] | 9 | 1 | 0 | 2.166s |

**FAILED** `io.github.romankolov.composepdf.examples.SampleCatalogTest.explicitBreakSamplesComparePolicies[jvm]` — java.lang.AssertionError: honouring breaks costs extra pages

## Diagnostics

```
DIAG fill: pages=3 breaks=[520.0, 775.0] content=531 x 1867
DIAG plan: h=1171.0 body=552.0 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=1639.0 body=777.88983 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=1800.0 body=793.88983 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=1867.0 body=777.88983 breaks=[520.0, 775.0] policy=PageBreakPolicy(honorExplicitBreaks=false, minFillRatio=0.0)
DIAG plan: h=1867.0 body=777.88983 breaks=[520.0, 775.0] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=2100.0 body=793.88983 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=228.0 body=793.88983 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=285.0 body=518.92914 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=285.0 body=547.2756 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=285.0 body=555.2756 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=285.0 body=744.0 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=285.0 body=793.88983 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=400.0 body=793.88983 breaks=[200.0] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=418.0 body=777.88983 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=418.0 body=793.88983 breaks=[] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG plan: h=5086.0 body=777.88983 breaks=[1299.0, 2553.0, 3807.0, 5061.0] policy=PageBreakPolicy(honorExplicitBreaks=true, minFillRatio=0.15)
DIAG smart: pages=3 breaks=[520.0, 775.0] content=531 x 1867
```
