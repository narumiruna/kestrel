#!/usr/bin/env bash
set -euo pipefail

fail() {
  echo "$1" >&2
  exit 1
}

[[ $# -le 1 ]] || fail 'usage: resolve-release-metadata.sh [<release-tag>|--current|--changenote]'
version_name=$(grep '^appVersionName=' gradle.properties | cut -d= -f2-)
version_code=$(grep '^appVersionCode=' gradle.properties | cut -d= -f2-)
[[ $version_name =~ ^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$ ]] || fail 'Invalid appVersionName'
[[ $version_code =~ ^[1-9][0-9]{0,9}$ && $version_code -le 2147483647 ]] || fail 'Invalid appVersionCode'
tag="v$version_name"

for workspace in apps/backend apps/web; do
  jq -e --arg v "$version_name" '.version == $v' "$workspace/package.json" >/dev/null ||
    fail "$workspace/package.json must match appVersionName=$version_name"
  jq -e --arg v "$version_name" --arg w "$workspace" '.packages[$w].version == $v' package-lock.json >/dev/null ||
    fail "package-lock.json must match appVersionName=$version_name for $workspace"
done

case "${1:---current}" in
  --current) ;;
  --changenote)
    head=$(git rev-parse HEAD)
    [[ $head == "${CHANGENOTE_RELEASE_COMMIT:?}" ]] || fail 'Unexpected release commit'
    jq -e --arg v "$version_name" --arg tag "$tag" '
      type == "array" and length == 1 and
      .[0].package == "kestrel" and .[0].version == $v and .[0].tag == $tag
    ' <<< "${CHANGENOTE_RELEASES:?}" >/dev/null || fail 'Unexpected Changenote release batch'
    exit 0
    ;;
  *) [[ $1 == "$tag" ]] || fail "Expected tag $tag" ;;
esac

if [[ -n ${GITHUB_OUTPUT:-} ]]; then
  {
    echo "tag=$tag"
    echo "version_name=$version_name"
    echo "version_code=$version_code"
    echo "apk_name=kestrel-$version_name-release.apk"
  } >> "$GITHUB_OUTPUT"
fi

echo "Resolved release metadata: tag=$tag version_name=$version_name version_code=$version_code"
