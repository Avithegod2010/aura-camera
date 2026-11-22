#!/usr/bin/env python3
# SPDX-FileCopyrightText: Aura Camera contributors
# SPDX-License-Identifier: Apache-2.0
"""Fail the build when the APK grows past a budget.

A size budget is not about shaving bytes; it is about noticing. Nobody reviews a
dependency bump for APK weight, and by the time the download size is a problem
the cause is usually buried in a release that landed months ago. This prints the
size on every run so the trend is visible, and fails only when the ceiling is
crossed - by which point something was added that deserves a conversation.

Usage:
    python3 scripts/check-apk-size.py app/build/outputs/apk/debug/app-debug.apk
    python3 scripts/check-apk-size.py path/to.apk --budget-mb 22
"""

from __future__ import annotations

import argparse
import os
import sys

DEFAULT_BUDGET_MB = 25.0
BYTES_PER_MB = 1024 * 1024


def parse_args(argv: list[str] | None = None) -> argparse.Namespace:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", help="path to the APK to measure")
    parser.add_argument(
        "--budget-mb",
        type=float,
        default=DEFAULT_BUDGET_MB,
        help=f"maximum allowed size in MiB (default: {DEFAULT_BUDGET_MB})",
    )
    return parser.parse_args(argv)


def main(argv: list[str] | None = None) -> int:
    args = parse_args(argv)

    if not os.path.isfile(args.apk):
        print(f"[FAIL] no APK at {args.apk}", file=sys.stderr)
        return 2

    size = os.path.getsize(args.apk)
    size_mb = size / BYTES_PER_MB
    budget_bytes = int(args.budget_mb * BYTES_PER_MB)

    print(f"{os.path.basename(args.apk)}: {size_mb:.2f} MiB ({size} bytes)")
    print(f"budget: {args.budget_mb:.2f} MiB")

    if size > budget_bytes:
        over = (size - budget_bytes) / BYTES_PER_MB
        print(
            f"[FAIL] APK exceeds the budget by {over:.2f} MiB.\n"
            "       Find the cause before raising the number:\n"
            "       apkanalyzer apk summary <apk>\n"
            "       apkanalyzer files list <apk> --sort size",
            file=sys.stderr,
        )
        return 1

    remaining = (budget_bytes - size) / BYTES_PER_MB
    print(f"[OK] {remaining:.2f} MiB of headroom left")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
