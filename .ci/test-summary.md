# Test summary

| module | suite | tests | failures | skipped | duration |
|---|---|---|---|---|---|
| compos-pdf | GraphicsLayerCaptureTest[jvm] | 1 | 0 | 0 | 0.809s |
| compos-pdf | PaginationTest[jvm] | 10 | 0 | 0 | 0.007s |
| compos-pdf | PdfExportTest[jvm] | 5 | 0 | 0 | 6.402s |
| compos-pdf | PdfFileAssemblerTest[jvm] | 6 | 0 | 0 | 0.007s |
| compos-pdf | PdfPageSizeTest[jvm] | 8 | 0 | 0 | 0.002s |
| compos-pdf | ExamplePdfTest[jvm] | 3 | 0 | 0 | 3.206s |
| compos-pdf | SampleCatalogTest[jvm] | 9 | 1 | 0 | 2.171s |

**FAILED** `io.github.romankolov.composepdf.examples.SampleCatalogTest.explicitBreakSamplesComparePolicies[jvm]` — java.lang.AssertionError: honouring breaks costs extra pages

## Diagnostics

```
DIAG fill: pages=3 breaks=[520.0, 775.0] content=531 x 1867
DIAG plan: title=Async content h=228.0 body=793.88983 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Brochure · FillPages h=1867.0 body=777.88983 breaks=[520.0, 775.0] policy=false slices=3 offsets=[0.0, 777.88983, 1555.7797]
DIAG plan: title=Brochure · Smart h=1867.0 body=777.88983 breaks=[520.0, 775.0] policy=true slices=3 offsets=[0.0, 775.0, 1552.8899]
DIAG plan: title=Engineering report h=5086.0 body=777.88983 breaks=[1299.0, 2553.0, 3807.0, 5061.0] policy=true slices=9 offsets=[0.0, 777.88983, 1299.0, 2076.89, 2553.0, 3330.89, 3807.0, 4584.8896, 5061.0]
DIAG plan: title=Invoice #2026-0042 h=418.0 body=777.88983 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Menu · A4 h=285.0 body=793.88983 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Menu · Letter h=285.0 body=744.0 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Menu · custom h=285.0 body=518.92914 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Multi · invoice h=418.0 body=793.88983 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Multi · menu h=285.0 body=547.2756 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Quality showcase h=285.0 body=555.2756 breaks=[] policy=true slices=1 offsets=[0.0]
DIAG plan: title=Quarterly engineering report h=1639.0 body=777.88983 breaks=[] policy=true slices=3 offsets=[0.0, 777.88983, 1555.7797]
DIAG plan: title=Warehouse inventory h=1171.0 body=552.0 breaks=[] policy=true slices=3 offsets=[0.0, 552.0, 1104.0]
DIAG plan: title=null h=1800.0 body=793.88983 breaks=[] policy=true slices=3 offsets=[0.0, 793.88983, 1587.7797]
DIAG plan: title=null h=2100.0 body=793.88983 breaks=[] policy=true slices=3 offsets=[0.0, 793.88983, 1587.7797]
DIAG plan: title=null h=400.0 body=793.88983 breaks=[200.0] policy=true slices=2 offsets=[0.0, 200.0]
DIAG smart: pages=3 breaks=[520.0, 775.0] content=531 x 1867
```
