#!/usr/bin/env bash
set -euo pipefail

# Run only after signing and verifying the APK from the selected tag.
tag=${RELEASE_TAG:?}
apk="apps/android/build/outputs/apk/release/${APK_NAME:?}"
notes="${RUNNER_TEMP:?}/release-notes.md"
test -s "$apk"
test -s "$notes"

local_tag=$(git rev-parse --verify "refs/tags/$tag")
remote_tag=$(gh api "repos/{owner}/{repo}/git/ref/tags/$tag" --jq .object.sha)
if [[ $local_tag != "$remote_tag" ]]; then
  echo "Tag $tag changed during the build" >&2
  exit 1
fi

# List drafts too. An API failure must never be treated as a missing release.
digest=$(sha256sum "$apk" | cut -d' ' -f1)
state=$(
  gh api --paginate --slurp 'repos/{owner}/{repo}/releases?per_page=100' |
    jq -er --arg tag "$tag" --arg apk "$APK_NAME" --arg digest "sha256:$digest" --rawfile notes "$notes" '
      def normalize: gsub("\r\n"; "\n") | sub("\n+$"; "");
      if type != "array" or length == 0 or any(.[]; type != "array") then error("Invalid release list") else . end |
      [.[][] | select(.tag_name == $tag)] |
      if length == 0 then "new"
      elif length == 1 and (.[0] |
        .draft == false and .prerelease == false and .name == ("Kestrel " + $tag) and
        (.body | normalize) == ($notes | normalize) and
        any(.assets[]; .name == $apk and .state == "uploaded" and .digest == $digest)
      ) then "complete"
      else error("Incomplete or conflicting release. Inspect the existing release and APK before recovery.")
      end
    '
)

case "$state" in
  complete) echo "Release $tag already matches the changelog and APK" ;;
  new) gh release create "$tag" "$apk" --verify-tag --title "Kestrel $tag" --notes-file "$notes" ;;
  *) exit 1 ;;
esac
