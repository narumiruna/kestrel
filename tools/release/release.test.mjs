import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { createHash } from "node:crypto";
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import test from "node:test";
import { gunzipSync } from "node:zlib";

const layout = resolve("tools/release/resolve-release-layout.sh");
const metadata = resolve("tools/release/resolve-release-metadata.sh");
const publisher = resolve("tools/release/publish-release.sh");
const read = (path) => readFileSync(path, "utf8");
const json = (path) => JSON.parse(read(path));
const writeJson = (path, data) => writeFileSync(path, JSON.stringify(data, null, 2) + "\n");

function directory(t) {
  const dir = mkdtempSync(join(tmpdir(), "kestrel-release-"));
  t.after(() => rmSync(dir, { recursive: true, force: true }));
  return dir;
}

function run(cwd, command, args, env = {}) {
  return execFileSync(command, args, {
    cwd,
    encoding: "utf8",
    stdio: "pipe",
    env: { ...process.env, GITHUB_OUTPUT: "", ...env },
  });
}

// Keep the test baseline stable across releases, but exercise the real workspace dependency graph.
function fixture(t) {
  const dir = directory(t);
  mkdirSync(join(dir, ".changenote"));
  for (const path of [".changenote/config.json", ".changenote/README.md", "package.json"]) {
    writeFileSync(join(dir, path), read(path));
  }
  const properties = read("gradle.properties")
    .replace(/^appVersionName=.*$/m, "appVersionName=0.10.0")
    .replace(/^appVersionCode=.*$/m, "appVersionCode=20");
  writeFileSync(join(dir, "gradle.properties"), properties);
  const lock = json("package-lock.json");
  for (const workspace of ["apps/backend", "apps/web"]) {
    mkdirSync(join(dir, workspace), { recursive: true });
    const path = workspace + "/package.json";
    writeJson(join(dir, path), { ...json(path), version: "0.10.0" });
    lock.packages[workspace].version = "0.10.0";
  }
  writeJson(join(dir, "package-lock.json"), lock);
  return dir;
}

const cli = (dir, ...args) => run(dir, "uvx", ["changenote@0.16.0", ...args]);

test("adoption and ordinary pushes without notes have no release", (t) => {
  const dir = fixture(t);
  assert.deepEqual(JSON.parse(cli(dir, "status")), []);
  assert.deepEqual(JSON.parse(cli(dir, "version")), []);
  assert.match(run(dir, metadata, ["--current"]), /version_name=0\.10\.0 version_code=20/);
  assert.throws(() => read(join(dir, "CHANGELOG.md")), { code: "ENOENT" });
});

for (const [bumps, expected] of [
  [["patch"], "0.10.1"],
  [["patch", "minor"], "0.11.0"],
  [["major"], "1.0.0"],
]) {
  test(`${bumps.join(" + ")}: one reproducible Kestrel release`, (t) => {
    function generate() {
      const dir = fixture(t);
      const lock = json(join(dir, "package-lock.json"));
      for (const bump of bumps) {
        writeFileSync(
          join(dir, ".changenote", bump + ".md"),
          `---\nkestrel: ${bump}\n---\n\nTest ${bump}.\n`,
        );
      }
      const plan = JSON.parse(cli(dir, "status"));
      assert.equal(plan.length, 1);
      assert.equal(plan[0].package, "kestrel");
      assert.equal(plan[0].tag, "v" + expected);
      // Start at the fixture version, even after newer releases land.
      const history = read("CHANGELOG.md");
      const start = history.lastIndexOf(`## ${plan[0].old_version}\n`);
      assert.notEqual(start, -1, "missing changelog baseline");
      const baseline = history.slice(start);
      const changelog = join(dir, "CHANGELOG.md");
      writeFileSync(changelog, baseline);
      assert.deepEqual(JSON.parse(cli(dir, "version")), plan);
      assert.deepEqual(JSON.parse(cli(dir, "status")), []);
      assert.match(run(dir, metadata, ["v" + expected]), /version_code=21/);
      for (const w of ["apps/backend", "apps/web"]) lock.packages[w].version = expected;
      assert.deepEqual(json(join(dir, "package-lock.json")), lock);
      const args = ["release-notes", "--package", "kestrel", "--version", expected];
      const notes = cli(dir, ...args);
      for (const bump of bumps) assert.ok(notes.includes(`Test ${bump}.`));
      assert.equal(read(changelog), `## ${expected}\n\n${notes}\n${baseline.trimEnd()}\n`);
      const files = [
        "gradle.properties",
        "apps/backend/package.json",
        "apps/web/package.json",
        "package-lock.json",
        "CHANGELOG.md",
      ];
      const outputs = files.map((file) => read(join(dir, file)));
      writeFileSync(changelog, `\n## ${expected}\nDuplicate\n`, { flag: "a" });
      assert.throws(() => cli(dir, ...args));
      return outputs;
    }
    assert.deepEqual(generate(), generate());
  });
}

