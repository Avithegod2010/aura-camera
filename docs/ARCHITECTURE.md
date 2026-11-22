<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

# Architecture

Aura Camera is a fork of LineageOS Aperture. Understanding three layers is enough to
work on it: the Activity that owns the camera session, the ViewModel that holds state,
and the repositories that read device capabilities and preferences.

```
CameraActivity ──binds──> CameraController (CameraX) ──> Camera2 / extensions
     │                          ▲
     │ observes                 │ configuration
     ▼                          │
CameraViewModel ──────────> repositories (camera, media, preferences, overlays)
     │                          │
     └──── models (Camera, CameraConfiguration, CameraMode, …)
```

## Where the code lives

| Package | Files | Lines | Responsibility |
|---|---:|---:|---|
| `auracamera` (root) | 6 | 2639 | `CameraActivity`, `CameraLauncher`, capture and settings activities |
| `viewmodels` | 3 | 2346 | `CameraViewModel` — configuration, capture, recording, state machines |
| `models` | 37 | 1992 | Immutable models: `Camera`, `CameraConfiguration`, `CameraMode`, `PhotoOutputFormat` … |
| `ext` | 24 | 1268 | Small Android/Kotlin extensions (mostly inherited) |
| `utils` | 12 | 1227 | Preview surface bridge, histogram, EXIF, storage, haptics, permissions |
| `repositories` | 4 | 886 | Camera capability discovery, preferences, media, overlays |
| `qr` | 2 | 564 | ZXing scanning and result classification |
| `service` | 1 | 208 | `VideoRecordingService` — keeps recording alive in the background |
| `ui` | 2 + `ui/views`, `ui/dialogs` | — | Carousel, sliders, sheets, custom views |
| `flow`, `query` | 3 | 141 | Flow and ContentResolver query helpers |

## The three concepts that matter

**CameraMode vs CameraStyle.** The capture code knows three modes: `PHOTO`, `VIDEO`, `QR`.
The carousel shows five styles: Photo, Video, Portrait, Night, Scan. Portrait and Night are
`CameraMode.PHOTO` with a different CameraX extension, which is why mode comparisons alone
cannot distinguish them — a source of past bugs. See `ui/CameraStyle.kt` and
`CameraStyleMappingTest`.

**CameraConfiguration.** One sealed class per capture mode, carrying every setting for that
mode (aspect ratio, output format, extension mode, video quality, frame rate, dynamic range).
A change to any setting produces a new configuration; `CameraViewModel.cameraConfiguration`
is the single source of truth, and `CameraActivity.bindCameraUseCases` reacts by rebinding
the camera. **Anything that throws during that bind crashes the app**, so capability checks
belong in models, not in the bind path. See `docs/crash-risk-audit.md`.

**The camera lifecycle is not the Activity lifecycle.** `CameraLifecycleOwner` outlives the
Activity so a recording can continue while the app is in the background, and
`PersistentPreviewSurface` keeps the `SurfaceTexture` alive across detach. Both are
deliberate and fragile; change them only with a device in hand.

## Data flow of a still capture

1. Shutter pressed → `CameraViewModel.takePhoto()`.
2. `ImageCapture` is configured from the current `CameraConfiguration`.
3. `PhotoCaptureStatus.CaptureStarted` → the flash scrim animates (`captureFlashView`).
4. Image saved → `PhotoCaptureStatus.ImageSaved` → `PixelLookProcessor` grades the JPEG
   (skipped for RAW/Ultra HDR/single-capture/>16 MP) → MediaStore → thumbnail/preview.
5. In single-capture mode the result goes back to the calling app instead of MediaStore.

## Testing shape

- JVM tests cover pure rules: manual-control maths, histogram bucketing, aspect-ratio
  resolution, preview frame gating, style mapping, capability fallbacks.
- Instrumented tests cover the real UI on an emulator: app launch, mode carousel, Pro sheet,
  and the shutter regression (a still must reach MediaStore).
- Device-only behaviour that cannot be automated lives in a list outside the repository.

## Known structural debt

- `CameraActivity` is ~1500 lines and holds UI wiring, camera binding and intent handling.
  New logic belongs in the ViewModel or a collaborator so it can be tested.
- `PersistentPreviewSurface` reflects into `CameraController.attachPreviewSurface`, a private
  CameraX method. It is the most fragile part of the app.
- Unit-test coverage is ~3.6% of lines (`./gradlew :app:jacocoTestReport`), concentrated in
  models and utils.
