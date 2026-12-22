#!/usr/bin/env python3
"""Print a Markdown report of apps that have a build newer than the newest target in patches-list.json.

    JAVA_HOME=<jdk 21> scripts/check-updates.py <path to the morphe-helper-cli launcher>

Exits 1 when no source answered for any app, which means the sources block this machine.
"""

import json
import re
import subprocess
import sys
import threading
import time
from concurrent.futures import ThreadPoolExecutor
from pathlib import Path

# Tried in order until one has a newer build. APKMirror comes after these, one app at a time.
FAST_SOURCES = ("apkpure", "aptoide", "uptodown")
# APKMirror answers HTTP 429 after about a dozen apps checked back to back.
APKMIRROR_PAUSE_SECONDS = 30
# Apps that are not published on any of the sources, or only as an old build.
UNLISTED = {"com.dopaminetv", "com.ion.tv", "com.rblive.app"}
# Versions a source lists that are not an update of the app we patch.
IGNORED = {("com.linkedin.android", "6.1.1")}


def load_targets() -> dict[str, dict]:
    """Return the app name, version and build code of each package's newest target."""
    newest: dict[str, dict] = {}
    for patch in json.loads((Path(__file__).parent.parent / "patches-list.json").read_text())["patches"]:
        for app in patch["compatiblePackages"] or []:
            if app["packageName"] in UNLISTED:
                continue
            for target in app["targets"]:
                code = target["versionCodes"]["ARM64_V8A"]
                if code > newest.get(app["packageName"], {"code": -1})["code"]:
                    # An app can carry a second name for its watch build; the first one listed stays.
                    known = newest.get(app["packageName"])
                    newest[app["packageName"]] = {
                        "app": known["app"] if known else app["name"],
                        "version": target["version"],
                        "code": code,
                    }
    return newest


def latest_on(source: str, package: str) -> dict | None:
    """Return the latest build of a package on one source, or None when the source has no usable answer."""
    process = subprocess.Popen(
        [sys.argv[1], package, "-s", source, "--url-only", "--json"],
        stdout=subprocess.PIPE,
        stderr=subprocess.DEVNULL,
        text=True,
    )
    timer = threading.Timer(90, process.kill)
    timer.start()
    # The CLI prints its answer, then idles for a minute on open connections, so stop it after the line.
    line = process.stdout.readline()  # ty:ignore[missing-union-attribute]  # stdout is a pipe
    timer.cancel()
    process.kill()
    process.wait()
    found = json.loads(line or '{"ok": false}')
    if not found["ok"] or (package, found.get("versionName")) in IGNORED:
        return None
    return {"source": found["source"], "version": found.get("versionName") or "?", "code": found.get("versionCode")}


def is_newer(found: dict, target: dict) -> bool:
    """Compare build codes, or the numbers in the version names when the source gives no code."""
    if found["code"] is not None:
        return found["code"] > target["code"]
    ours, theirs = ([int(n) for n in re.findall(r"\d+", build["version"])] for build in (target, found))
    return theirs > ours


def check(package: str, target: dict, sources: tuple[str, ...]) -> tuple[bool, dict | None]:
    """Return whether any source answered, and the first build newer than the target."""
    answered = False
    for source in sources:
        if found := latest_on(source, package):
            answered = True
            if is_newer(found, target):
                return True, found
    return answered, None


def main() -> None:
    """Check every app and print the report."""
    targets = load_targets()
    with ThreadPoolExecutor(4) as pool:
        results = dict(zip(targets, pool.map(lambda item: check(*item, FAST_SOURCES), targets.items())))
    for package in [package for package, (_, update) in results.items() if not update]:
        answered, update = check(package, targets[package], ("apkmirror",))
        results[package] = (answered or results[package][0], update)
        time.sleep(APKMIRROR_PAUSE_SECONDS)

    print("| App | Our newest target | Found | Source |\n|---|---|---|---|")
    for package, target in sorted(targets.items(), key=lambda item: item[1]["app"].lower()):
        if update := results[package][1]:
            print(
                f"| {target['app']} (`{package}`) | `{target['version']}` ({target['code']}) "
                f"| `{update['version']}` ({update['code'] or 'no build code'}) | {update['source']} |"
            )
    if unchecked := sorted(targets[package]["app"] for package, (answered, _) in results.items() if not answered):
        print(f"\nNo source has these, check them by hand: {', '.join(unchecked)}.")
    if len(unchecked) == len(targets):
        sys.exit("no source answered for any app")


if __name__ == "__main__":
    main()
