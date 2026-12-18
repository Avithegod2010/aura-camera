# Aura Camera

A Pixel-inspired Android camera built on top of **LineageOS Aperture**.

Aura Camera keeps Aperture's mature CameraX capture stack and adds a Pixel-style
interface, a consistent haptic vocabulary, and a path toward Pixel-like image
processing on Samsung Exynos hardware.

## Status

**0.9.0 - manual Pro controls and preview bridge hardening.**

Tested on a Samsung Galaxy S26 base model:

| | |
|---|---|
| Device | Samsung Galaxy S26 (Exynos) |
| Android | 17 (SDK 37) |
| CameraX extensions | enabled (`ro.camerax.extensions.enabled=true`) |
| Hardware level | FULL |
| Capabilities | RAW, MANUAL_SENSOR, MANUAL_POST_PROCESSING, BURST_CAPTURE, LOGICAL_MULTI_CAMERA, 10-bit HDR |
| Zoom range | 0.6x–10x on the logical back camera |

The last build installed on the phone was 0.6.1, but a device pass on 2026-11-17
found that **still capture crashed on every shutter press in every release since
0.5.0** (fixed in `9a8f687`, not yet re-tested on hardware). Treat everything below
as code- and CI-verified rather than device-verified.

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
- Preview bridge hardening:
  - the first-frame gate resets after every rebind, so the blurred preview is
    removed after mode, lens and aspect-ratio changes
  - the retained SurfaceTexture is safely restored or replaced when the
    TextureView recreates it, and released when the Activity finishes
  - reflection failures leave the bridge retryable instead of silently
    producing a blank preview
- Pro controls panel:
  - exposure compensation slider
  - white balance presets: Auto, Daylight, Cloudy, Incandescent, Fluorescent
  - applied to preview and capture through Camera2 interop
  - manual ISO, shutter speed and focus sliders with Auto/Manual switches
  - live luminance histogram sampled from the preview
  - manual focus disables tap-to-focus; manual exposure disables auto exposure
    and flash
  - manual controls stay hidden for camera-extension modes where Camera2
    interop is not reliable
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
- Accessibility:
  - TalkBack descriptions for the preview, recording timer, pause/resume and
    lens buttons
  - decorative focus ring, grid, leveler, scan frame, countdown and screen-flash
    views hidden from accessibility
  - one gallery-card description instead of three duplicate nodes
  - 48dp touch targets for mode, lens, close, Pro and pause/resume controls
  - custom zoom and exposure sliders expose range, state and scroll/set-progress
    accessibility actions
  - dynamic "Pause video recording" / "Resume video recording" labels
- Localization and RTL:
  - new quick-settings, Pro, accessibility and background-recording strings
    translated into German, Spanish, French, Italian, Portuguese (Brazil),
    Japanese, Korean, Simplified Chinese and Russian
  - remaining locales fall back to English
  - camera controls stay left-to-right in RTL locales; the settings chevron is
    auto-mirrored
- Release scaffolding:
  - optional release signing from `keystore.properties` or `AURA_*` environment
    variables, with an unsigned fallback for F-Droid
  - tag/manual release workflow that builds and uploads the unsigned release APK
  - F-Droid metadata sample and release checklist under `docs/`
  - removed the Media3-contributed `ACCESS_NETWORK_STATE` permission, so the
    release manifest has no internet or network-state permission
- Adaptive launcher icon (Aura Camera).

## Not yet implemented

These are the next milestones, in order:

1. **Pixel look preview and video** — move the look into the capture pipeline:
   - CameraX `CameraEffect` shader/LUT for preview and video
   - RAW/JPEG capture with edge enhancement and noise reduction disabled
   - aligned multi-frame HDR/Night fallback
2. **Pro mode follow-ups** - metering modes, focus peaking, a RAW shortcut and
   manual controls inside HDR/Night/Portrait extensions. The ISO, shutter,
   focus and histogram core shipped in 0.9.0.
3. **More modes** — Slow-mo, Hyperlapse, Panorama, Document, Macro and Dual View.
4. **Settings parity** — Camera Assistant equivalents: auto lens switching,
   quick-tap shutter, focus priority, picture softening, timer multi-photo,
   dim screen while recording.
