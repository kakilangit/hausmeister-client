# Design

- Platform: mobile
- Theme: `fineline` 0.2.0

The app follows the system's light or dark and its font size, takes no colours from the wallpaper and keeps its content
inside the insets. The code for these values is `android/src/main/kotlin/io/github/kakilangit/hausmeister/android/ui/theme/Theme.kt`.

## Colours

| token | light | dark |
|---|---|---|
| background | #faf6ef | #1c1916 |
| surface | #f1e9dd | #241f1a |
| raised | #fffdf8 | #2d2721 |
| control | #e2d8c8 | #38312a |
| border | #e4dacb | #3a332c |
| text | #2b2118 | #f4eee5 |
| text_muted | #6f6050 | #a2968a |
| accent | #e08e3c | #f2a65a |
| accent_text | #ffffff | #241a0d |
| error | #b2402e | #ff8a7a |
| ok | #2f7a46 | #8fd6a0 |
| info | #2f5f8f | #8fc1ff |

## Sizes

| what | values |
|---|---|
| corner radius | 8, 12, 16 dp |
| text | 12, 14, 16, 22 sp |
| row height | 48 dp |
| control height | 44 dp |
| gaps | 4, 8, 16 dp |
| chip border | 2 dp |
