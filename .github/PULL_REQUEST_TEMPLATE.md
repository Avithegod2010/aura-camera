<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

## What changed

<!-- One or two sentences. What behaviour is different after this PR? -->

## Why

<!-- The bug, the request, or the risk this addresses. Link an issue if there is one. -->

## How it was verified

Be specific — "CI is green" is not a verification of camera behaviour.

- [ ] Unit tests (`:app:testDebugUnitTest`)
- [ ] Lint (`:app:lintDebug`)
- [ ] Instrumented tests on an emulator (API 34 / 36)
- [ ] **On a physical device** — say which, and what you actually did
- [ ] Not verified on hardware (explain why, and what could break)

Evidence (logcat excerpt, screenshot, file path):

```
```

## Device impact

- [ ] Touches camera capture, preview or recording
- [ ] Touches a capability-dependent path (extension modes, RAW/Ultra HDR, frame rates)
- [ ] Changes permissions or the manifest
- [ ] Changes CI or release tooling

## Checklist

- [ ] One logical change in this PR
- [ ] Conventional commit prefix (`fix(camera):`, `test:`, `docs:`, `ci:` …)
- [ ] Every new file has an SPDX header
- [ ] No test weakened or deleted to get green
- [ ] `gradle.properties` heap/worker limits unchanged