5. **Store listings and release polish** — capture screenshots, make the
   repository public, submit to F-Droid and IzzyOnDroid, verify the reproducible
   build and decide on the final package ID.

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

The debug build grants no permissions automatically. Grant camera and, if you
want audio in videos, microphone when prompted.

**Location privacy:** If you want to keep GPS out of new captures, deny or revoke
Aura Camera’s Location permission in Android Settings. On the current code, the
in-app Save Location switch alone does not reliably prevent location metadata in
new media. Revoking permission does not remove metadata from existing captures.

The [v0.9.0 release](https://github.com/Avithegod2010/aura-camera/releases/tag/v0.9.0)
provides an unsigned APK artifact, not a directly installable update.

Release builds are unsigned unless a keystore is configured. Copy
`keystore.properties.example` to `keystore.properties`, or set
`AURA_KEYSTORE_PATH`, `AURA_KEYSTORE_PASSWORD`, `AURA_KEY_ALIAS` and
`AURA_KEY_PASSWORD`:

```powershell
$env:JAVA_HOME = "E:\Dev\jdk\jdk-17.0.20+8"
.\gradlew.bat :app:assembleRelease
```

See [docs/RELEASE.md](docs/RELEASE.md) for keystore creation, signature
verification, F-Droid metadata and the release checklist.

On a low-memory Windows machine, `gradle.properties` is tuned for an 8 GB system
(1 GB Gradle heap, 2 workers). Increase `org.gradle.jvmargs` if your machine has
more RAM.

Quality checks:

```powershell
$env:JAVA_HOME = "E:\Dev\jdk\jdk-17.0.20+8"
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
# Optional R8 release smoke build; unsigned without a keystore.
.\gradlew.bat :app:assembleRelease
```

GitHub Actions runs the unit tests, lint and a debug APK build on every push and
pull request. The release workflow builds the unsigned APK on `v*` tags and
manual dispatch.

## Project layout

- `app/src/main/java/dev/anish/auracamera/` — app source
- `app/src/main/res/` — layouts, drawables, themes and translations
- `app/src/main/java/dev/anish/auracamera/utils/Haptics.kt` — haptic vocabulary
- `docs/` — release, signing and F-Droid notes
- `fastlane/` — F-Droid/IzzyOnDroid metadata

## Known issues

- **Fixed, pending re-test:** every shutter press crashed the activity from 0.5.0
  onward (`TextureView doesn't support displaying a foreground drawable`). The flash
  scrim now lives on an overlay `View` (`9a8f687`); a still saving to `DCIM` on a real
  device is still the missing proof.
- **Open:** switching from Night back to Photo does not take effect. The tap is
  delivered, the carousel stays on Night, and the log shows a burst of dead-handler
  exceptions as the CameraX extension session tears down. A candidate fix waits
  200 ms after `unbind()` before rebinding (`local/night-to-photo`); it compiles but
  has not been near a device.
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
- Manual Pro controls need on-device verification: ISO/shutter values, the
  diopter focus range, tap-to-focus hand-off and the live histogram should be
  checked on the S26. The histogram is sampled from a 96x96 preview copy, not a
  native sensor histogram.
- Manual exposure turns off auto exposure and flash. Manual controls are hidden
  in HDR/Night/Portrait extension modes because the extension pipeline owns the
  capture request.
- The preview bridge resets its first-frame gate per rebind, but the blur
  removal, SurfaceTexture swap and Activity-finish release still need a
  background/foreground device test.
- The 4:3/16:9 viewfinder and still-capture fix is covered by unit tests,
  but the actual saved photo resolution still needs on-device verification.
- The accessibility pass (TalkBack focus order, slider actions and 48dp targets)
  and RTL layout need an on-device check with TalkBack enabled.
- The new strings are translated into nine major locales; the other locales fall
  back to English until translations arrive.
- The R8 release build is validated by CI but is not yet installed on the phone.
- F-Droid and IzzyOnDroid listings need the repository to be public, screenshots
  and a feature graphic. The screenshots are pending the physical phone.
- The package ID is still `dev.anish.auracamera`; decide on the final ID before
  the first public release.
- Background recording across task removal is **untested**. The service declares
  `stopWithTask="false"`, which should keep it alive after the app is swiped away,
  but nothing has verified that on hardware; a force-stop always ends recording.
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
