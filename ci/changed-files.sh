#!/usr/bin/env bash
cd "${1:-$(dirname "$0")/..}" || exit 1
mkdir -p build/ci
changed="$(git status --porcelain --untracked-files=no)"
if [ -n "$changed" ]; then
  echo "CHANGED FILES CHECK FAILED - the build changed committed files; run it on the branch and commit them:"
  echo "$changed" | sed 's/^/  /'
  git diff > build/ci/changed-files.diff
  exit 1
fi
echo "CHANGED FILES CHECK PASSED - the build changed no committed file"
