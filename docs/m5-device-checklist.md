# M5 device checklist

Device: Boox Go Color 7 Gen 2, Android 13, firmware 4.3.1. Checked 2026-11-27.

## M5 acceptance

- [x] The user checked search, letter navigation, status settings, and the display while idle, and reported that everything looked good.
- [x] All 38 Android tests passed on the device; unit tests and lint passed locally.
- [x] Search tests cover accent-insensitive matching, renamed and hidden apps, and letter-to-page navigation.
- [x] The status test logs recompositions and checks that repeated values do not cause another recomposition; a changed minute does.
- [x] The user's existing configuration and imported assets remain in place, and rover remains the default home app.

## E-ink rules

- [x] R1: window and app launches retain zero-duration transitions.
- [x] R2: the banned animation API unit test passes.
- [x] R3: controls retain instant press feedback or no indication.
- [x] R4: home and drawer remain fixed pages.
- [x] R5: the focused search field has no visible blinking cursor, verified by comparing images and idle draw counts.
- [ ] R6: menus and confirmations remain in-composition. Android's document picker and text-selection controls use system windows; the user chose to retain standard text selection.
- [x] R7: status receivers are active only while resumed; tests check unchanged battery and minute values do not recompose the status line.
- [x] R8: the bottom search field is above the keyboard and uses its final inset rather than intermediate animation frames.
- [x] R9: the splash theme remains unchanged.
- [x] R10: the default appearance remains flat and high-contrast.
