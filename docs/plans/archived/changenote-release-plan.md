# Kestrel releases with Changenote

Created: 2026-12-21
Updated: 2026-12-21

## Goal

Release Android, Backend, and Web as **one product**. Contributors describe changes in Markdown. Changenote maintains one Release PR with one version and one changelog. Merging that PR authorizes one `vX.Y.Z` tag. Keep the signed Android APK and the existing production deployment trigger.

## Context

At `eec9d84`, `gradle.properties` has `appVersionName=0.10.0` and `appVersionCode=20`. Both workspace manifests and both workspace entries in `package-lock.json` match `0.10.0`. The private root `package.json` has no version. The latest local release tag is `v0.10.0`.

Before this change, `bump-version.yml` ran `scripts/bump-version.py` and pushed directly to `main`. `tag-release.yml` monitored version files and pushed a tag. Both `release.yml` and `deploy.yml` listen for `v*`. **Deploy does not wait for APK signing.** The new process must make this clear before a maintainer merges a Release PR.

## Architecture

Use one package, not a fixed group. The `.changenote/config.json` configuration is:

```json
{
  "packages": {
    "kestrel": {
      "path": ".",
      "version_file": "gradle.properties",
      "version_outputs": ["backend/package.json", "web/package.json"],
      "tag_prefix": "v"
    }
  }
}
```

Changenote increments `appVersionCode` once per release, including Web-only changes. It refreshes the root npm lockfile through the workspace manifests. Do not add a root npm version, a `VERSION` file, per-platform tags, or a second version calculator.

```mermaid
flowchart TD
    A[Change notes merged into main] --> B[New release-pr.yml updates one Release PR]
    B --> C[CI passes and maintainer approves release and deploy]
    C --> D[Merge Release PR into main]
    D --> E[Changenote verifies the merge and pushes one tag]
    E --> F[Updated release.yml signs and verifies the APK]
    F --> G[Publish one GitHub Release with changelog and APK]
    E --> H[Existing deploy.yml deploys the same tag]
```

