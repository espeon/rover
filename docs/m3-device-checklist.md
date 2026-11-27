# M3 device checklist

Device: Boox Go Color 7 Gen 2, Android 13, firmware 4.3.1. Checked 2026-11-27.

## M3 acceptance

- [x] Config defaults, round-trip, page reflow, recovery from corrupt files, failed writes, and newer-version protection pass unit tests.
- [x] Long-press empty home space to open settings. Layout, Drawer, Colors, Input, and Apps are available.
- [x] The user checked pinned side, drawer columns, and physical page-key capture on the boox and reported that the settings work without a restart or visible animation.
- [x] Instrumented checks cover live home layout updates, drawer settings, color swatches, renaming, key-capture conflicts, page dots, icon-only accessibility, and press feedback.
- [x] Existing pins, app names, and unedited config fields survive changes. The user's settings were left in place.
- [ ] Search and letter-index controls are deferred to M5 with their features, as agreed. Full-refresh controls arrive with the M6 implementation.

## E-ink rules

- [x] R1: settings opens and closes with zero-duration window transitions.
- [x] R2: the banned animation API unit test passes.
- [x] R3: foundation controls use instant press inversion or no indication, with no ripple.
- [x] R4: home and drawer are paged; settings sections and menus fit without scrolling on this device.
- [ ] R5: verify the search cursor when search is added in M5. Rename and color fields use transparent cursors.
- [x] R6: choices and key capture are in-composition overlays.
- [ ] R7: measure status updates when the status line is added in M5.
- [ ] R8: verify search keyboard reflow when search is added in M5. Settings uses adjustNothing.
- [x] R9: the M1 splash theme is unchanged.
- [x] R10: default surfaces remain flat black and white.

With rover's BOOX per-app side-button setting set to page-turning, the user captured Android page-down (93) and page-up (92).
