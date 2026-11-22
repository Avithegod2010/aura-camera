#!/usr/bin/env python3
# SPDX-FileCopyrightText: Aura Camera contributors
# SPDX-License-Identifier: Apache-2.0
"""Bump versionCode/versionName in app/build.gradle.kts and stub the F-Droid changelog.

docs/RELEASE.md step 1 asks for three edits by hand: versionCode, versionName and a
`fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`. Doing that by hand is
how the changelog gets forgotten.

Dry run (default) prints what would change; pass --apply to write.

    python scripts/bump-version.py --version 0.10.0
    python scripts/bump-version.py --version 0.10.0 --apply
    python scripts/bump-version.py --bump minor --apply        # 0.9.0 -> 0.10.0
    python scripts/bump-version.py --bump patch --code 14 --apply
"""

import argparse
import os
import re
import sys

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
GRADLE_FILE = os.path.join(REPO_ROOT, "app", "build.gradle.kts")
CHANGELOG_DIR = os.path.join(
    REPO_ROOT, "fastlane", "metadata", "android", "en-US", "changelogs"
)

SEMVER_RE = re.compile(r"^(\d+)\.(\d+)\.(\d+)$")
CODE_RE = re.compile(r"versionCode\s*=\s*(\d+)")
NAME_RE = re.compile(r'versionName\s*=\s*"([^"]+)"')

CHANGELOG_TEMPLATE = """{version}

- Replace this line with the user-facing changes in {version}.
"""


def read_gradle():
    with open(GRADLE_FILE, encoding="utf-8", newline="") as handle:
        return handle.read()


def current_versions(text):
    code_match = CODE_RE.search(text)
    name_match = NAME_RE.search(text)
    if not code_match or not name_match:
        raise SystemExit("could not find versionCode/versionName in app/build.gradle.kts")
    return int(code_match.group(1)), name_match.group(1)


def next_version(current, bump):
    match = SEMVER_RE.match(current)
    if not match:
        raise SystemExit(f"current versionName {current!r} is not X.Y.Z")
    major, minor, patch = (int(g) for g in match.groups())
    if bump == "major":
        return f"{major + 1}.0.0"
    if bump == "minor":
        return f"{major}.{minor + 1}.0"
    if bump == "patch":
        return f"{major}.{minor}.{patch + 1}"
    raise SystemExit(f"unknown bump {bump!r}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    group = parser.add_mutually_exclusive_group(required=True)
    group.add_argument("--version", help="explicit new versionName, X.Y.Z")
    group.add_argument("--bump", choices=("major", "minor", "patch"),
                       help="derive the new versionName from the current one")
    parser.add_argument("--code", type=int, help="new versionCode (default: current + 1)")
    parser.add_argument("--apply", action="store_true", help="write the changes")
    parser.add_argument("--note", help="fill the changelog stub with this line")
    args = parser.parse_args()

    text = read_gradle()
    old_code, old_name = current_versions(text)

    new_name = args.version or next_version(old_name, args.bump)
    if not SEMVER_RE.match(new_name):
        raise SystemExit(f"--version {new_name!r} is not X.Y.Z")
    new_code = args.code if args.code is not None else old_code + 1

    if new_code == old_code and new_name == old_name:
        raise SystemExit("nothing to do: versionCode and versionName are unchanged")
    if new_code < old_code:
        raise SystemExit(f"versionCode must not go backwards ({old_code} -> {new_code})")
    if new_code == old_code:
        raise SystemExit(
            "versionCode must increase for every published build, even a same-name one"
        )
    if new_name == old_name:
        print(f"warning: versionName unchanged ({old_name}); Android will treat this as an "
              "app update with a new versionCode", file=sys.stderr)

    updated = CODE_RE.sub(f"versionCode = {new_code}", text, count=1)
    updated = NAME_RE.sub(f'versionName = "{new_name}"', updated, count=1)

    changelog = os.path.join(CHANGELOG_DIR, f"{new_code}.txt")
    changelog_body = (args.note + "\n") if args.note else CHANGELOG_TEMPLATE.format(
        version=new_name
    )
    changelog_exists = os.path.exists(changelog)

    print(f"versionName : {old_name} -> {new_name}")
    print(f"versionCode : {old_code} -> {new_code}")
    print(f"changelog   : {os.path.relpath(changelog, REPO_ROOT)} "
          f"({'exists, left alone' if changelog_exists else 'will be created'})")

    if not args.apply:
        print("\ndry run: pass --apply to write these changes")
        return 0

    with open(GRADLE_FILE, "w", encoding="utf-8", newline="") as handle:
        handle.write(updated)

    if not changelog_exists:
        os.makedirs(CHANGELOG_DIR, exist_ok=True)
        with open(changelog, "w", encoding="utf-8") as handle:
            handle.write(changelog_body)
        print(f"wrote {os.path.relpath(changelog, REPO_ROOT)}")
    else:
        print("changelog already present for this versionCode; not overwriting")

    print("\nnext: fill in the changelog, then run the release checklist in docs/RELEASE.md")
    return 0


if __name__ == "__main__":
    sys.exit(main())
