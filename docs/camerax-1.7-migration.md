<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

# CameraX 1.7.0 migration

Status: **not started, blocked on a product decision.** CameraX is pinned to
`1.7.0-rc01` in `gradle/libs.versions.toml` and the rest of the dependency set is on
current stable.

## Why this is not a version bump

Bumping `camera` to `1.7.0` fails to compile, and the errors are API removals rather
than renames. Each claim below was checked against the published AARs themselves
(`javap` on `classes.jar`), not inferred from a changelog:

```bash
# camera-view 1.7.0
$ javap -classpath cls androidx.camera.view.CameraController | grep -iE "format|zoom"
  public void setImageAnalysisOutputImageFormat(int);
  public int getImageAnalysisOutputImageFormat(int);
  void onPinchToZoom(float);            # package-private now
  # no getImageOutputFormat / setImageOutputFormat at all
```

| Removed / changed | Where we use it | What 1.7.0 offers instead |
| --- | --- | --- |
| `CameraController.imageOutputFormat` | `CameraActivity:1575`, `CameraViewModel:1182` | **Nothing.** `CameraController` in 1.7.0 can set the *analysis* format only. There is no still-capture format setter. |
| `VideoRecordEvent.isAudioSourceConfigured` | `CameraActivity:2076`, `CameraViewModel:915` | Nothing; the field is gone from `camera-video` entirely. We would track "audio was requested" ourselves. |
| `CameraXConfig.Builder.setBackwardCompatibleCameraIds` | `ApertureApplication:32` | `setAvailableCamerasLimiter(CameraSelector)` — semantics differ, so the call needs rewriting, not renaming. |
| `CameraController.onPinchToZoom` | `CameraActivity:259` | Package-private. Pinch would have to be a `ScaleGestureDetector` of our own driving `setZoomRatio`. |

## The decision

The first row is the reason this needs a person, not a patch. `CameraController` is
what the whole preview/capture path is built on, and in 1.7.0 it can no longer be told
to capture RAW, RAW+JPEG or Ultra HDR. Two ways forward:

1. **Stay on `1.7.0-rc01`** (current state). An RC in the most critical library, but
   the app works and nothing regresses. Revisit when CameraX restores the setter or
   when the RAW feature is reworked anyway.
2. **Migrate and own the use cases.** Drop `CameraController` for still capture: build
   `Preview`, `ImageCapture` and `VideoCapture` directly with `ProcessCameraProvider`,
   which does support `ImageCapture.Builder.setOutputFormat`. Keeps RAW/Ultra HDR, but
   it is a real rewrite of the bind path — and the bind path is where the last two
   hardware bugs lived.

Doing (2) blind, without a phone to test against, would be the worst of both: a large
unverified rewrite of exactly the code that has historically been fragile.

## If we pick (2), verification plan

1. Compile + emulator instrumented suite (CI already covers API 34 and 36).
2. On the S26: JPEG, RAW+JPEG and Ultra HDR each save and land in `DCIM` with the
   expected MIME type and dimensions.
3. Mode switching (Photo/Video/Night/Portrait) after a rebind, watching for the dead
   `HandlerExecutor` exceptions that made Night → Photo fail.
4. Pinch-to-zoom reaches the preview and the reported `ZoomState` tracks the gesture.
