#!/usr/bin/env bash
# Publishes CI output (logs, reports, artifacts) to the orphan branch `ci-logs`
# so build results can be inspected without GitHub Actions log access.
#
# Usage: publish-ci.sh <file-or-dir> [more...]
set -uo pipefail

if [ "$#" -eq 0 ]; then echo "nothing to publish"; exit 0; fi

: "${GITHUB_TOKEN:?GITHUB_TOKEN required}"
: "${GITHUB_REPOSITORY:?GITHUB_REPOSITORY required}"

# Resolve inputs to absolute paths before we change directory.
resolved=()
for item in "$@"; do
  if [ -e "$item" ]; then
    resolved+=("$(cd "$(dirname "$item")" && pwd)/$(basename "$item")")
  else
    echo "publish-ci: skipping missing input: $item"
  fi
done

work=$(mktemp -d)
cd "$work" || exit 1
git init -q .
git config user.email "ci@compos-pdf.invalid"
git config user.name "compos-pdf CI"
git remote add origin "https://x-access-token:${GITHUB_TOKEN}@github.com/${GITHUB_REPOSITORY}.git"

# Keep artifacts published by earlier runs.
git fetch -q --depth 1 origin ci-logs 2>/dev/null && git checkout -q FETCH_HEAD -- . 2>/dev/null
mkdir -p ci

for item in "${resolved[@]}"; do
  if [ -d "$item" ]; then
    cp -a "$item"/. ci/ 2>/dev/null
  else
    cp -a "$item" ci/
  fi
done

printf 'updated: %s\nrun: %s\nsha: %s\n' "$(date -u +%FT%TZ)" "${GITHUB_RUN_NUMBER:-?}" "${GITHUB_SHA:-?}" > ci/README.txt

git add -A ci
git commit -q -m "ci: publish run ${GITHUB_RUN_NUMBER:-?} (${GITHUB_SHA:-?})" || { echo "nothing new"; exit 0; }
git push -q --force origin HEAD:ci-logs && echo "published to ci-logs"
