"""Inspect a single Kestrel map surface. Never infer render cost from presentation gaps."""
import json
import math
import re
import shlex

import sample


def map_layer(listing):
    name = f"SurfaceView[{sample.PACKAGE}/{sample.PACKAGE}.MainActivity](BLAST)#"
    layers = re.findall(r"(?:^|RequestedLayerState\{)(" + re.escape(name) + r"\d+)(?=\s|\}|$)",
                        listing or "", re.M)
    if len(layers) != 1:
        raise ValueError("expected one native map surface")
    return layers[0]


def intervals(data):
    """Return consecutive actual presentation gaps, in ms, from one latency ring."""
    lines = (data or "").splitlines()
    if not lines or not lines[0].strip().isdigit() or int(lines[0]) <= 0:
        raise ValueError("missing refresh period")
    times = []
    for line in lines[1:]:
        if not line.strip():
            continue
        desired, actual, ready = map(int, line.split())
        if not (desired or actual or ready):
            continue
        if not 0 < actual < 2**63 - 1 or (times and actual <= times[-1]):
            raise ValueError("pending or unordered frame")
        times.append(actual)
    if not 2 <= len(times) < 127:
        raise ValueError("insufficient samples or possibly wrapped latency ring")
    return [(b - a) / 1_000_000 for a, b in zip(times, times[1:])]


def p95(segments):
    if not segments or not all(segments):
        raise ValueError("missing segment")
    gaps = sorted(gap for segment in segments for gap in segment)
    if not all(math.isfinite(gap) and gap > 0 for gap in gaps):
        raise ValueError("invalid interval")
    return gaps[math.ceil(0.95 * len(gaps)) - 1]


def current_layer():
    return map_layer(sample.shell("dumpsys SurfaceFlinger --list"))


def measure(layer):
    if current_layer() != layer:
        raise ValueError("surface changed before collection")
    gaps = intervals(sample.shell("dumpsys SurfaceFlinger --latency " + shlex.quote(layer)))
    if current_layer() != layer:
        raise ValueError("surface changed during collection")
    return gaps


if __name__ == "__main__":
    try:
        name = current_layer()
        samples = measure(name)
    except ValueError as error:
        raise SystemExit(str(error)) from None
    print(json.dumps(dict(surface_id=int(name.rsplit("#", 1)[1]), intervals_ms=samples,
                          presentation_p95_ms=p95([samples]))))