test("pre-tag checks reject drift, invalid codes and unexpected release identities", (t) => {
  const dir = fixture(t);
  const head = run(".", "git", ["rev-parse", "HEAD"]).trim();
  const gitDir = run(".", "git", ["rev-parse", "--absolute-git-dir"]).trim();
  const release = { package: "kestrel", tag: "v0.10.0", version: "0.10.0" };
  const validate = (batch, sha = head) =>
    run(dir, metadata, ["--changenote"], {
      GIT_DIR: gitDir,
      CHANGENOTE_RELEASE_COMMIT: sha,
      CHANGENOTE_RELEASES: JSON.stringify(batch),
    });
  validate([release]);
  assert.throws(() => validate([release], "0".repeat(40)));
  for (const batch of [
    [],
    [release, release],
    [{ ...release, package: "web" }],
    [{ ...release, tag: "v0.10.1" }],
    [{ ...release, version: "0.10.1" }],
  ]) {
    assert.throws(() => validate(batch));
  }
  assert.throws(() => run(dir, metadata, ["v0.9.0"]));
  const lockPath = join(dir, "package-lock.json");
  for (const workspace of ["apps/backend", "apps/web"]) {
    const manifest = join(dir, workspace, "package.json");
    const original = read(manifest);
    writeJson(manifest, { ...json(manifest), version: "0.9.0" });
    assert.throws(() => validate([release]), /package\.json must match/);
    writeFileSync(manifest, original);

    const lock = json(lockPath);
    lock.packages[workspace].version = "0.9.0";
    writeJson(lockPath, lock);
    assert.throws(() => validate([release]), /package-lock\.json must match/);
    lock.packages[workspace].version = release.version;
    writeJson(lockPath, lock);
  }
  const gradle = join(dir, "gradle.properties");
  const properties = read(gradle);
  for (const code of ["0", "-1", "1.5", "2147483648"]) {
    writeFileSync(gradle, properties.replace("appVersionCode=20", "appVersionCode=" + code));
    assert.throws(() => validate([release]), /Invalid appVersionCode/);
  }
});

function taggedLayout(t, paths) {
  const dir = directory(t);
  writeFileSync(join(dir, "git"), `#!/usr/bin/env bash
set -eu
[[ "$1 $2 $3 $4 $5" == 'ls-tree -r --name-only HEAD --' ]]
shift 5
for file in "$@"; do
  if grep -Fxq "$file" tracked; then echo "$file"; fi
done
`, { mode: 0o755 });
  writeFileSync(join(dir, "tracked"), paths.join("\n") + "\n");
  return run(dir, "bash", [layout], { PATH: dir + ":" + process.env.PATH });
}

for (const [android, scripts] of [
  ["app", "scripts"],
  ["apps/android", "scripts"],
  ["apps/android", "tools/release"],
]) {
  test(`retry selects ${android} and ${scripts} from the tagged sources`, (t) => {
    const paths = [
      android + "/build.gradle.kts",
      scripts + "/resolve-release-metadata.sh",
      scripts + "/publish-release.sh",
    ];
    assert.equal(taggedLayout(t, paths), `android=${android}\nscripts=${scripts}\n`);
    const { retain, mapping, text } = mappingFixture(t, "R8", android);
    writeFileSync(mapping, text);
    retain({ GITHUB_EVENT_NAME: "workflow_dispatch" });
  });
}

test("missing, mixed and ambiguous tagged layouts stop the release", (t) => {
  const old = "app/build.gradle.kts";
  const current = "apps/android/build.gradle.kts";
  const meta = "scripts/resolve-release-metadata.sh";
  const publish = "scripts/publish-release.sh";
  assert.throws(() => taggedLayout(t, [current, meta]), /Missing or ambiguous/);
  assert.throws(() => taggedLayout(t, [current, meta, publish, "tools/release/publish-release.sh"]), /Missing or ambiguous/);
  assert.throws(() => taggedLayout(t, [old, current, meta, publish]), /Missing or ambiguous/);
  assert.throws(() => taggedLayout(t, [current, meta, "tools/release/publish-release.sh"]), /Inconsistent/);
  assert.throws(() => taggedLayout(t, [
    old, "tools/release/resolve-release-metadata.sh", "tools/release/publish-release.sh",
  ]), /Inconsistent/);
});

