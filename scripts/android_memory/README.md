# Android memory experiments

Use the [plan](../../docs/plans/android-memory-experiments-plan.md) for the H1–H4 permissions, scenarios, comparisons and rejection rules. These tools do not install, start, stop or drive the app. From the repository root:

```sh
uv run --no-project python -B -m unittest discover -s scripts/android_memory
uv run --no-project python -B scripts/android_memory/fixtures.py
```

`fixtures.items(size)` yields synthetic rows in stable order. Seed 451 sets the latitude offset. Every third row is a route until the quota is reached. Names repeat after 11 rows. Each route crosses the date line and repeats the second point. Array order is waypoint sequence. Use `fixtures.describe(rows)` on both sides. It keeps whole place coordinates as integers and normalizes route speeds and waypoint coordinates to floating point. This preserves the original fixture digests when SQLite or JSON changes the numeric representation. Hash compact JSON with sorted keys and a trailing LF per row. Compare the canonical logical rows after an approved isolated load; never export real rows. The generator does not write to a device or service.

## Passive collection

Use one authorized device, with `adb` on PATH. Confirm the app is running except for a cold start. Use full Git revisions and the SHA-256 of the exact single APK in the build ledger, not a digest inferred from the phone. Example for a 30-second map segment, with shell variables set to those three identifiers:

```sh
uv run --no-project python -B scripts/android_memory/sample.py \
  --base "$base" --candidate "$candidate" --apk "$sha256" --bits 00000 \
  --run-id 1 --seconds 30 --scenario map --size small --cache warm \
  --playback idle --thumbnails off --build debug
```

Use `--size existing` only for an approved run on the same unchanged library. It labels the measurement, not the number of items. The sampler does not read the library. Never pair this group with a fixture or a different library. For the F0 comparisons, use the full F0 commit as `--base` and the five digits from the F0 table as `--bits`. Do not mix the original baseline with F0.

Save stdout outside the repository. Each JSON object contains a summary and a series. Times are ms relative to the start of collection except the Unix timestamp (seconds). Memory is MiB; GPU bytes and Android KiB are converted separately. Do not add counters. `null` means unavailable. `valid` describes the sampled counters only, not scenario timing, visual acceptance or an adoption decision. Retain invalid runs and repeat them. An absent GPU row is not evidence of zero GPU usage.

Each segment lasts at most 120 seconds. Align the start externally with the action under test; check elapsed times against that action. For `cold`, the sampler rejects a running app. When prompted, start the app manually within 15 seconds on the authorized device. Time zero is first PID detection, not a frame or a measure of startup latency. Record cold/return at 5 and 30 seconds and background at 10 and 90 seconds. All segments include PSS checkpoints at both ends. Map, scroll and tab segments also measure PSS every five seconds. A peak is the largest **sampled** value. Use the same segmentation for all variants. Supply `--startup-ms` and `--p95-ms` only from separately timed matching runs with verified native Surface coverage. Keep traces private. Verify any reported exit against the interval in Android exit history before attributing it to this experiment.

If the renderer has no GPU row at startup, keep the incomplete cold segment. To measure the visible map separately, check that the map has rendered at the same camera position before starting a new 30-second `map` segment. Verify that the map is still visible after collection. Do not report this as a cold-start GPU peak.

## Native map presentation intervals

If Perfetto FrameTimeline does not identify actual buffer frames for the map, inspect one newly created Kestrel `SurfaceView` on Android 15. Use only an approved device. Verify the APK, PID and camera before and after the run. Warm up once. Switch to Favorites for about one second, return to Map, wait 3.5 seconds and run:

```sh
uv run --no-project python -B scripts/android_memory/frames.py
```

The command only reads SurfaceFlinger. It selects the map's BLAST layer, not the activity, and subtracts consecutive actual presentation timestamps in that layer. If it cannot identify a unique stable layer or the ring may be incomplete, repeat the segment. Never clear the device's latency history. Check that the surface ID changes on each return. Keep five separate `intervals_ms` lists per build and run. From the `scripts/android_memory` directory, call `frames.p95(lists)` in Python to calculate the nearest-rank p95 over those intervals. Do not form intervals between surfaces, discard long gaps or average the five percentiles.

Record the interval count and maximum as well. A map can stop drawing when its content is unchanged. These intervals do not measure time to the first frame, GPU render duration, or panning performance. Do not use them for `sample.py --p95-ms`.

## Paired results

Use different numeric run IDs for all runs. Match one device and scenario manually, alternate acquisition order, then list each pair in **baseline, candidate** order. Do not discard failures. Use matched valid reruns for estimates and report every excluded run separately.

```sh
uv run --no-project python -B scripts/android_memory/paired.py pss_peak \
  --pair a1.json b1.json --pair a2.json b2.json --pair a3.json b3.json
```

Gains are baseline minus candidate in MiB or ms. The percentage uses the median paired gain divided by the median baseline. Append two more pairs if `repeat_to_five` is true. A threshold result alone is **not** approval: verify ordering, condition logs, missing metrics, regressions and all visual and functional gates in the plan.
