# Kestrel change notes

Android, Backend and Web release as one package: `kestrel`. Include one note per independent release change in the same PR. Documentation, tests and refactors with no effect on the release need no note.

From the repository root, run:

```sh
uvx changenote@0.16.0 add map-marker --package kestrel --bump patch --message "Keep the selected marker visible when the map moves."
uvx changenote@0.16.0 status
```

Alternatively, write `.changenote/map-marker.md`:

```markdown
---
kestrel: patch
---

Keep the selected marker visible when the map moves.
```

Use `patch` for fixes, `minor` for compatible features and `major` for breaking changes. Describe the user impact and any required action. The highest requested bump wins. Edit the note, not the generated changelog or version files.

The [release process](../docs/operations.md#release-process) consumes these notes in one Release PR. Merging that PR also triggers production deployment.
