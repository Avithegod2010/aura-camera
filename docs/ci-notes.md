<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

# CI notes

Operational knowledge about this repository's GitHub Actions runs, learned the expensive
way. Read this before assuming a red job means broken code.

## The API 36 emulator fails for environmental reasons

Symptom, in the `instrumented (API 36)` job:

```
ERROR | Failed to find ColorBuffer: 84
ERROR | Failed to bind to texture: invalid color buffer.
emulator-5554 - 16 Tests 0/4 completed. (0 skipped) (0 failed)
  … CameraModeSelectorTest FAILED
  … CameraScreenSmokeTest FAILED
  … ProControlsSheetTest FAILED
  … ShutterCaptureRegressionTest FAILED
```

The tell is that **every** test fails, including the launch smoke test, and the failure
appears within a second of the first test starting. A real regression does not usually
break the app before it can render a single frame.

Cause: the headless SwiftShader renderer on the API 36 image occasionally comes up with a
dead colour buffer, so nothing renders and every Espresso assertion fails. It is
intermittent and load-sensitive — the same commit can pass and fail on consecutive runs,
and it is much more likely when many PRs run emulator jobs at once (queuing a dozen PRs is
enough to trigger it).

**What to do:** re-run only the failed job.

```bash
gh run rerun <run-id> --repo Avithegod2010/aura-camera --failed
```

Do not weaken, skip or delete a test because of this. If a rerun passes, the code was fine.

## What a real failure looks like instead

- One or two specific tests fail while the rest pass.
- The failure names an assertion (`expected X but was Y`), not a missing colour buffer.
- The build job also fails (unit tests or lint), which is never caused by the emulator.

## Keep the matrix honest

Both API 34 and API 36 are meaningful: 34 is the older-behaviour baseline, 36 matches the
target SDK and the S26. `fail-fast: false` is deliberate — one API level failing must not
cancel the other, so a genuine API-specific bug is visible rather than hidden.

## Queuing many PRs at once amplifies flakiness

Fourteen PRs merged in one session produced a burst of API 36 failures that all passed on
re-run. If a batch of PRs is failing the instrumented jobs at the same time, check whether
they failed the same way before debugging any of them individually: merge in smaller
batches, or expect to re-run.

## Resource limits

The workflows raise Gradle's heap to 2g for CI, with 768m of metaspace. The metaspace
figure is not arbitrary: a local `:app:assembleDebugAndroidTest` run warned that the daemon
would be stopped for running out of JVM metaspace at 512m, and the instrumentation compile
is the heaviest thing this project builds.

## Python steps

The translation and F-Droid checks are stdlib-only except `pyyaml`; the F-Droid step
installs it. Both scripts run from the repository root and take an optional `--repo-root` /
`--metadata` so they can be pointed at a scratch copy — useful when checking that they
still fail correctly.
