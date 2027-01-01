# Android

The app, for Android 17 (API 37) only: Jetpack Compose with Material 3 over `core/`. It pairs the phone with one machine,
shows what needs the owner, what runs now and what happened, and opens a plan to read it, approve it, ask for changes or deny it. It lists the build queue and every plan, and
puts a queued plan first, holds it or releases it.
The theme is `ui/theme/Theme.kt`, the only place with colours and sizes; the screenshot tests draw the screens.
`build-logic/` holds what the build script computes, with its tests.

`pairing/` takes the dashboard link and the pairing code, asks for local network access, pairs, and forgets the
machine again.

`items/` is the list and the plan, side by side on a wide screen: read when in front or pulled down, never stored.

`plans/` is the Plans tab: the queue in the server's order, then every plan.

`plan/` is a plan as a page. A section is shown as formatted text, or as plain text when the renderer could leave out
part of it (`mustBePlain`). A link asks before it opens, and only `https://` opens.

`notify/` checks every 15 minutes, at the earliest, while paired, and posts a notification for what newly needs the
owner. There is no push service; a failed check is quiet.

`sign/` answers a plan, or orders the queue, with one signed command; its unlock (`PromptSigner.kt`) is proven on a phone.

`net/` is core's `Transport`: https only. A link is `https://<host>[:port]/#<token>`, trusted by the system's
certificate store, or `https://<host>[:port]/#<token>~<pin>` for a machine with a certificate of its own, a LAN one say:
`<pin>` is the SHA-256 of that certificate, 64 lowercase hex. Only that certificate is then trusted, nothing is installed
or confirmed on the phone, and the certificate must still name the host. A new certificate needs the new link. `keep/` holds the link and device, encrypted with a Keystore key in a file no
backup reads, and the signing key, which needs a screen lock and the owner for each use. The tests use fakes: the
Keystore does not run on the JVM, so what calls it (`AndroidKeys.kt`) is proven on a phone.

`make build` writes the debug app to `build/outputs/apk/debug/`.

`make apk` writes the release app, minified and shrunk by R8, to `build/outputs/apk/release/`. It publishes nothing. The
key is named in `HAUSMEISTER_ANDROID_KEYSTORE` (a path, relative to the repository), `HAUSMEISTER_ANDROID_KEY_ALIAS`,
`HAUSMEISTER_ANDROID_STORE_PASSWORD` and `HAUSMEISTER_ANDROID_KEY_PASSWORD`. With all four set the APK is signed,
verified with `apksigner`, and its path and certificate digest are printed; with none it is unsigned and said to be so;
with some it fails and names what is missing. `sh scripts/apk_test.sh` proves this with a throwaway key. Unit tests do not
run through R8: serialization in the minified app is proven on a phone before the first release.

`version.txt` and `CHANGELOG.md` are written by release-please. `versionName` is that version and `versionCode` is
`major*1000000 + minor*1000 + patch`, unset while the version is `0.0.0`. `core.stamp` is written by `make stamp`:
it changes whenever `core/`, `contract/` or the version catalogue does, so a shared change is released here.
