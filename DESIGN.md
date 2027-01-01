# Design

- Platform: mobile
- Theme: `fineline` 0.2.0
- Variant: `takara`
- Modes: light, dark (follows the system)

The app is a ledger read on a phone: warm paper, one amber accent, each thing in its own card, and the state always as a
word with a colour beside it. It follows the system's light or dark and its font size, takes no colours from the
wallpaper and keeps its content inside the insets. The code for these values is `android/.../ui/theme/`.

## Colours (takara)

| token | light | dark | used for |
|---|---|---|---|
| background | #faf6ef | #1c1916 | the window |
| surface | #f1e9dd | #241f1a | cards in dark, the segmented track in light |
| raised | #fffdf8 | #2d2721 | cards and the action bar in light, the chosen segment |
| control | #e2d8c8 | #38312a | progress track; chips at 55 % |
| border | #e4dacb | #3a332c | 1 dp hairlines |
| text | #2b2118 | #f4eee5 | words |
| text_muted | #6f6050 | #a2968a | labels, places, ages |
| accent | #e08e3c | #f2a65a | the primary button, the `yours` tone |
| accent_text | #241a0d | #241a0d | words on accent |
| error | #b2402e | #ff8a7a | deny, failures, the `trouble` tone |
| ok | #2f7a46 | #8fd6a0 | done tasks, the `done` tone |

## Extras (not in the theme)

| token | light | dark | used for |
|---|---|---|---|
| info | #2f5f8f | #8fc1ff | the `running` tone |
| accent_ink | #9a5a14 | #f2a65a | accent used as words: links, keywords |
| code_background | #f3ecdf | #1c1916 | code blocks and key/value blocks |

## Overrides

- `accent_text` light is #241a0d, not #ffffff: white on the amber is about 2.6:1, the dark brown about 6.5:1.

## State tones

A tone is a colour, never the only cue. A soft fill is the tone at 14 % alpha, with `text` on it.

| tone | colour | plan status |
|---|---|---|
| yours | accent | planned |
| running | info | ready, in-progress, in-review |
| trouble | error | blocked |
| done | ok | done |
| quiet | text_muted | any other word |

## Type (sp; the system's sans and monospace)

| role | size / line | weight | used for |
|---|---|---|---|
| title | 22 / 28 | 600 | a screen's or plan's title |
| heading | 16 / 24 | 600 | card, section and item titles |
| body | 14 / 20 | 400 | text |
| meta | 12 / 16 | 400 | places, ages, counts, chips |
| label | 12 / 16 | 600, +0.6 sp, upper case | group and field labels |
| code | 13 / 20 | mono | inline code |
| block | 12 / 18 | mono | code and key/value blocks |

## Space and shape (dp)

| what | values |
|---|---|
| gaps | 4, 8, 12, 16 |
| screen margin | 16 |
| card padding | 16 sides |
| between cards | 8 |
| corner radius | 8 (chip), 12 (block inside a card), 16 (card), 24 (sheet top), full (pill, button, segment) |
| row and tappable height | at least 48; buttons 48 |
