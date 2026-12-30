# Android

The app, for Android 17 (API 37) only: Jetpack Compose with Material 3 over `core/`. So far it pairs the phone with one machine.
The theme is `ui/theme/Theme.kt`, the only place with colours and sizes; the screenshot tests draw the screens.
`build-logic/` holds what the build script computes, with its tests.

`pairing/` takes the dashboard link and the pairing code, asks for local network access, pairs, and forgets the
machine again.

`net/` is core's `Transport`: https only. `keep/` holds the link and device, encrypted with a Keystore key in a file no
backup reads, and the signing key, which needs a screen lock and the owner for each use. The tests use fakes: the
Keystore does not run on the JVM, so what calls it (`AndroidKeys.kt`) is proven on a phone.

`make build` writes the debug app to `build/outputs/apk/debug/`.

`version.txt` and `CHANGELOG.md` are written by release-please. `versionName` is that version and `versionCode` is
`major*1000000 + minor*1000 + patch`, unset while the version is `0.0.0`. `core.stamp` is written by `make stamp`:
it changes whenever `core/`, `contract/` or the version catalogue does, so a shared change is released here.
