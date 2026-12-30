# Android

The app, for Android 17 (API 37) only: Jetpack Compose with Material 3 over `core/`. It pairs the phone with one machine,
shows what needs the owner, what runs now and what happened, and opens a plan to read it, approve it or ask for changes.
The theme is `ui/theme/Theme.kt`, the only place with colours and sizes; the screenshot tests draw the screens.
`build-logic/` holds what the build script computes, with its tests.

`pairing/` takes the dashboard link and the pairing code, asks for local network access, pairs, and forgets the
machine again.

`items/` is the list and the plan, side by side on a wide screen: read when in front or pulled down, never stored.

`notify/` checks every 15 minutes, at the earliest, while paired, and posts a notification for what newly needs the
owner. There is no push service; a failed check is quiet.

`sign/` answers a plan with one signed command; its unlock (`PromptSigner.kt`) is proven on a phone.

`net/` is core's `Transport`: https only. `keep/` holds the link and device, encrypted with a Keystore key in a file no
backup reads, and the signing key, which needs a screen lock and the owner for each use. The tests use fakes: the
Keystore does not run on the JVM, so what calls it (`AndroidKeys.kt`) is proven on a phone.

`make build` writes the debug app to `build/outputs/apk/debug/`.

`version.txt` and `CHANGELOG.md` are written by release-please. `versionName` is that version and `versionCode` is
`major*1000000 + minor*1000 + patch`, unset while the version is `0.0.0`. `core.stamp` is written by `make stamp`:
it changes whenever `core/`, `contract/` or the version catalogue does, so a shared change is released here.