test("the release job verifies private retention before either public upload", () => {
  const workflow = read(".github/workflows/release.yml");
  const verify = workflow.indexOf('"$apksigner" verify');
  const retain = workflow.indexOf('git show "$GITHUB_WORKFLOW_SHA:tools/release/retain-release-mapping.sh"');
  const upload = workflow.indexOf("uses: actions/upload-artifact@");
  const publish = workflow.indexOf('bash "$RELEASE_SCRIPTS/publish-release.sh"');
  assert.ok(workflow.includes('git show "$GITHUB_WORKFLOW_SHA:tools/release/resolve-release-layout.sh"'));
  assert.ok(workflow.includes('"$RELEASE_SCRIPTS/resolve-release-metadata.sh" "$RELEASE_TAG"'));
  assert.equal(workflow.split('ANDROID_MODULE: ${{ steps.layout.outputs.android }}').length - 1, 2);
  assert.equal(workflow.split('RELEASE_SCRIPTS: ${{ steps.layout.outputs.scripts }}').length - 1, 2);
  assert.ok(workflow.includes('apk="$ANDROID_MODULE/build/outputs/apk/release/app-release.apk"'));
  assert.ok(workflow.includes('cp "$apk" "$(dirname "$apk")/$APK_NAME"'));
  assert.ok(workflow.includes('path: "${{ steps.layout.outputs.android }}/build/outputs/apk/release/${{ steps.meta.outputs.apk_name }}"'));
  assert.ok(verify > 0 && verify < retain && retain < upload && upload < publish);
  assert.match(workflow.slice(retain, upload), /bash "\$RUNNER_TEMP\/retain-release-mapping.sh"/);
  assert.doesNotMatch(workflow.slice(verify, publish), /continue-on-error|if: always\(\)/);
  assert.equal(workflow.match(/secrets\.ANDROID_MAPPING_TOKEN/g)?.length, 1);
});

function mappingFixture(t, compiler = "R8", android = "apps/android") {
  const dir = directory(t);
  const apk = "kestrel-0.10.1-release.apk";
  const folder = join(dir, android, "build/outputs/apk/release");
  const maps = join(dir, android, "build/outputs/mapping/release");
  const mapping = join(maps, "mapping.txt");
  mkdirSync(folder, { recursive: true });
  mkdirSync(maps, { recursive: true });
  const id = "a".repeat(64);
  const marker = compiler === "R8" ? { "pg-map-id": id } : { backend: "dex" };
  writeFileSync(join(dir, "classes.dex"), `dex\0~~${compiler}${JSON.stringify(marker)}\0`);
  run(dir, "zip", ["-q", join(folder, apk), "classes.dex"]);
  const sha = (bytes) => createHash("sha256").update(bytes).digest("hex");
  const body = "example.Secret -> a:\n";
  const text = `# pg_map_id: ${id}\n# pg_map_hash: SHA-256 ${sha(body)}\n${body}`;
  const head = run(".", "git", ["rev-parse", "HEAD"]).trim();
  const gitDir = run(".", "git", ["rev-parse", "--absolute-git-dir"]).trim();
  const digest = sha(readFileSync(join(folder, apk)));
  writeFileSync(
    join(dir, "gh"),
    `#!/usr/bin/env bash
set -eu
[[ $GH_TOKEN == fake && $GH_REPO == owner/vault ]]
case "$1 $2" in
  'api repos/owner/vault')
    printf '%s' "$META" | jq -r "$4" ;;
  'release upload')
    [[ $3 == android-r8 && $# == 4 && $FAIL != upload ]]
    cp "$4" "$(basename "$4")" ;;
  'release download')
    [[ $3 == android-r8 && $4 == --pattern && $6 == --output && $7 == - && $FAIL != download ]]
    if [[ $FAIL == corrupt ]]; then printf bad; else cat "$5"; fi ;;
  *) exit 1 ;;
esac
`,
    { mode: 0o755 },
  );
  const retain = (env = {}) =>
    run(dir, "bash", [resolve("tools/release/retain-release-mapping.sh")], {
      PATH: dir + ":" + process.env.PATH,
      GIT_DIR: gitDir,
      RUNNER_TEMP: dir,
      GITHUB_EVENT_NAME: "push",
      GITHUB_REPOSITORY_OWNER: "owner",
      GITHUB_RUN_ID: "42",
      GITHUB_RUN_ATTEMPT: "1",
      GH_TOKEN: "fake",
      ANDROID_MODULE: android,
      ANDROID_MAPPING_REPOSITORY: "vault",
      META: JSON.stringify({ full_name: "owner/vault", visibility: "private", fork: false }),
      FAIL: "",
      APK_NAME: apk,
      RELEASE_TAG: "v0.10.1",
      VERSION_CODE: "21",
      ...env,
    });
  const asset = (attempt) => join(dir, `v0.10.1-21-${head}-${digest}-42-${attempt}.txt.gz`);
  return { retain, mapping, text, asset };
}

