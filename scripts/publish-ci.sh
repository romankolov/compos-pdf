#!/usr/bin/env bash
# Publishes build reports (logs, test summaries, generated files) back into the repository so that
# they can be inspected without access to the GitHub Actions log API.
#
# Reports are committed to the `.ci/` directory of the current branch with a `[skip ci]` marker.
#
# Usage: publish-ci.sh <file-or-dir> [more...]
set -uo pipefail

if [ "$#" -eq 0 ]; then echo "nothing to publish"; exit 0; fi

: "${GITHUB_TOKEN:?GITHUB_TOKEN required}"
: "${GITHUB_REPOSITORY:?GITHUB_REPOSITORY required}"

branch="${GITHUB_HEAD_REF:-${GITHUB_REF_NAME:-}}"
if [ -z "$branch" ]; then
  echo "publish-ci: not a branch build, skipping"
  exit 0
fi

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
cd "$repo_root" || exit 1

mkdir -p .ci
for item in "$@"; do
  if [ -d "$item" ]; then
    cp -a "$item"/. .ci/ 2>/dev/null
  elif [ -f "$item" ]; then
    cp -a "$item" .ci/
  else
    echo "publish-ci: skipping missing input: $item"
  fi
done

printf 'updated: %s\nrun: %s\nsha: %s\nbranch: %s\n' \
  "$(date -u +%FT%TZ)" "${GITHUB_RUN_NUMBER:-?}" "${GITHUB_SHA:-?}" "$branch" > .ci/README.txt

git config user.email "ci@compos-pdf.invalid"
git config user.name "compos-pdf CI"
git add -A .ci
if git diff --cached --quiet; then
  echo "publish-ci: nothing changed"
  exit 0
fi
git commit -q -m "ci: build report ${GITHUB_RUN_NUMBER:-?} [skip ci]"

for attempt in 1 2 3; do
  if git push origin "HEAD:refs/heads/$branch"; then
    echo "publish-ci: pushed report to $branch"
    exit 0
  fi
  echo "publish-ci: push failed (attempt $attempt), rebasing"
  git fetch origin "$branch" && git rebase "origin/$branch" || git rebase --abort
  sleep 2
done

echo "publish-ci: could not publish report"
exit 0
