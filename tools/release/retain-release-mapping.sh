#!/usr/bin/env bash
set -euo pipefail
umask 077

fail() {
  echo "$1" >&2
  exit 1
}

outputs="${ANDROID_MODULE:?}/build/outputs"
apk="$outputs/apk/release/${APK_NAME:?}"
mapping="$outputs/mapping/release/mapping.txt"
marker=$(unzip -p "$apk" classes.dex | LC_ALL=C grep -aoE '~~(D8|R8)\{[^}]*\}') ||
  fail 'Cannot identify the APK compiler'
[[ $marker != *$'\n'* ]] || fail 'Ambiguous APK compiler markers'
if [[ $GITHUB_EVENT_NAME == workflow_dispatch && $marker == '~~D8{'* && ! -e $mapping ]]; then
  jq -e '.backend == "dex"' <<< "${marker:4}" >/dev/null || fail 'Invalid D8 marker'
  echo 'Legacy D8 retry: no R8 mapping required'
  exit 0
fi

[[ $marker == '~~R8{'* && -s $mapping ]] || fail 'Missing R8 marker or mapping'
read -r id hash line < <(awk '
  /^# pg_map_id: / { id = $3 }
  /^# pg_map_hash: SHA-256 / { print id, $4, NR; exit }
' "$mapping") || fail 'Missing R8 mapping header'
[[ $id =~ ^[0-9a-f]{64}$ && $hash =~ ^[0-9a-f]{64}$ ]] || fail 'Invalid R8 mapping header'
jq -e --arg id "$id" '."pg-map-id" == $id' <<< "${marker:4}" >/dev/null ||
  fail 'R8 map ID does not match the signed APK'
# R8 hashes the bytes after the pg_map_hash line, not the header.
actual=$(tail -n "+$((line + 1))" "$mapping" | sha256sum | cut -d' ' -f1)
[[ $actual == "$hash" ]] || fail 'Invalid mapping content hash'

: "${GH_TOKEN:?Missing ANDROID_MAPPING_TOKEN}"
[[ ${ANDROID_MAPPING_REPOSITORY:-} =~ ^[A-Za-z0-9_][A-Za-z0-9_.-]*$ ]] ||
  fail 'Set ANDROID_MAPPING_REPOSITORY to a repository name without an owner'
export GH_REPO="${GITHUB_REPOSITORY_OWNER:?}/$ANDROID_MAPPING_REPOSITORY"
target=$(gh api "repos/$GH_REPO" --jq 'select(.visibility == "private" and .fork == false) | .full_name')
[[ $target == "$GH_REPO" ]] || fail 'Expected a dedicated private mapping repository'

digest=$(sha256sum "$apk" | cut -d' ' -f1)
commit=$(git rev-parse HEAD)
asset="${RELEASE_TAG:?}-${VERSION_CODE:?}-$commit-$digest-${GITHUB_RUN_ID:?}-${GITHUB_RUN_ATTEMPT:?}.txt.gz"
dir=$(mktemp -d "${RUNNER_TEMP:?}/mapping.XXXXXXXX")
gzip -nc "$mapping" > "$dir/$asset"
gh release upload android-r8 "$dir/$asset"
gh release download android-r8 --pattern "$asset" --output - | cmp -s - "$dir/$asset" ||
  fail 'Cannot verify the private mapping copy'
echo "Verified private R8 mapping for APK SHA-256 $digest"
