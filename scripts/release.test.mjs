import assert from "node:assert/strict";
import { execFileSync } from "node:child_process";
import { createHash } from "node:crypto";
import { mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from "node:fs";
import { tmpdir } from "node:os";
import { join, resolve } from "node:path";
import test from "node:test";

const metadata = resolve("scripts/resolve-release-metadata.sh");
const publisher = resolve("scripts/publish-release.sh");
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
  for (const workspace of ["backend", "web"]) {
    mkdirSync(join(dir, workspace));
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
      for (const w of ["backend", "web"]) lock.packages[w].version = expected;
      assert.deepEqual(json(join(dir, "package-lock.json")), lock);
      const args = ["release-notes", "--package", "kestrel", "--version", expected];
      const notes = cli(dir, ...args);
      for (const bump of bumps) assert.ok(notes.includes(`Test ${bump}.`));
      assert.equal(read(changelog), `## ${expected}\n\n${notes}\n${baseline.trimEnd()}\n`);
      const files = [
        "gradle.properties",
        "backend/package.json",
        "web/package.json",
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
  for (const workspace of ["backend", "web"]) {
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

test("publication retries never replace a release or recreate a tag", (t) => {
  const dir = directory(t);
  const tag = "v0.10.1";
  const apk = "kestrel-0.10.1-release.apk";
  const body = "Reviewed release notes";
  const folder = join(dir, "app/build/outputs/apk/release");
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
