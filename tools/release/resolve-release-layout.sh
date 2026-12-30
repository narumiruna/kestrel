#!/usr/bin/env bash
set -euo pipefail

# A manual retry checks out a historical tag. Use its tracked sources, not build outputs.
directory_for() {
  local path
  path=$(git ls-tree -r --name-only HEAD -- "$@")
  if [[ $path != "$1" && $path != "$2" ]]; then
    echo "Missing or ambiguous release path: $*" >&2
    exit 1
  fi
  dirname "$path"
}

android=$(directory_for app/build.gradle.kts apps/android/build.gradle.kts)
scripts=$(directory_for scripts/resolve-release-metadata.sh tools/release/resolve-release-metadata.sh)
publisher=$(directory_for scripts/publish-release.sh tools/release/publish-release.sh)
if [[ $scripts != "$publisher" || ($android == app && $scripts != scripts) ]]; then
  echo 'Inconsistent release layout' >&2
  exit 1
fi

printf 'android=%s\nscripts=%s\n' "$android" "$scripts"
