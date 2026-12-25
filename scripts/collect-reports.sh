#!/usr/bin/env bash
# Collects build diagnostics + generated artifacts into /tmp/ci-out for publish-ci.sh.
set -uo pipefail

out="${1:-/tmp/ci-out}"
mkdir -p "$out"

summary="$out/test-summary.md"
{
  echo "# Test summary"
  echo
  echo "| module | suite | tests | failures | skipped | duration |"
  echo "|---|---|---|---|---|---|"
} > "$summary"

found=0
while IFS= read -r file; do
  found=1
  python3 - "$file" >> "$summary" <<'PY'
import sys, xml.etree.ElementTree as ET, os
path = sys.argv[1]
try:
    root = ET.parse(path).getroot()
except Exception as exc:  # noqa: BLE001
    print(f"| ? | ? | ? | ? | ? | could not parse {os.path.basename(path)}: {exc} |")
    sys.exit(0)
suite = root.get("name") or os.path.basename(path)
tests = root.get("tests") or "0"
failures = root.get("failures") or "0"
errors = root.get("errors") or "0"
skipped = root.get("skipped") or "0"
time = root.get("time") or "?"
module = path.split("/build/")[0] if "/build/" in path else "?"
name = module.split("/")[-1]
bad = int(failures) + int(errors) if failures.isdigit() and errors.isdigit() else 0
print(f"| {name} | {suite} | {tests} | {bad} | {skipped} | {time}s |")
if bad:
    for case in root.iter("testcase"):
        for failure in list(case.iter("failure")) + list(case.iter("error")):
            message = (failure.get("message") or "").strip().replace("\n", " ")[:400]
            print()
            print(f"**FAILED** `{case.get('classname')}.{case.get('name')}` — {message}")
PY
done < <(find . -path '*/build/test-results/*' -name '*.xml' -not -name '*.bin' 2>/dev/null | sort)

if [ "$found" -eq 0 ]; then
  echo "| - | no test results found | - | - | - | - |" >> "$summary"
fi

# Diagnostic lines printed by tests (DIAG ...)
diag=$(grep -h -o "DIAG[^<]*" $(find . -path '*/build/test-results/*' -name '*.xml' 2>/dev/null) 2>/dev/null | sort -u || true)
if [ -n "$diag" ]; then
  {
    echo
    echo "## Diagnostics"
    echo
    echo '```'
    echo "$diag"
    echo '```'
  } >> "$summary"
fi

# Generated example PDFs and any other artifacts produced by tests
while IFS= read -r dir; do
  mkdir -p "$out/artifacts"
  cp -a "$dir"/. "$out/artifacts"/ 2>/dev/null
done < <(find . -type d -path '*/build/ci-out' 2>/dev/null)

# Kotlin compiler diagnostics that are easier to read as a separate file
if [ -f /tmp/build.log ]; then
  grep -E "^(e|w): |FAILURE|What went wrong|Caused by|error:" /tmp/build.log | head -300 > "$out/errors.txt" || true
fi

echo "collected reports into $out"
ls -R "$out" | head -40
