"""Compare one manually matched set of three or five A/B pairs. Not a rollout decision."""
import argparse
import json
import math
from pathlib import Path
from statistics import median

METRICS = ("pss_peak", "gpu_peak", "background_pss", "startup_ms", "p95_ms")
CONDITIONS = ("base", "model", "os", "abi", "build", "scenario", "seconds", "size",
              "cache", "playback", "thumbnails")


def compare(pairs, metric):
    if len(pairs) not in (3, 5):
        raise ValueError("expected three or five pairs")
    baseline = pairs[0][0]
    versions = ("bits", "candidate", "apk")
    if baseline["bits"] == pairs[0][1]["bits"]:
        raise ValueError("identical experiment IDs")
    used = set()
    values = []
    for pair in pairs:
        row = []
        for i, run in enumerate(pair):
            if (not run["valid"] or run["exit_reason"] or run["run_id"] in used
                    or any(run[k] != baseline[k] for k in CONDITIONS)
                    or any(run[k] != pairs[0][i][k] for k in versions)):
                raise ValueError("invalid, reused or mismatched observation")
            used.add(run["run_id"])
            value = run[metric]
            if value is None or not math.isfinite(value) or value < 0 or (not i and not value):
                raise ValueError("metric unavailable")
            row.append(value)
        values.append(row)
    left, right = zip(*values)
    center = median(left)
    mad = median(abs(x - center) for x in left)
    gains = [a - b for a, b in values]
    matches = sum(x > 0 for x in gains)
    gain = median(gains)
    return dict(metric=metric, base_median=center, candidate_median=median(right),
                base_range=[min(left), max(left)], candidate_range=[min(right), max(right)],
                paired_gains=gains, median_gain=gain, median_gain_pct=100 * gain / center,
                base_mad=mad, improved_pairs=matches, pairs=len(pairs),
                meets_effect_threshold=(gain >= center * 0.05 and gain > 2 * mad
                                        and matches >= len(pairs) - 1),
                repeat_to_five=len(pairs) == 3 and (abs(gain) <= 2 * mad or 0 < matches < 3))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("metric", choices=METRICS)
    parser.add_argument("--pair", type=Path, nargs=2, action="append", required=True,
                        metavar=("BASE", "CANDIDATE"))
    args = parser.parse_args()
    try:
        pairs = [[json.loads(path.read_text())["summary"] for path in pair] for pair in args.pair]
        print(json.dumps(compare(pairs, args.metric)))
    except (OSError, KeyError, ValueError, TypeError):
        parser.error("provide three or five valid, distinct, matched pairs with the requested metric")


if __name__ == "__main__":
    main()
