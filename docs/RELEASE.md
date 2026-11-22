<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

# Releasing Aura Camera

Aura Camera has two supported release paths:

1. **Maintainer-signed APK** for direct distribution and testing.
2. **Unsigned source build** for F-Droid, IzzyOnDroid and reproducible builds.
   F-Droid signs the APK with its own key.

The Gradle release build is unsigned unless a keystore is configured, so the
same source tree works for both paths.

## 1. Version bump

Use the script — it updates both values and creates the changelog stub in one step:

```bash
python scripts/bump-version.py --bump minor        # dry run, prints the plan
python scripts/bump-version.py --bump minor --apply
```

Or set both explicitly:

```bash
python scripts/bump-version.py --version 0.10.0 --code 12 --apply
```

It refuses a versionCode that does not increase, and never overwrites an existing
changelog. By hand, the two values live in `app/build.gradle.kts`:

```kotlin
versionCode = 11
versionName = "0.9.0"
```

Add `fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`. F-Droid and
IzzyOnDroid read that file for the "What's new" section.

## 2. Create a maintainer keystore (once)

Keep the keystore outside the repository and back it up. Losing it means
existing installs cannot be updated.

```bash
keytool -genkeypair -v \
  -keystore aura-release.jks \
  -alias aura \
  -keyalg RSA \
  -keysize 4096 \
  -validity 10000
```

Never commit the keystore, `keystore.properties` or the passwords.

## 3. Configure signing

Either copy `keystore.properties.example` to `keystore.properties`:

```properties
storeFile=release/aura-release.jks
storePassword=...
keyAlias=aura
keyPassword=...
```

`storeFile` is resolved relative to the repository root. Absolute paths also
work.

Or export environment variables (useful for CI):

| Variable | Meaning |
|---|---|
| `AURA_KEYSTORE_PATH` | Path to the `.jks` / `.keystore` file |
| `AURA_KEYSTORE_PASSWORD` | Keystore password |
| `AURA_KEY_PASSWORD` | Key password |
| `AURA_KEY_ALIAS` | Key alias |

`keystore.properties` takes precedence over environment variables. If any value
is missing, the release build is simply unsigned.

## 4. Build

Signed release:

```powershell
$env:JAVA_HOME = "E:\Dev\jdk\jdk-17.0.20+8"
.\gradlew.bat :app:assembleRelease
```

Output:

- signed: `app/build/outputs/apk/release/app-release.apk`
- unsigned: `app/build/outputs/apk/release/app-release-unsigned.apk`

Verify the signature:

```bash
apksigner verify --print-certs app/build/outputs/apk/release/app-release.apk
```

The CI release workflow (`.github/workflows/release.yml`) always builds the
unsigned artifact. It runs on `v*` tags and on manual dispatch. A tag build also
attaches the APK to a GitHub Release.

## 5. F-Droid / IzzyOnDroid

### Make the repository public first

F-Droid and IzzyOnDroid build from source and cannot access a private
repository. Before submitting:

- make `https://github.com/Avithegod2010/aura-camera` public;
- confirm the history and working tree contain no personal data, keystores or
  secrets;
- create a signed tag such as `v0.9.0` at the release commit.

### F-Droid metadata

A sample build recipe lives at `docs/fdroid/dev.anish.auracamera.yml`. Copy it
into the `fdroiddata` repository under `metadata/`, update the `Builds` entry,
`CurrentVersion` and `CurrentVersionCode`, then open a merge request against
<https://gitlab.com/fdroid/fdroiddata>.

Key points:

- F-Droid signs with its own key. Do not expect your maintainer signature to
  match.
- The app has no internet permission, no analytics, no ads and no Google Play
  Services. The release manifest also removes the `ACCESS_NETWORK_STATE`
  permission contributed by Media3, so it carries no network-state permission
  either.
- The `fastlane/` tree supplies the title, short description, full description
  and changelogs.
- Screenshots and a feature graphic are still **pending the physical phone**.
  F-Droid can build and list the app without them, but the listing will look
  unfinished. Add them under
  `fastlane/metadata/android/en-US/images/phoneScreenshots/` and
  `fastlane/metadata/android/en-US/images/featureGraphic.png` when available.
- The release uses `assembleRelease` with R8 and resource shrinking. If a
  reproducible-build check fails, compare the F-Droid APK's `META-INF` and
  resource table before changing the build.

### IzzyOnDroid

IzzyOnDroid can pick up GitHub Releases automatically. Once the repository is
public and release APKs are attached to tags, request inclusion at
<https://gitlab.com/IzzyOnDroid/repo/-/issues>. IzzyOnDroid re-signs the APK with
its own key as well.

### Package ID

The current application ID is `dev.anish.auracamera`. Renaming it after the
first public release changes the app identity and prevents in-place updates.
Decide before submitting to F-Droid.

## 6. Release checklist

- [ ] `versionCode` and `versionName` bumped
- [ ] changelog file added for the new `versionCode`
- [ ] `:app:testDebugUnitTest`, `:app:lintDebug` and `:app:assembleRelease` pass
- [ ] release APK installed and smoke-tested on a device
- [ ] keystore and `keystore.properties` are not staged
- [ ] repository contains no personal data or secrets
- [ ] tag created and pushed (`git tag -s v0.9.0 && git push origin v0.9.0`)
- [ ] GitHub Release contains the APK and changelog
- [ ] repository made public before F-Droid submission
- [ ] screenshots captured before the store listing is considered complete
