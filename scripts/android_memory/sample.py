"""Sample an already running, single-APK Kestrel installation. Never drive the UI."""
import argparse
import json
import math
import re
import subprocess
import time

PACKAGE = "dev.narumi.kestrel"
CHECKPOINTS = {"cold": (5, 30), "background": (10, 90), "return": (5, 30)}
EXIT = {3: "LOW_MEMORY", 4: "CRASH", 5: "CRASH_NATIVE", 6: "ANR", 16: "PACKAGE_UPDATED"}


def shell(command):
    try:
        result = subprocess.run(["adb", "shell", command], capture_output=True,
                                text=True, errors="replace", timeout=3, check=True)
        return result.stdout.strip()
    except (OSError, subprocess.SubprocessError):
        return None


def number(pattern, data, divisor=1):
    match = re.search(pattern, data or "", re.M)
    return int(match[1]) / divisor if match else None


def heaps(data):
    labels = {"pss": "TOTAL PSS", "swap_pss": "TOTAL SWAP PSS", "code": "Code",
              "java": "Java Heap", "native": "Native Heap"}
    return {name: number(label + r":\s*(\d+)", data, 1024) for name, label in labels.items()}


def counters(pid, data):
    return dict(rss=number(r"^rss +(\d+)", data, 1024),
                gpu=number(rf"^\s*Proc +{pid} +total: *(\d+)", data, 1024**2),
                snapshots=number(r"^threads +(\d+)", data),
                available=number(r"^MemAvailable:\s*(\d+)", data, 1024),
                thermal=number(r"Thermal Status: *(\d+)", data))


def process_error(pid, observed):
    if observed is None:
        return "pid_unavailable"
    if not observed:
        return "process_gone"
    if observed != pid:
        return "pid_changed"
    return None


def exit_reason(pid, data):
    for record in (data or "").split("ApplicationExitInfo #")[1:]:
        if re.search(rf"\bpid={pid}\b", record):
            return EXIT.get(number(r"\breason=(\d+)", record), "OTHER")
    return None


def installed():
    path = shell(f"pm path {PACKAGE}") or ""
    match = re.fullmatch(r"package:(/data/app/[-\w./=~]+/base.apk)", path)
    if match:
        digest = shell(f"sha256sum {match[1]}")
        if digest:
            return digest.split()[0]
    return None


def collect(pid, seconds, scenario):
    checks = {0, seconds, *CHECKPOINTS.get(scenario, ())}
    series = []
    start = time.monotonic()
    for tick in range(seconds + 1):
        time.sleep(max(0, start + tick - time.monotonic()))
        before = time.monotonic()
        if before - start >= seconds + 1:
            break
        if before - start >= tick + 1:
            continue
        data = shell(f"""
            pidof {PACKAGE} || echo missing
            ps -p {pid} -o RSS | awk 'NR==2 {{print "rss", $1}}'
            ps -T -p {pid} -o COMM | awk '/Snapshotter/ {{n++}} END {{if (NR>1) print "threads",n+0}}'
            grep '^MemAvailable:' /proc/meminfo
            dumpsys gpu --gpumem | grep 'Proc {pid} total:'
            dumpsys thermalservice | grep 'Thermal Status:'
            true
        """)
        observed = data.splitlines()[0] if data else None
        error = process_error(pid, "" if observed == "missing" else observed)
        row = dict(tick=tick, elapsed_ms=round((before - start) * 1000), error=error)
        if not error:
            row.update(counters(pid, data))
            if tick in checks:
                row.update(heaps(shell(f"dumpsys meminfo --local {pid}")))
            row["error"] = process_error(pid, shell(f"pidof {PACKAGE} || true"))
        row["cost_ms"] = round((time.monotonic() - before) * 1000)
        series.append(row)
        if row["error"]:
            break
    return series


def summarize(series, seconds, scenario):
    samples = [row for row in series if not row["error"]]
    errors = [row["error"] for row in series if row["error"]]
    if len(samples) != seconds + 1:
        errors.append("incomplete")
    missing = sorted({key for row in samples for key, value in row.items()
                      if key != "error" and value is None})

    def peak(key):
        return max((row[key] for row in samples if row.get(key) is not None), default=None)

    background = next((row.get("pss") for row in samples if row["tick"] == 90), None)
    return dict(samples=len(samples), errors=errors, missing=missing,
                valid=not errors and not missing, pss_peak=peak("pss"), gpu_peak=peak("gpu"),
                background_pss=background if scenario == "background" else None)


def positive(value):
    value = float(value)
    if not math.isfinite(value) or value <= 0:
        raise argparse.ArgumentTypeError("expected positive finite number")
    return value


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ("base", "candidate", "apk", "bits"):
        parser.add_argument("--" + key, required=True)
    parser.add_argument("--run-id", type=int, required=True)
    parser.add_argument("--seconds", type=int, required=True)
    parser.add_argument("--startup-ms", type=positive)
    parser.add_argument("--p95-ms", type=positive)
    parser.add_argument("--thumbnails", choices=("on", "off"), required=True)
    parser.add_argument("--playback", choices=("idle", "fixed", "Once", "Loop", "PingPong"), required=True)
    parser.add_argument("--cache", choices=("warm", "cold", "unknown"), required=True)
    parser.add_argument("--build", choices=("debug", "release"), required=True)
    parser.add_argument("--size", choices=("empty", "small", "large"), required=True)
    parser.add_argument("--scenario", choices=(*CHECKPOINTS, "map", "scroll", "tabs", "picker", "offline"), required=True)
    args = parser.parse_args()
    if not (re.fullmatch("[01]{5}", args.bits) and (args.build != "debug" or args.bits[3] == "0")
            and re.fullmatch("[a-f0-9]{64}", args.apk)
            and all(re.fullmatch("[a-f0-9]{40}", sha) for sha in (args.base, args.candidate))
            and max(CHECKPOINTS.get(args.scenario, (1,))) <= args.seconds <= 120):
        parser.error("invalid version or duration")
    model = shell("getprop ro.product.model")
    pid = shell(f"pidof {PACKAGE} || true")
    report = dict(**vars(args), model=model, timestamp=int(time.time()), exit_reason=None)
    if installed() != args.apk or not re.fullmatch(r"[1-9]\d*", pid or ""):
        series = []
        report["exit_reason"] = "apk_or_pid_unverified"
    else:
        series = collect(pid, args.seconds, args.scenario)
        if series and series[-1]["error"]:
            report["exit_reason"] = exit_reason(pid, shell(f"dumpsys activity exit-info {PACKAGE}"))
    report.update(summarize(series, args.seconds, args.scenario))
    print(json.dumps(dict(summary=report, series=series)))


if __name__ == "__main__":
    main()