test("tag and retry retain the exact mapping under distinct APK-bound names", (t) => {
  const { retain, mapping, text, asset } = mappingFixture(t);
  writeFileSync(mapping, text);
  assert.doesNotMatch(retain(), /example\.Secret/);
  retain({ GITHUB_EVENT_NAME: "workflow_dispatch", GITHUB_RUN_ATTEMPT: "2" });
  for (const n of [1, 2]) assert.equal(gunzipSync(readFileSync(asset(n))).toString(), text);
});

test("reject missing, stale or damaged mappings and unsafe destinations before upload", (t) => {
  const { retain, mapping, text, asset } = mappingFixture(t);
  assert.throws(() => retain(), /Missing R8 marker or mapping/);
  for (const [data, error] of [
    ["", /Missing R8 marker or mapping/],
    [text.replace("a".repeat(64), "b".repeat(64)), /map ID does not match/],
    [text + "changed", /Invalid mapping content hash/],
  ]) {
    writeFileSync(mapping, data);
    assert.throws(() => retain(), error);
  }
  writeFileSync(mapping, text);
  assert.throws(() => retain({ GH_TOKEN: "" }), /Missing ANDROID_MAPPING_TOKEN/);
  assert.throws(() => retain({ ANDROID_MAPPING_REPOSITORY: "other/vault" }), /repository name/);
  for (const [full_name, visibility, fork] of [
    ["owner/vault", "public", false],
    ["other/vault", "private", false],
    ["owner/vault", "private", true],
  ]) {
    assert.throws(
      () => retain({ META: JSON.stringify({ full_name, visibility, fork }) }),
      /Expected a dedicated private mapping repository/,
    );
  }
  assert.throws(() => readFileSync(asset(1)), { code: "ENOENT" });
});

test("an upload error or failed read-back stops the release", (t) => {
  const { retain, mapping, text } = mappingFixture(t);
  writeFileSync(mapping, text);
  for (const FAIL of ["upload", "download", "corrupt"]) assert.throws(() => retain({ FAIL }));
});

test("only a confirmed legacy D8 retry can run without a mapping", (t) => {
  const { retain } = mappingFixture(t, "D8");
  assert.throws(() => retain());
  retain({ GITHUB_EVENT_NAME: "workflow_dispatch", GH_TOKEN: "" });
  const unknown = mappingFixture(t, "unknown");
  assert.throws(() => unknown.retain({ GITHUB_EVENT_NAME: "workflow_dispatch" }));
});

test("publication retries never replace a release or recreate a tag", (t) => {
  const dir = directory(t);
  const tag = "v0.10.1";
  const apk = "kestrel-0.10.1-release.apk";
  const body = "Reviewed release notes";
  const folder = join(dir, "apps/android/build/outputs/apk/release");
  mkdirSync(folder, { recursive: true });
  writeFileSync(join(folder, apk), "signed fixture");
  writeFileSync(join(dir, "release-notes.md"), body + "\n");
  writeFileSync(join(dir, "git"), '#!/bin/sh\n[ "$1" = rev-parse ] && echo tag-id\n', { mode: 0o755 });
  writeFileSync(
    join(dir, "gh"),
    `#!/bin/sh
case "$1 $2" in
  "api repos/"*) echo "$REMOTE_TAG" ;;
  "api --paginate") test -n "$RELEASES" && echo "$RELEASES" ;;
  *) echo "$*" >> writes ;;
esac
`,
    { mode: 0o755 },
  );
  const publish = (releases, remote = "tag-id") =>
    run(dir, "bash", [publisher], {
      PATH: dir + ":" + process.env.PATH,
      RUNNER_TEMP: dir,
      APK_NAME: apk,
      RELEASE_TAG: tag,
      REMOTE_TAG: remote,
      RELEASES: releases === null ? "" : JSON.stringify([releases]),
    });
  const digest = "sha256:" + createHash("sha256").update("signed fixture").digest("hex");
  const asset = { name: apk, state: "uploaded", digest };
  const complete = {
    name: "Kestrel " + tag,
    tag_name: tag,
    draft: false,
    prerelease: false,
    body,
    assets: [asset],
  };
  publish([]);
  const writes = join(dir, "writes");
  const created = read(writes);
  assert.match(created, /^release create v0\.10\.1 .* --verify-tag .* --notes-file .*release-notes\.md\n$/);
  assert.throws(() => publish(null));
  assert.throws(() => publish([], "moved-tag"));
  for (const conflict of [
    { draft: true },
    { assets: [] },
    { body: "edited" },
    { assets: [{ ...asset, digest: "different" }] },
  ]) {
    assert.throws(() => publish([{ ...complete, ...conflict }]));
  }
  publish([complete]);
  assert.equal(read(writes), created);
});
