#!/usr/bin/env python3
# SPDX-FileCopyrightText: Aura Camera contributors
# SPDX-License-Identifier: Apache-2.0
"""Build GitHub release notes from the F-Droid changelog for the current versionCode.

The 0.9.0 release was published with nothing but GitHub's "Full Changelog" link,
because release.yml used `--generate-notes`. The user-facing changelog already
exists in fastlane/metadata/android/en-US/changelogs/<versionCode>.txt and is what
F-Droid shows, so the release notes should say the same thing.

    python scripts/release-notes.py                 # print notes for the current versionCode
    python scripts/release-notes.py --code 12        # for a specific versionCode
    python scripts/release-notes.py --out notes.md   # write instead of printing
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

CODE_RE = re.compile(r"versionCode\s*=\s*(\d+)")
NAME_RE = re.compile(r'versionName\s*=\s*"([^"]+)"')

UNSIGNED_NOTE = (
    "**This APK is unsigned on purpose.** It is the reproducible-build artifact for "
    "F-Droid, IzzyOnDroid and anyone building from source; those stores sign with "
    "their own key. To sideload it, sign it yourself with `apksigner`, or build a "
    "maintainer-signed APK by configuring `keystore.properties` / `AURA_KEYSTORE_*` "
    "as described in `docs/RELEASE.md`."
)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--code", type=int, help="versionCode (default: from build.gradle.kts)")
    parser.add_argument("--out", help="write the notes to this path instead of stdout")
    parser.add_argument("--no-unsigned-note", action="store_true",
                        help="omit the paragraph explaining the unsigned APK")
    args = parser.parse_args()

    text = open(GRADLE_FILE, encoding="utf-8").read()
    code_match = CODE_RE.search(text)
    name_match = NAME_RE.search(text)
    if not code_match or not name_match:
        raise SystemExit("could not read versionCode/versionName from app/build.gradle.kts")

    code = args.code if args.code is not None else int(code_match.group(1))
    name = name_match.group(1)

    changelog_path = os.path.join(CHANGELOG_DIR, f"{code}.txt")
    if not os.path.isfile(changelog_path):
        raise SystemExit(
            f"no changelog for versionCode {code}: {os.path.relpath(changelog_path, REPO_ROOT)} "
            "is missing (scripts/bump-version.py creates it)"
        )

    body = open(changelog_path, encoding="utf-8").read().strip()
    if not body:
        raise SystemExit(f"{os.path.relpath(changelog_path, REPO_ROOT)} is empty")

    # The changelog's first line is conventionally the version itself; do not repeat it
    # under a heading that already says the version.
    lines = body.splitlines()
    if lines and lines[0].strip().lstrip("v") == name:
        lines = lines[1:]
    body = "\n".join(lines).strip()

    parts = [f"# Aura Camera {name}", "", body]
    if not args.no_unsigned_note:
        parts += ["", UNSIGNED_NOTE]
    notes = "\n".join(parts).rstrip() + "\n"

    if args.out:
        with open(args.out, "w", encoding="utf-8") as handle:
            handle.write(notes)
        print(f"wrote {args.out} ({len(notes)} bytes, versionCode {code})")
    else:
        sys.stdout.write(notes)
    return 0


if __name__ == "__main__":
    sys.exit(main())
