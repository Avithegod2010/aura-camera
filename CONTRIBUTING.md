# Contributing to Aura Camera

Aura Camera is a Pixel-style camera on the LineageOS Aperture / CameraX stack. It targets
API 36 (minSdk 26) and is tested on a Galaxy S26 running Android 17.

## Building

**Build on CI, not on a typical laptop.** Android CI runs unit tests, lint, `assembleDebug`
and the instrumented suite on an emulator in about five minutes:

```bash
gh run list --repo Avithegod2010/aura-camera --limit 3
gh run watch <run-id> --repo Avithegod2010/aura-camera --exit-status
gh run download <run-id> --repo Avithegod2010/aura-camera -n aura-camera-debug -D out/
```

Local Gradle is a fallback for when CI is unavailable. It works, but a cold
`assembleDebug` took 21 minutes on the 8 GB reference machine and `assembleRelease` (R8)
runs out of memory there, so use it deliberately:

```bash
./gradlew :app:testDebugUnitTest          # JVM tests, seconds once warm
./gradlew :app:compileDebugKotlin         # quick syntax/type check
./gradlew :app:assembleDebugAndroidTest   # compiles the instrumentation suite
```

Do not raise the heap above `-Xmx1024m` or the worker count above 2 in `gradle.properties`
— that is what keeps the build alive on a small machine.

## Tests

- **JVM tests** (`app/src/test`) are the fast feedback loop. Anything with logic should be
  testable there; keep new logic out of Activities so it stays that way.
- **Instrumented tests** (`app/src/androidTest`) run on an emulator in CI. They drive the
  real UI by resource id, never by screen coordinates, and poll with a timeout instead of
  sleeping.
- A failing test is a bug report. Do not weaken an assertion or delete a test to get green —
  if the expected behaviour is genuinely wrong, change the expectation in the same commit
  and say why.

## Commits and pull requests

- One logical change per commit. Conventional prefixes: `fix(camera):`, `test:`, `docs:`,
  `ci:`, `chore(i18n):`, `tooling:`.
- Say **why** in the body, and state what was verified and what was not. "Compiles" is not
  "works"; if a change needs a device, say so.
- Every PR must be green on unit tests, lint, the debug APK **and** the instrumented job.
- Keep `main` releasable: no merged change should leave the app unable to open the camera
  or take a photo.

## Device rules

The phone is shared with another project.

- Ask before using it, and only one agent on it at a time.
- Ignore Samsung DeX entirely; drive the device over plain adb.
- Install the APK CI produced; never build on the device.
- Leave the phone on the home screen when done: force-stop the app, press Home.

## Code style

- Kotlin official style; 4-space indent; no wildcard imports.
- Prefer resource ids and layout constraints over hardcoded pixel values.
- Keep `CameraActivity` from growing: new logic belongs in a ViewModel, a repository or a
  small collaborator that can be unit-tested.
- Camera behaviour is device-specific. When you add a capability-dependent path, degrade
  gracefully — do not `require()` a capability the hardware may not have.

## Licensing

Every file carries an SPDX header (`Apache-2.0`). New files need one; `REUSE.toml` and
`LICENSES/` are already in place.
