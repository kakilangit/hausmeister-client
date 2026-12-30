# hausmeister-client

Clients of [hausmeister](https://github.com/kakilangit/hausmeister)'s dashboard. This repository shares no code with
it: what a client relies on is the contract in [`contract/`](contract/README.md).

| Folder | What it is |
|---|---|
| `contract/` | the client interface, version 1, copied from one hausmeister commit (`SOURCE`) |
| `core/` | Kotlin Multiplatform: the types of the contract, for Android now and iOS later |
| `android/` | the Android app, not written yet |

`make ci` is what CI runs. It needs a JDK 21 and no Android SDK.
