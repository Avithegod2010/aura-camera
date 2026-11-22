<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

# Crash-risk audit — `require` / `error` call sites

The 0.9.0 device pass found that a single unguarded call (`TextureView.setForeground`)
crashed the app on every shutter press for four releases. This audit looks for the same
class of problem: code that throws instead of degrading, on a path a real user can reach.

Inventory: **34 sites** across `app/src/main/java` (`require`, `error`, `check`, `checkNotNull`).

## High risk — the camera bind path

`CameraActivity.bindCameraUseCases()` runs on every configuration change: mode switch,
lens flip, aspect ratio, extension change, and on resume. Each of these throws
`IllegalArgumentException` (from `require`) or `IllegalStateException` (from `error`), and an
exception thrown here propagates out of a coroutine inside the Activity, so the user sees a
crash rather than a camera that falls back.

| Site | Trigger | User-visible symptom |
|---|---|---|
| `CameraActivity.kt:1521` | rebind while camera state is not IDLE | crash (race with a state transition) |
| `CameraActivity.kt:1536` | selected mode unsupported by the current camera | crash after a lens flip onto a camera without, say, VIDEO |
| `CameraActivity.kt:1543` | selected extension mode unsupported | crash when a persisted Night/Portrait effect meets a camera that lacks it |
| `CameraActivity.kt:1556` | ZSL capture mode requested without ZSL support | crash on devices whose front camera has no ZSL |
| `CameraActivity.kt:1563` | selected photo output format unsupported | crash when RAW/Ultra HDR is selected and then the camera changes |
| `CameraActivity.kt:1608` | `supportedVideoQualities[...]` lookup misses | crash switching into Video on an unusual device |
| `CameraActivity.kt:1610`, `1618` | unsupported frame rate / dynamic range combination | crash on a device that supports the quality but not the rate |

These share one root cause: **the configuration is assumed valid at bind time instead of being
coerced to something the current camera supports.** The settings that feed it persist across
camera changes, so a value that was valid for the back camera can be invalid for the front.

Recommended fix (not implemented yet — it needs CI and a device to verify):

1. Add a single `CameraConfiguration.coercedTo(camera)` that clamps mode, extension, output
   format, video quality, frame rate and dynamic range to what `camera` reports.
2. Call it once in `CameraViewModel.updateConfiguration` and once at bind time, so the
   persisted preference is corrected rather than just ignored on this bind.
3. Emit one `Event.ConfigurationCorrected(from, to)` and show a short snackbar — silent
   correction is how the current stale-preference bug stays invisible.
4. Keep a JVM unit test per coercion (`ManualControlMathTest` shows the style); the current
   36-test suite has no coverage of configuration validity at all.

Do this in one change with the four `require`s deleted, so the fallback is the only path.

## Medium — user-action paths

| Site | Trigger | Symptom |
|---|---|---|
| `CameraViewModel.kt:1498` | video state button pressed in an unexpected state | crash from a stale UI tap |
| `CameraViewModel.kt:1512`, `1519` | camera cycling finds no camera for a facing | crash on disconnect / no-camera device |
| `CameraViewModel.kt:1655` | cycling an extension mode on a camera with none | crash |
| `CameraViewModel.kt:1729`, `1735` | cycling video quality on a device with no supported quality | crash |
| `CameraViewModel.kt:846`, `887` | video quality lookup for the current camera | crash |
| `CameraViewModel.kt:1191` | unknown image output format | crash |
| `CameraViewModel.kt:533` | unknown thermal status | crash (enum widened by a platform update) |
| `CameraActivity.kt:1766` | `error(R.drawable.ic_image)` used as an unreachable fallback | not a crash — unreachable expression, but it reads like one |

For these the fix is the same shape but smaller: log and no-op instead of throwing, because
there is no sensible fallback to switch to mid-gesture.

## Low — unreachable by construction

`Camera.kt:98`, `Preference.kt:189`, `QrTextClassifier.kt:66`, `PermissionsManager.kt:66`,
`HardwareKey.kt:76`, `CameraRepository.kt:143` (permission check) and `CameraViewModel.kt:533`
(map-keyed exhaustiveness over a closed enum). Keep them: they document the invariant and turn a
future refactor mistake into an obvious failure rather than silent corruption.

## What is verified, and what is not

- Verified by grep, not by execution: the site list and line numbers above.
- **Not verified**: none of these are reproduced on hardware. The high-risk table is a reading of
  the code, and the device pass that would confirm it needs the phone.
- Nothing here has been changed yet. The audit exists so the fix is a deliberate, testable
  change rather than a batch of defensive `try/catch`es that hide the next bug.
