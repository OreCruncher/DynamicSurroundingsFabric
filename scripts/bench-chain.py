#!/usr/bin/env python3
# SPDX-License-Identifier: MIT
# Copyright (c) 2023-2026 OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsFabric

"""
Runs bench scenarios (scripts/bench/README.md) one after another, unattended: a chain, as BENCHMARKS.md's baselines
are made. The display's sleep timeout is turned off for the chain and put back after, even when it fails or is
stopped; each scenario's Gradle output goes to build/bench-chain/<time>/<scenario>.log, and a scenario that didn't
finish (its manifest says so, or the task failed) is run once more at the end. A summary is printed and written beside
the logs (summary.txt).

    python scripts/bench-chain.py                                  every measuring scenario, NeoForge
    python scripts/bench-chain.py --platform fabric
    python scripts/bench-chain.py --only aurora clouds             these only
    python scripts/bench-chain.py --skip gpu-drops-wide            all but these
    python scripts/bench-chain.py --list                           only list what would run
    python scripts/bench-chain.py --gradle-arg=-PgraphicsBackend=vulkan      added to every scenario's run (repeatable)

Left out unless named with --only (SKIPPED gives why): the scenarios that need a sound device (run those first, by
hand, while someone is there to check the sound started), those for listening to or looking at, and the ones not
run as a bench. Run from a clean tree, the machine otherwise idle, and note the commit (printed at the start).
"""

import argparse
import json
import re
import subprocess
import sys
import time
from datetime import datetime
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
BENCH = ROOT / "scripts" / "bench"

SKIPPED = {
    "sound": "needs a sound device",
    "sound-rain": "needs a sound device",
    "rain-surfaces": "for listening to",
    "record-ducking": "for listening to",
    "steam": "for looking at",
    "waterfall-mist": "for looking at",
    "storm-sky": "for looking at",
    "compat": "a visual pass for modpacks",
    "item-dump": "for item-mod-survey.py",
    "gc": "for comparing collectors, run as its comment says",
}

# Longest a scenario may take before its game is stopped (the bench's steps have their own limits; this is for a
# game that hangs outright). The longest on 26.3 took about 15 minutes.
# Gradle arguments a scenario needs beyond the platform's run (its header comment says why)
EXTRA_ARGS = {
    "seasons": ["-Pseasons=none"],
    "seasons-mesh": ["-Pseasons=none"],
    "seasons-far": ["-Pseasons=none"],
    # As clientLeakCheck runs it: Serene Seasons keeps the integrated server's levels after leaving (a static map of
    # its SeasonHandler's), which the check failed on, though nothing of ours held them
    "leak-check": ["-Pseasons=none"],
}

SCENARIO_TIMEOUT = 60 * 60
# The display timeouts a chain found, kept until it puts them back: a chain killed before then (its task stopped) leaves
# them here, and the next chain restores them first rather than taking "off" for the user's setting
SAVED_TIMEOUTS = ROOT / "build" / "bench-chain" / "display-timeouts.json"


def powershell(command):
    return subprocess.run(["powershell", "-NoProfile", "-Command", command], capture_output=True, text=True).stdout


def display_timeouts():
    """The current scheme's display timeouts, AC and DC, in seconds; empty if powercfg's answer can't be read (it is
    in the system's language)"""
    out = powershell("powercfg /query SCHEME_CURRENT SUB_VIDEO VIDEOIDLE")
    values = re.findall(r"Current (AC|DC) Power Setting Index: 0x([0-9a-fA-F]+)", out)
    return {kind: int(value, 16) for kind, value in values}


def set_display_timeouts(ac_minutes, dc_minutes):
    powershell(f"powercfg /change monitor-timeout-ac {ac_minutes}; powercfg /change monitor-timeout-dc {dc_minutes}")


def stop_game(platform, since):
    """Stops a game JVM of this platform started since the scenario did (never one the user started earlier)"""
    match = r"\\neoforge\\\.gradle\\architectury" if platform == "neoforge" else r"KnotClient|devlaunchinjector|net.fabricmc.loader.impl.launch"
    powershell(
        "Get-CimInstance Win32_Process -Filter \"Name='java.exe' or Name='javaw.exe'\" | "
        f"Where-Object {{ $_.CommandLine -match '{match}' -and $_.CreationDate -ge (Get-Date '{since.isoformat()}') }} | "
        "ForEach-Object { Stop-Process -Id $_.ProcessId -Force }")


def latest_results(platform):
    latest = ROOT / platform / "run-bench" / "bench-results" / "latest.txt"
    if not latest.is_file():
        return None
    return Path(latest.read_text(encoding="utf-8").strip()).resolve()


def run_scenario(platform, task, name, log_folder, gradle_args=()):
    started = datetime.now()
    before = latest_results(platform)
    log = log_folder / f"{name}.log"
    gradlew = str(ROOT / ("gradlew.bat" if sys.platform == "win32" else "gradlew"))
    command = [gradlew, f":{platform}:{task}", f"-Pscenario=scripts/bench/{name}.json", *EXTRA_ARGS.get(name, []), *gradle_args]
    with open(log, "w", encoding="utf-8", errors="replace") as out:
        try:
            code = subprocess.run(command, cwd=ROOT, stdout=out, stderr=subprocess.STDOUT, timeout=SCENARIO_TIMEOUT).returncode
        except subprocess.TimeoutExpired:
            stop_game(platform, started)
            code = "timed out"
    minutes = (datetime.now() - started).total_seconds() / 60
    results = latest_results(platform)
    finished = False
    if results is not None and results != before and results.name.startswith(name + "-"):
        try:
            finished = json.loads((results / "manifest.json").read_text(encoding="utf-8")).get("finished") is True
        except (OSError, ValueError):
            pass
    else:
        results = None
    return {"name": name, "code": code, "finished": finished, "results": results, "minutes": minutes, "log": log}


