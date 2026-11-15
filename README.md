# Aura Camera

A Pixel-inspired Android camera built on top of **LineageOS Aperture**.

Aura Camera keeps Aperture's mature CameraX capture stack and adds a Pixel-style
interface, a consistent haptic vocabulary, and a path toward Pixel-like image
processing on Samsung Exynos hardware.

## Status

**0.7.0 - aspect-correct 4:3 stills and CI.**

Tested on a Samsung Galaxy S26 base model:

| | |
|---|---|
| Device | Samsung Galaxy S26 (Exynos) |
| Android | 17 (SDK 37) |
| CameraX extensions | enabled (`ro.camerax.extensions.enabled=true`) |
| Hardware level | FULL |
| Capabilities | RAW, MANUAL_SENSOR, MANUAL_POST_PROCESSING, BURST_CAPTURE, LOGICAL_MULTI_CAMERA, 10-bit HDR |
| Zoom range | 0.6x–10x on the logical back camera |

## Implemented in this build

- Pixel-style dark camera UI:
  - aspect-correct viewfinder (4:3 or 16:9) with floating controls over the preview
  - top and bottom gradient scrims for legibility over bright scenes
  - white Pixel-style shutter with inner ring and press animation
  - horizontally scrollable mode carousel: `Photo`, `Video`, `Portrait`,
    `Night`, `Scan`, with an animated white selection pill
  - floating top controls with bare white flash, timer, Pro and settings icons
  - red recording pill with live duration at the top centre
  - solid tonal zoom capsule with lens buttons (0.6x–10x on the S26)
  - circular gallery thumbnail, white flip icon, scan hint and return-to-Photo
    path when leaving QR mode
- Quick settings bottom sheet:
  - Material You dark sheet with filled tonal cards, icons and a mode chip
  - photo effect chips with icons: Auto, HDR, Night, Portrait, Face Retouch, None
  - aspect ratio, timer, grid, Pixel look switch and Scan QR code rows
  - video quality, frame rate, dynamic range and microphone rows
  - photo-only sections are hidden in Video mode
- Full settings screen:
  - Material You dark styling with a flat title-only toolbar, blue section
    headers and icons
  - General, Photos, Video, Controls, Advanced and About groups
  - haptic feedback toggle, Pixel look toggle, shutter sound, leveler,
    location, capture mode, ZSL, Ultra HDR, RAW, mirroring and stabilisation
  - About section with the app version and Apache-2.0 licence
- Haptics:
  - press-down shutter confirmation
  - mode and lens change ticks
  - flash, settings, gallery, flip, timer, grid, mic, Pro and effect ticks
  - throttled ticks while dragging zoom/exposure
  - long-press feedback for the flash/torch gesture
  - global haptics toggle in settings
- Camera:
  - Photo, Video, Portrait, Night and Scan modes
  - CameraX vendor extensions for Portrait (Bokeh), Night, HDR, Auto and Face Retouch
  - logical zoom / lens selector (0.6x–10x on the S26)
  - Aperture's photo settings: capture mode, ZSL, RAW, JPEG/Ultra HDR,
    front-camera mirroring, grid, level, timer, location, shutter sound
  - video settings: resolution, frame rate, stabilization, HDR dynamic range,
    microphone toggle, pause/resume, mirroring
  - advanced processing controls: sharpening, denoising, shading, chromatic
    aberration, distortion and hot-pixel correction
- Background video recording:
  - recording continues when you switch apps or lock the screen
  - video frames keep flowing instead of freezing: the preview uses a
    TextureView-backed persistent Surface, so CameraX keeps the same camera
    session while the Activity is stopped
  - camera and microphone foreground service with a persistent,
    lock-screen-visible notification and Stop action
  - partial wake lock keeps encoding alive with the display off
  - returning to the app restores the existing camera task and recording timer
- Pro controls panel:
  - exposure compensation slider
  - white balance presets: Auto, Daylight, Cloudy, Incandescent, Fluorescent
  - applied to preview and capture through Camera2 interop
- Pixel look v2 for stills:
  - optional **Pixel look** toggle in quick settings and full settings (default on)
  - filmic S-curve tone mapping with lifted shadows and rolled-off highlights
  - warm midtones, slightly cooler blues and a restrained saturation lift
  - EXIF-preserved JPEG re-encode with orientation normalization and common
    metadata/GPS retained
  - row-streamed pixel processing so a 12 MP capture does not need a second
    full-size buffer
  - skips RAW, Ultra HDR, single-capture intents and captures above 16 MP
  - serialized processing to avoid memory spikes
  - Ultra HDR is off by default so the grade applies; enabling it keeps the
    original HDR photograph but skips the grade
