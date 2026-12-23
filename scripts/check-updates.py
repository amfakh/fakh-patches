#!/usr/bin/env python3
"""Print a Markdown report of apps that have a build newer than the newest target in patches-list.json.

Every newer build is downloaded and patched with all patches of its app, ignoring the supported versions.
A build the previous report already has a result for is not downloaded again.

    JAVA_HOME=<jdk 21> scripts/check-updates.py <morphe-helper-cli launcher> <morphe-desktop jar> <patch bundle> \\
        <previous report>

Exits 1 when no source answered for any app, which means the sources block this machine.
"""

import json
import os
import re
import subprocess
import sys
import tempfile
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
# Result of a build that could not be downloaded. The next run tries it again.
NOT_TESTED = "not tested, download failed"


def load_targets() -> dict[str, dict]:
    """Return the app name, newest version and build code, and patch names of each package."""
    targets: dict[str, dict] = {}
    for patch in json.loads((Path(__file__).parent.parent / "patches-list.json").read_text())["patches"]:
        for app in patch["compatiblePackages"] or []:
            # The sources answer with the phone build, so a watch target has nothing to compare with.
            if app["packageName"] in UNLISTED or app["formFactor"] == "WEARABLE":
                continue
            known = targets.setdefault(app["packageName"], {"app": app["name"], "code": -1, "patches": set()})
            known["patches"].add(patch["name"])
            for target in app["targets"]:
                if (code := target["versionCodes"]["ARM64_V8A"]) > known["code"]:
                    known.update(version=target["version"], code=code)
    return targets


def log(message: str) -> None:
    """Write a line to the run's log. Stdout is the report."""
    sys.stderr.write(f"{message}\n")


def ask_cli(source: str, package: str, *flags: str, timeout: int) -> dict | None:
    """Return the CLI's answer about a package's latest build on one source, or None when it has no usable one."""
    process = subprocess.Popen(
        [sys.argv[1], package, "-s", source, "--json", *flags],
        stdout=subprocess.PIPE,
        stderr=subprocess.DEVNULL,
        text=True,
    )
    timer = threading.Timer(timeout, process.kill)
    timer.start()
    # The CLI prints its answer, then idles for a minute on open connections, so stop it after the line.
    line = process.stdout.readline()  # ty:ignore[missing-union-attribute]  # stdout is a pipe
    timer.cancel()
    process.kill()
    process.wait()
    found = json.loads(line or '{"ok": false, "errors": ["the CLI gave no answer"]}')
    if not found["ok"]:
        log(f"{package}: {'; '.join(found['errors'])}")
        return None
    build = {
        "source": found["source"],
        "version": found.get("versionName") or "?",
        "code": found.get("versionCode"),
        "path": found.get("path"),
    }
    ignored = (package, build["version"]) in IGNORED
    log(f"{package}: {build['source']} has {build_label(build)}{', ignored' if ignored else ''}")
    return None if ignored else build


def build_label(build: dict) -> str:
    """Return a build's version name and code as a table cell."""
    return f"`{build['version']}` ({build['code'] or 'no build code'})"


def try_patches(package: str, patches: set[str], update: dict) -> str:
    """Download a build, apply every patch of its app to it and return the result as a table cell."""
    with tempfile.TemporaryDirectory() as folder:
        log(f"\n{package}: downloading {build_label(update)}")
        apk = ask_cli(update["source"].lower(), package, "-o", folder, timeout=900)
        if not apk or build_label(apk) != build_label(update):
            return NOT_TESTED
        report = Path(folder, "result.json")
        log(f"::group::Patcher output for {package}")
        subprocess.run(
            [f"{os.environ['JAVA_HOME']}/bin/java", "-jar", sys.argv[2], "patch", "-p", sys.argv[3], "--exclusive"]
            + [argument for name in sorted(patches) for argument in ("-e", name)]
            + ["--force", "--continue-on-error", "--unsigned", "-t", f"{folder}/tmp", "-r", str(report)]
            + ["-o", f"{folder}/patched.apk", apk["path"]],
            stdout=sys.stderr,
            stderr=sys.stderr,
        )
        log("::endgroup::")
        if not report.exists():
            return "patcher crashed"
        result = json.loads(report.read_text())
    failed = sorted(patches - set(result["appliedPatches"]))
    cell = f"{len(patches) - len(failed)}/{len(patches)} applied"
    if failed:
        return f"{cell}, failed: {', '.join(failed)}"
    return cell if result["success"] else f"{cell}, but the APK was not rebuilt"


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
        if found := ask_cli(source, package, "--url-only", timeout=90):
            answered = True
            if is_newer(found, target):
                log(f"{package}: newer than our {build_label(target)}")
                return True, found
    return answered, None


def main() -> None:
    """Check every app and print the report."""
    targets = load_targets()
    log(f"Checking {len(targets)} apps on {', '.join(FAST_SOURCES)}")
    with ThreadPoolExecutor(4) as pool:
        results = dict(zip(targets, pool.map(lambda item: check(*item, FAST_SOURCES), targets.items())))
    remaining = [package for package, (_, update) in results.items() if not update]
    log(f"\nChecking {len(remaining)} apps without a newer build on apkmirror, one every {APKMIRROR_PAUSE_SECONDS}s")
    for package in remaining:
        answered, update = check(package, targets[package], ("apkmirror",))
        results[package] = (answered or results[package][0], update)
        time.sleep(APKMIRROR_PAUSE_SECONDS)

    previous = Path(sys.argv[4]).read_text().splitlines()
    print("| App | Our newest target | Found | Source | Patches |\n|---|---|---|---|---|")
    for package, target in sorted(targets.items(), key=lambda item: item[1]["app"].lower()):
        if update := results[package][1]:
            row = f"| {target['app']} (`{package}`) | {build_label(target)} | {build_label(update)} | {update['source']} | "
            tested = [line for line in previous if line.startswith(row) and NOT_TESTED not in line]
            print(tested[0] if tested else f"{row}{try_patches(package, target['patches'], update)} |", flush=True)
    if unchecked := sorted(targets[package]["app"] for package, (answered, _) in results.items() if not answered):
        print(f"\nNo source has these, check them by hand: {', '.join(unchecked)}.")
    if len(unchecked) == len(targets):
        sys.exit("no source answered for any app")


if __name__ == "__main__":
    main()