References: Changenote CLI `v0.16.0` [Android](https://github.com/changenote/changenote/blob/v0.16.0/docs/android.md), [additional version files](https://github.com/changenote/changenote/blob/v0.16.0/docs/configuration.md#additional-version-files-and-tag-prefixes), [lockfiles](https://github.com/changenote/changenote/blob/v0.16.0/docs/lockfiles.md), and [Action `v0.5.0`](https://github.com/changenote/action/blob/v0.5.0/docs/github-actions.md). The Action and CLI have separate versions. The local `changenote` executable is `0.13.1`; use the pinned CLI for validation.

## Plan

- [x] Prove the configuration in a disposable Git fixture using the actual version files, root npm manifest and lockfile. Use `uvx changenote@0.16.0` and Node.js 22. Select and record an exact compatible npm version for both PR generation and replay. Run `doctor`, `status`, and `version` there. Stop before replacing automation if the workspace lockfile changes unrelated dependencies, fails to refresh, or cannot be reproduced.
- [x] Add the configuration and `.changenote/README.md` with a `kestrel: patch` example and the `minor` and `major` rules. A release-impacting change gets a note; docs or test changes with no release impact need none. No placeholder note, baseline bump, or historical tag on adoption. Let the first real Release PR generate root `CHANGELOG.md`. Review changes since `v0.10.0` separately for the first release; Changenote does not infer them from commits.
- [x] Add `.github/workflows/release-pr.yml` for normal `main` pushes and manual PR refresh on `main` only. Reject forced or deleted pushes. Use a serialized job with `cancel-in-progress: false`, full history and `persist-credentials: false`. Review and pin `changenote/action` to the full `v0.5.0` commit `ea79339c2c4d70b5be81251aea922b487c6b496c` and set CLI `version: 'v0.16.0'`, Node.js 22 and the tested npm version. Pass an approved repository-scoped token via `github-token` so Release PR CI and both tag workflows run. Do not give this job signing or deployment secrets.
- [x] Set `push-git-tags: 'true'` and `create-github-releases: 'false'`. Use the root Action's trusted `publish-script` only for read-only checks before tagging. This hook limits publication to a verified managed Release PR merge. Check `HEAD` against `CHANGENOTE_RELEASE_COMMIT`, require exactly one `kestrel` entry in `CHANGENOTE_RELEASES`, and validate its version and tag with `scripts/resolve-release-metadata.sh`. Extend the validator to check both lockfile entries and a positive Android code. A mismatch must stop the tag, not repair the files. Do not tag by PR title or file path.
- [x] Update `.github/workflows/release.yml` as the only GitHub Release publisher. Retain tag pushes and manual retry for an existing tag, Java 26, all signing checks, `apksigner`, artifact upload and `kestrel-X.Y.Z-release.apk`. Verify the actual APK version name and code against the tagged files. Read the tagged entry with `changenote release-notes --package kestrel --version "$VERSION_NAME"` and use `gh release create --verify-tag --notes-file` instead of `--generate-notes`. Stop on missing or ambiguous notes for managed releases. Preserve existing historical releases. Replace `--clobber` with a no-op for completed matching releases and explicit recovery for missing assets or conflicts.
- [x] In the same cutover, retire `bump-version.yml`, `tag-release.yml` and `scripts/bump-version.py` so there is no second writer. Leave `deploy.yml`, production Compose and signing credentials unchanged. Update `README.md` and `docs/operations.md` with note creation, PR review, token requirements, parallel deployment, manual retries and pre-migration tag limits. Verify no active workflow or command refers to the retired automation.

### Validation evidence

- The metadata fixture with Node.js 22.23.4, npm 10.9.9 and CLI 0.16.0 produced `0.10.1`/21, one planned tag and exactly two workspace version changes in the lockfile. A second run from identical inputs produced byte-identical outputs. The root configuration with only the note guide returned an empty plan.
- The pinned Action entry point, `publish-script` merge routing and tag push controls match the upstream `v0.5.0` sources. Real token permissions and event delivery remain external checks.

- Six `node --test scripts/release.test.mjs` tests passed. Git-backed metadata checks used the current repository's HEAD and isolated version files. No test created a version tag. Fixtures verified all three bumps, a combined release, repeatability, empty plans, both lock entries, malformed batches, incorrect SHAs, wrong tags, invalid codes and duplicate entries.
- Mocked publication created one release with the selected notes, rejected API failure, a moved tag, a draft, a missing asset and conflicting metadata or bytes, then skipped a matching retry. The publisher cannot push tags or start deployment.
- ShellCheck, actionlint and offline zizmor passed. The actual workflow verification step accepted the local debug APK and refused an invalid APK or mismatched name/code. The PR job receives no signing secrets. Signing and verification precede publication without error overrides. No changes to `deploy.yml`, Compose, version files or signing material.
- [Operations](../../operations.md#release-process) records the first-release review, owner permissions, disposable-repository check, deployment consequences and recovery. The review of `v0.10.0..main` identified two Prisma migrations and prior user-facing work not covered by notes. No placeholder release was created.

## Rollback / Recovery

Before a tag exists, stop the new workflow and inspect the managed PR and remote tags. Restore the previous workflow set together only after confirming it cannot tag an unintended version. Never run both taggers. If a verified merge failed before pushing its tag, investigate, then rerun the original eligible push after approval; manual PR refresh does not publish.

After a tag exists, check its commit, GitHub Release, APK and deployment independently. Retry only the failed path for that tag. Do not move tags, overwrite assets, decrement `appVersionCode`, or redeploy to repair a missing APK. Pause on a conflict and correct a published defect in a new version. Production recovery follows `docs/operations.md` and requires separate approval.

## Completion Checklist

- [x] In isolated fixtures, confirm no notes produce no release. From `0.10.0`/`20`, a patch produces `0.10.1`/`21`; patch plus minor produces `0.11.0`/`21` with both entries; major produces `1.0.0`/`21`. Each case has one tag, one changelog entry for the version, and matching Gradle, npm and lockfile values. Replay from the same parent produces the same tree.
- [x] Exercise negative cases: mismatched version, stale lockfile, wrong tag or SHA, duplicate changelog entry, non-release push and already-published tag. Check that none can create a new release or overwrite an existing asset. Simulate partial failure and verify a retry does not increment the code or repeat deployment.
- [x] Run workflow lint, shell checks and repository workflow checks. Confirm no signing credentials are available to Release PR generation, failed signing prevents GitHub publication, and the production workflow diff is empty. Record local checks separately from hosted evidence.
- [x] Check the documented commands against the pinned tools and prepare the first-release review checklist, including the `v0.10.0..main` changes and the deployment consequence of merging.

## External Handoff

- **Repository owner** — Before activation, confirm branch rules for `changenote-release/main`, required CI before merge, GitHub Actions PR settings, and repository-scoped Contents and Pull requests write access. Verify whether the existing `PAT_TOKEN` is suitable; do not assume its scope. The default `GITHUB_TOKEN` cannot be relied on for the downstream push workflows. Do not share secrets in chat.
- **Maintainer** — With separate authorization, exercise the event chain in a disposable repository with non-production signing material and a stub deploy. Confirm PR updates, a single tag, signed APK, release body, one deploy event and safe retry. Local fixtures cannot establish hosted event delivery or signing readiness.
- **Release owner** — Before the first real merge, confirm the unreleased notes, bump, exact commit, signing setup and production readiness. Approve publication and deployment together under the retained tag trigger. Do not merge a second Release PR until both paths finish. This plan authorizes no push, tag, release or deployment.