- Camera intents and default-camera role support inherited from Aperture.
- Adaptive launcher icon (Aura Camera).

## Not yet implemented

These are the next milestones, in order:

1. **Pixel look preview and video** — move the look into the capture pipeline:
   - CameraX `CameraEffect` shader/LUT for preview and video
   - RAW/JPEG capture with edge enhancement and noise reduction disabled
   - aligned multi-frame HDR/Night fallback
2. **Full manual Pro mode** — ISO, shutter, focus, metering, histogram, focus
   peaking and RAW capture via Camera2 interop. The current Pro panel exposes
   exposure compensation and white balance presets only.
3. **More modes** — Slow-mo, Hyperlapse, Panorama, Document, Macro and Dual View.
4. **Settings parity** — Camera Assistant equivalents: auto lens switching,
   quick-tap shutter, focus priority, picture softening, timer multi-photo,
   dim screen while recording.
5. **Release packaging** — release signing, reproducible F-Droid build,
   IzzyOnDroid listing and screenshots.

## Build

Requirements:

- JDK 17
- Android SDK with platform 36 and build-tools 36
- ADB for installing on a device

Windows:

```powershell
$env:JAVA_HOME = "E:\Dev\jdk\jdk-17.0.20+8"
.\gradlew.bat :app:assembleDebug
adb install -r app\build\outputs\apk\debug\app-debug.apk
```

Linux/macOS:

```bash
export JAVA_HOME=/path/to/jdk-17
./gradlew :app:assembleDebug
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Package names:

- Debug: `dev.anish.auracamera.dev`
- Release: `dev.anish.auracamera`

The debug build grants no permissions automatically; grant camera, microphone
and location when prompted.

On a low-memory Windows machine, `gradle.properties` is tuned for an 8 GB system
(1 GB Gradle heap, 2 workers). Increase `org.gradle.jvmargs` if your machine has
more RAM.

Quality checks:

```powershell
$env:JAVA_HOME = "E:\Dev\jdk\jdk-17.0.20+8"
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

GitHub Actions runs the unit tests, lint and a debug APK build on every push and
pull request.

## Project layout

- `app/src/main/java/dev/anish/auracamera/` — app source
- `app/src/main/res/` — layouts, drawables, themes and translations
- `app/src/main/java/dev/anish/auracamera/utils/Haptics.kt` — haptic vocabulary
- `fastlane/` — F-Droid/IzzyOnDroid metadata

## Known issues

- The thermal-status Snackbar uses the Material inverse surface and can truncate
  long messages; it will be restyled in a later pass.
- The top controls are offset below the camera privacy chip. Verify on your
  device; the offset is intentionally 48dp.
- Pixel look v2 is a post-capture JPEG grade. It re-encodes the image and is
  skipped for RAW, Ultra HDR, single-capture intents and captures above 16 MP.
  Preview and video are not graded yet. Ultra HDR is off by default so the grade
  runs; if you enable Ultra HDR, the grade is skipped to preserve the HDR gain
  map.
- The Pixel look does not reproduce Google HDR+ or Night Sight; it is a
  colour/tone grade on top of the device's JPEG processing.
- Pro controls currently expose exposure compensation and white balance only.
  Manual ISO, shutter, focus and histogram are not implemented yet.
- The 4:3/16:9 viewfinder and still-capture fix is covered by unit tests,
  but the actual saved photo resolution still needs on-device verification.
- Background recording stops if Aura Camera is swiped away from Recents or
  force-stopped. Continuing after task removal would require the camera session
  to live entirely in the recording service.
- Android requires an ongoing foreground-service notification while recording;
  the camera and microphone privacy indicators remain visible in the background.
- The visual rotation compensation rotates the icon controls, zoom capsule and
  sliders, but not the full-width mode carousel. Holding the phone sideways can
  therefore look inconsistent; portrait use is unaffected.
- The app is a fork of Aperture; LineageOS-specific AOSP build files were removed.

## License

Apache License 2.0. See [LICENSE](LICENSE).

Aura Camera is based on
[LineageOS Aperture](https://github.com/LineageOS/android_packages_apps_Aperture),
also Apache-2.0. Original copyright notices are retained. Third-party licence
texts are in [LICENSES](LICENSES).
