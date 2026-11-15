<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

# F-Droid and IzzyOnDroid notes

This folder is documentation and scaffolding only. It is **not** an active
F-Droid repository.

## Before submitting

1. Make the GitHub repository public.
2. Confirm the history and working tree contain no keystores, passwords or
   personal data.
3. Create and push a signed tag for the release, for example `v0.9.0`.
4. Make sure `fastlane/metadata/android/en-US/` has the listing text and a
   changelog named after the `versionCode`.
5. Capture phone screenshots and a feature graphic (see below).

## F-Droid

The sample recipe is `dev.anish.auracamera.yml`. Copy it into the `fdroiddata`
repository under `metadata/`, update `Builds`, `CurrentVersion` and
`CurrentVersionCode`, then open a merge request.

F-Droid builds the source and signs the APK with its own key. The Gradle build
falls back to an unsigned release when no keystore is configured, which is
exactly what F-Droid needs.

The extra Maven repository in the recipe points at the CameraX Aperture
snapshot used by `settings.gradle.kts`. Keep it in sync if that dependency
changes.

## IzzyOnDroid

IzzyOnDroid can follow GitHub Releases. Once the repository is public and tag
builds attach an APK, request inclusion at
<https://gitlab.com/IzzyOnDroid/repo/-/issues>.

## Screenshots

Screenshots are **pending the physical phone**. When it is available, capture:

- Photo mode with the 4:3 viewfinder
- Photo mode with the 16:9 viewfinder
- Quick settings sheet
- Pro controls sheet
- Video recording with the red duration pill
- Settings screen

Place them at:

```text
fastlane/metadata/android/en-US/images/phoneScreenshots/1.png
fastlane/metadata/android/en-US/images/phoneScreenshots/2.png
...
fastlane/metadata/android/en-US/images/featureGraphic.png
```

Use PNG, portrait phone screenshots, and no personally identifying information
(location, notifications, faces, file names). F-Droid can build without images,
but the listing looks unfinished until they exist.
