#!/usr/bin/env python3
# SPDX-FileCopyrightText: Aura Camera contributors
# SPDX-License-Identifier: Apache-2.0
"""Check docs/fdroid/dev.anish.auracamera.yml against the actual build.

F-Droid metadata is copied into a separate repository and then rots silently: the
version bump happens here, the recipe keeps pointing at the previous tag, and the
first sign of trouble is a rejected merge request. Nothing in this repo checked it.

    python scripts/check-fdroid-metadata.py
    python scripts/check-fdroid-metadata.py --metadata <path> --repo-root <path>

Exits 1 on any failed check, so it can gate a release or run in CI.
"""

import argparse
import os
import re
import subprocess
import sys

try:
    import yaml
except ImportError:  # pragma: no cover
    raise SystemExit("PyYAML is required: pip install pyyaml")

DEFAULT_METADATA = os.path.join("docs", "fdroid", "dev.anish.auracamera.yml")
GRADLE_REL = os.path.join("app", "build.gradle.kts")

CODE_RE = re.compile(r"versionCode\s*=\s*(\d+)")
NAME_RE = re.compile(r'versionName\s*=\s*"([^"]+)"')

# F-Droid's listing limits.
SUMMARY_MIN, SUMMARY_MAX = 10, 80
DESCRIPTION_MAX = 4000


class Checker:
    def __init__(self):
        self.results = []

    def check(self, ok, label, detail=""):
        self.results.append((bool(ok), label, detail))
        return ok

    def report(self):
        failed = 0
        for ok, label, detail in self.results:
            mark = "ok  " if ok else "FAIL"
            line = f"[{mark}] {label}"
            if detail:
                line += f" — {detail}"
            print(line)
            if not ok:
                failed += 1
        print(f"\n{len(self.results) - failed} passed, {failed} failed")
        return 1 if failed else 0


def gradle_version(repo_root):
    text = open(os.path.join(repo_root, GRADLE_REL), encoding="utf-8").read()
    code, name = CODE_RE.search(text), NAME_RE.search(text)
    if not code or not name:
        raise SystemExit("could not read versionCode/versionName from app/build.gradle.kts")
    return int(code.group(1)), name.group(1)


def git_tag_exists(repo_root, tag):
    try:
        out = subprocess.run(
            ["git", "-C", repo_root, "rev-parse", "--verify", f"refs/tags/{tag}"],
            capture_output=True, text=True, timeout=20,
        )
        return out.returncode == 0
    except Exception:
        return False


def repo_has_tags(repo_root):
    """False on a tagless clone, which is what actions/checkout gives CI.

    The tag check is only meaningful where tags exist. Failing CI because the
    runner checked out without tags trains people to ignore the check.
    """
    try:
        out = subprocess.run(
            ["git", "-C", repo_root, "tag", "-l"],
            capture_output=True, text=True, timeout=20,
        )
        return bool(out.stdout.strip())
    except Exception:
        return False


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--metadata", default=DEFAULT_METADATA)
    parser.add_argument("--repo-root", default=os.path.dirname(os.path.dirname(
        os.path.abspath(__file__))))
    args = parser.parse_args()

    path = os.path.join(args.repo_root, args.metadata)
    checker = Checker()

    if not checker.check(os.path.isfile(path), "metadata file exists", path):
        return checker.report()

    with open(path, encoding="utf-8") as handle:
        meta = yaml.safe_load(handle)
    if not checker.check(isinstance(meta, dict), "metadata parses as a YAML mapping"):
        return checker.report()

    # Required top-level fields for an fdroiddata entry.
    for key in ("Categories", "License", "Summary", "Description", "Repo",
                "Builds", "CurrentVersion", "CurrentVersionCode"):
        checker.check(key in meta and meta[key] not in (None, "", []),
                      f"field present: {key}")

    summary = str(meta.get("Summary", ""))
    checker.check(SUMMARY_MIN <= len(summary) <= SUMMARY_MAX,
                  "summary length within F-Droid limits",
                  f"{len(summary)} chars (allowed {SUMMARY_MIN}-{SUMMARY_MAX})")

    description = str(meta.get("Description", ""))
    checker.check(0 < len(description) <= DESCRIPTION_MAX,
                  "description length within F-Droid limits",
                  f"{len(description)} chars (max {DESCRIPTION_MAX})")

    checker.check(meta.get("License") == "Apache-2.0", "license is Apache-2.0",
                  str(meta.get("License")))
    checker.check(os.path.isfile(os.path.join(args.repo_root, "LICENSE")),
                  "LICENSE file present in the repo")

    builds = meta.get("Builds") or []
    if not checker.check(isinstance(builds, list) and len(builds) > 0, "Builds listed"):
        return checker.report()

    latest = builds[-1] if isinstance(builds[-1], dict) else {}
    code, name = gradle_version(args.repo_root)

    checker.check(latest.get("versionCode") == code,
                  "latest Builds versionCode matches app/build.gradle.kts",
                  f"metadata {latest.get('versionCode')} vs gradle {code}")
    checker.check(str(latest.get("versionName")) == name,
                  "latest Builds versionName matches app/build.gradle.kts",
                  f"metadata {latest.get('versionName')} vs gradle {name}")

    commit_ref = str(latest.get("commit", ""))
    if commit_ref:
        if not repo_has_tags(args.repo_root):
            checker.check(True, f"commit ref {commit_ref} not verifiable in this clone",
                          "no tags fetched (shallow CI checkout); skipped")
        else:
            checker.check(git_tag_exists(args.repo_root, commit_ref),
                          f"commit ref {commit_ref} exists locally",
                          "" if git_tag_exists(args.repo_root, commit_ref)
                          else "run: git fetch --tags")

    checker.check(meta.get("CurrentVersionCode") == code,
                  "CurrentVersionCode matches the build",
                  f"metadata {meta.get('CurrentVersionCode')} vs gradle {code}")
    checker.check(str(meta.get("CurrentVersion")) == name,
                  "CurrentVersion matches the build",
                  f"metadata {meta.get('CurrentVersion')} vs gradle {name}")

    checker.check(meta.get("AutoUpdateMode") == "Version",
                  "AutoUpdateMode is Version", str(meta.get("AutoUpdateMode")))
    checker.check(meta.get("UpdateCheckMode") == "Tags",
                  "UpdateCheckMode is Tags", str(meta.get("UpdateCheckMode")))

    repo_url = str(meta.get("Repo", ""))
    checker.check(repo_url.endswith(".git"), "Repo URL is a git URL", repo_url)

    text = open(path, encoding="utf-8").read()
    for placeholder in ("TODO", "CHANGEME", "example.com"):
        checker.check(placeholder not in text,
                      f"no placeholder left: {placeholder}")

    return checker.report()


if __name__ == "__main__":
    sys.exit(main())
