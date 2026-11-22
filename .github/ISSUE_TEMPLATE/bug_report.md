<!--
SPDX-FileCopyrightText: Aura Camera contributors
SPDX-License-Identifier: Apache-2.0
-->

---
name: Bug report
about: Something in the camera is wrong
labels: bug
---

**What happened**

<!-- What you did, what you expected, what happened instead. -->

**Device**

- Model (e.g. SM-S942B):
- Android version / API level:
- App version (`Settings → About`, or the APK filename):
- Installed from: CI artifact / F-Droid / self-signed / built locally

**Camera specifics**

- Mode (Photo / Video / Portrait / Night / Scan / Pro):
- Camera (front / back / which lens):
- Manual controls in use (ISO, shutter, focus, white balance):

**Logs**

Camera bugs are almost always explained by logcat. Please attach:

```bash
adb logcat -c                      # clear, then reproduce the bug
adb logcat -d > logcat.txt         # and capture afterwards
adb logcat -d -b crash > crash.txt # if the app closed
```

**Anything else**

- Does it happen every time or intermittently?
- Did it work in an earlier version?
