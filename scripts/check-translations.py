#!/usr/bin/env python3
# SPDX-FileCopyrightText: Aura Camera contributors
# SPDX-License-Identifier: Apache-2.0
"""Report per-locale translation gaps against the base `values/strings.xml`.

`lint.xml` used to set MissingTranslation to `ignore`, which hid the fact that
several Aura-era strings were never translated into any locale. This script
makes the gap a number instead of a rumour, and is cheap enough to run in CI.

Usage:
    python scripts/check-translations.py            # summary table
    python scripts/check-translations.py --fail-at 90
                                                    # exit 1 if a locale that
                                                    # already has translations
                                                    # drops below 90% coverage
    python scripts/check-translations.py --json report.json
"""

import argparse
import json
import os
import re
import sys

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
RES_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "res")

STRING_RE = re.compile(r'<string\s+name="([^"]+)"')


def read_keys(path):
    """Return the set of string names declared in a strings.xml, or None."""
    if not os.path.isfile(path):
        return None
    with open(path, encoding="utf-8") as handle:
        return set(STRING_RE.findall(handle.read()))


def collect():
    base_file = os.path.join(RES_DIR, "values", "strings.xml")
    base = read_keys(base_file)
    if not base:
        raise SystemExit(f"no strings found in {base_file}")

    locales = sorted(
        name for name in os.listdir(RES_DIR)
        if name.startswith("values-") and os.path.isdir(os.path.join(RES_DIR, name))
    )

    report = {}
    for locale in locales:
        keys = read_keys(os.path.join(RES_DIR, locale, "strings.xml"))
        if keys is None:
            report[locale] = {"have": 0, "missing": sorted(base), "no_strings_file": True}
            continue
        missing = sorted(base - keys)
        report[locale] = {
            "have": len(base & keys),
            "missing": missing,
            "coverage": round(100.0 * len(base & keys) / len(base), 1),
        }
    return base, report


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--json", metavar="PATH", help="write the full report as JSON")
    parser.add_argument(
        "--fail-at",
        type=float,
        metavar="PERCENT",
        help="fail when a locale that translates anything falls below this coverage",
    )
    parser.add_argument(
        "--all-locales",
        action="store_true",
        help="include locales that translate nothing yet (default: listed separately)",
    )
    args = parser.parse_args()

    base, report = collect()
    total = len(base)

    complete = [l for l, d in report.items() if not d["missing"]]
    untouched = [l for l, d in report.items() if d["have"] == 0]
    partial = {
        l: d for l, d in report.items()
        if d["missing"] and d["have"] > 0
    }

    # A string missing from every locale is untranslated work nobody has started;
    # it is more actionable than a long per-locale list.
    missing_everywhere = set(base)
    for data in report.values():
        missing_everywhere -= (set(base) - set(data["missing"]))
    missing_everywhere = sorted(missing_everywhere)

    print(f"base strings: {total}")
    print(f"locales: {len(report)}  complete: {len(complete)}  "
          f"partial: {len(partial)}  untouched: {len(untouched)}")
    if untouched and args.all_locales:
        print("untouched (no translations yet): " + ", ".join(untouched))

    if missing_everywhere:
        print(f"\nmissing from every locale ({len(missing_everywhere)}):")
        for key in missing_everywhere:
            print(f"  {key}")

    print("\nweakest partial locales:")
    for locale, data in sorted(partial.items(), key=lambda kv: kv[1]["coverage"])[:10]:
        print(f"  {locale:18} {data['coverage']:5.1f}%  missing {len(data['missing']):3d}")

    if args.json:
        with open(args.json, "w", encoding="utf-8") as handle:
            json.dump(
                {"base_strings": total, "locales": report,
                 "missing_everywhere": missing_everywhere},
                handle, indent=2, sort_keys=True,
            )
        print(f"\nwrote {args.json}")

    if args.fail_at is not None:
        below = {l: d["coverage"] for l, d in partial.items() if d["coverage"] < args.fail_at}
        if below:
            print(f"\nFAIL: {len(below)} locale(s) below {args.fail_at}% coverage: "
                  + ", ".join(f"{l} ({p}%)" for l, p in sorted(below.items())))
            return 1
        print(f"\nOK: every translating locale is at or above {args.fail_at}%")
    return 0


if __name__ == "__main__":
    sys.exit(main())
