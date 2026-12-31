# hausmeister-client

Clients of [hausmeister](https://github.com/kakilangit/hausmeister)'s dashboard. This repository shares no code with
it: what a client relies on is the contract in [`contract/`](contract/README.md).

| Folder | What it is |
|---|---|
| `contract/` | the client interface, version 1, copied from one hausmeister commit (`SOURCE`) |
| `core/` | Kotlin Multiplatform: the types of the contract, for Android now and iOS later |
| `android/` | the Android app: so far one empty screen, with its theme (`DESIGN.md`) |

`make ci` is what CI runs. It needs a JDK 21 and an Android SDK with `platforms;android-37.2`, found through
`ANDROID_HOME` or in the usual places.

`make apk` builds the minified release APK, signed with a key named in the environment
([`android/README.md`](android/README.md)).

`make screenshots`, part of `make ci`, draws each screen in light and dark on the JVM (Roborazzi on Robolectric, at
API 37, no emulator) into `android/build/screenshots/<screen>-<light|dark>.png`. With `HAUSMEISTER_EVIDENCE` set to a
folder, the pictures are copied there.