def describe(r):
    state = "finished" if r["finished"] else f"NOT FINISHED (exit {r['code']})"
    where = r["results"].name if r["results"] else "no results folder"
    return f"{r['name']:<20} {state:<28} {r['minutes']:5.1f} min  {where}"


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--platform", choices=["neoforge", "fabric"], default="neoforge")
    parser.add_argument("--task", default="runClientBench", help="runClientBench (default) or runClientBenchPotatoCpu")
    parser.add_argument("--only", nargs="+", metavar="SCENARIO")
    parser.add_argument("--skip", nargs="+", default=[], metavar="SCENARIO")
    parser.add_argument("--no-retry", action="store_true", help="don't run unfinished scenarios again")
    parser.add_argument("--list", action="store_true")
    parser.add_argument("--gradle-arg", dest="gradle_args", action="append", default=[], metavar="ARG",
                        help="added to every scenario's Gradle run, as --gradle-arg=-PgraphicsBackend=vulkan (repeatable)")
    args = parser.parse_args()

    every = sorted(p.stem for p in BENCH.glob("*.json"))
    if args.only:
        unknown = [n for n in args.only if n not in every]
        if unknown:
            sys.exit(f"No such scenario: {', '.join(unknown)}")
        chain = list(args.only)
    else:
        chain = [n for n in every if n not in SKIPPED and n not in args.skip]
    if not chain:
        sys.exit("Nothing to run")

    commit = subprocess.run(["git", "rev-parse", "--short", "HEAD"], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    dirty = subprocess.run(["git", "status", "--porcelain"], cwd=ROOT, capture_output=True, text=True).stdout.strip()
    print(f"{len(chain)} scenarios on {args.platform} ({' '.join([args.task, *args.gradle_args])}), commit {commit}{' with uncommitted changes' if dirty else ', clean tree'}")
    for name in chain:
        print(f"  {name}")
    if not args.only:
        print("Left out: " + ", ".join(f"{n} ({why})" for n, why in SKIPPED.items() if n in every))
    if args.list:
        return

    log_folder = ROOT / "build" / "bench-chain" / datetime.now().strftime("%Y%m%d-%H%M%S")
    log_folder.mkdir(parents=True, exist_ok=True)
    if SAVED_TIMEOUTS.exists():
        saved = json.loads(SAVED_TIMEOUTS.read_text(encoding="utf-8"))
        print(f"A chain was stopped before putting the display timeouts back: restoring AC {saved['AC'] // 60} min, "
              f"DC {saved['DC'] // 60} min", flush=True)
        set_display_timeouts(saved["AC"] // 60, saved["DC"] // 60)
        SAVED_TIMEOUTS.unlink()
    timeouts = display_timeouts()
    # Turned off only when they can be put back: restoring a guess would leave the user's setting lost
    keep_display_on = "AC" in timeouts and "DC" in timeouts
    if not keep_display_on:
        print("Couldn't read the display timeouts from powercfg, so they are left alone: turn the display timeout off "
              "by hand, or a sleeping display may slow the runs", flush=True)
    results = []
    chain_started = time.time()
    try:
        if keep_display_on:
            SAVED_TIMEOUTS.write_text(json.dumps(timeouts), encoding="utf-8")
            set_display_timeouts(0, 0)
        for i, name in enumerate(chain, 1):
            print(f"[{i}/{len(chain)}] {name} ...", flush=True)
            r = run_scenario(args.platform, args.task, name, log_folder, args.gradle_args)
            results.append(r)
            print("    " + describe(r), flush=True)
        if not args.no_retry:
            for r in [r for r in results if not r["finished"]]:
                print(f"[again] {r['name']} ...", flush=True)
                (log_folder / "again").mkdir(exist_ok=True)
                again = run_scenario(args.platform, args.task, r["name"], log_folder / "again", args.gradle_args)
                again["again"] = True
                results.append(again)
                print("    " + describe(again), flush=True)
    finally:
        # Back to what it was, in whole minutes as powercfg sets it
        if keep_display_on:
            set_display_timeouts(timeouts["AC"] // 60, timeouts["DC"] // 60)
            SAVED_TIMEOUTS.unlink(missing_ok=True)

    hours = (time.time() - chain_started) / 3600
    lines = [f"Chain of {len(chain)} scenarios on {args.platform} ({' '.join([args.task, *args.gradle_args])}), commit {commit}"
             f"{' with uncommitted changes' if dirty else ', clean tree'}, {hours:.1f} hours",
             f"Logs in {log_folder}", ""]
    lines += [("again: " if r.get("again") else "") + describe(r) for r in results]
    final = {}
    for r in results:
        final[r["name"]] = r
    failed = [n for n, r in final.items() if not r["finished"]]
    lines += ["", f"Unfinished: {', '.join(failed)}" if failed else "Every scenario finished"]
    summary = "\n".join(lines)
    (log_folder / "summary.txt").write_text(summary + "\n", encoding="utf-8")
    print()
    print(summary)
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
