# AGENTS.md

Rules for agents working in this repository. These are requirements. **[CI]** means `make ci`
fails on a breach; everything else is checked by you and the reviewer.

This repository is public: no machine names, addresses, local paths, plan text or secrets in any
file, commit message or pull request.

## Git and delivery

- Never push to `main`. Branch, pull request, CI green on the head commit, squash merge.
- The owner merges every pull request: no auto-merge.
- Commit messages are one line, imperative. No attribution and no mention of any AI tool or model
  in commits, pull request titles or descriptions.
- A pull request title is `type(scope): description`. `feat` releases a minor version, `fix`, `perf`
  and `security` a patch, `!` is breaking; other types release nothing. [CI]
- Each client has its own version. Versions and `CHANGELOG.md` are generated; never edit them by
  hand. Merging a release pull request deploys and needs the owner's yes. No release carries an APK.
- After a change to `core/`, `contract/` or `gradle/libs.versions.toml`, run `make stamp` and commit
  every `<client>/core.stamp`. [CI]
- One logical change per pull request, about 400 changed lines at most, tests and generated files aside.

## Layout

- `contract/` is a copy from one hausmeister commit, named in `SOURCE`. Update it as a whole from a
  newer commit; never edit the document here. The README's example machine name stays `machine.example`.
- `core/` is Kotlin Multiplatform: types, rules and ports (interfaces), no platform code. A type the
  contract describes is written by hand from the OpenAPI document, and a test compares them. [CI]
- A client is a folder of adapters over core's ports, with a `version.txt`: `android/` now,
  `ios/` and `web/` when they exist. A new client also gets an entry in `release-please-config.json`
  and `.release-please-manifest.json`.

## Kotlin

- `commonMain` uses no `java.*` and no `android.*`, so iOS can use it. [CI: compiled for a
  platform without Java]
- `explicitApi()`, warnings are errors, ktlint and detekt (with type resolution in `core/`). [CI]
- No `!!` [CI], no unchecked cast, no `lateinit`, `error()`, `require` or `throw` on a path working
  code can reach. Failures are sealed results; no exception crosses a port.
- A `when` over a sealed type or enum lists every case, without `else`. [CI]
- An enum read from the wire has an `Unknown` value, chosen in its serializer. Responses are read
  with `InterfaceJson`, which ignores unknown fields.
- A limit on everything that waits, grows or retries.
- Functions of at most 200 lines, complexity 15. [CI]
- An opt-out is `@Suppress("Rule")` on the smallest declaration, with the reason. No baseline file.
- Every version is pinned in `gradle/libs.versions.toml`, stable releases only; every dependency has
  a reason. The wrapper keeps `distributionSha256Sum`.

## Tests

- Tests are named after the guarantee, run against fakes, and are shown to fail once.

## Commands

`make help` lists them: `fmt`, `lint`, `test`, `screenshots`, `build`, `stamp`, `ci`. They need a JDK 21 and an Android SDK.

Colours and sizes are written only in `android/`'s `ui/theme/Theme.kt`, with the values of `DESIGN.md`. A change to a screen
is looked at in `android/build/screenshots/` before it is merged; no picture goes into git.

Android lint runs with warnings as errors. detekt reads the Android sources without type resolution, with
`config/detekt/android.yml` laid over the shared rules.
