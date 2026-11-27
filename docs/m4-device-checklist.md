# M4 device checklist

Device: Boox Go Color 7 Gen 2, Android 13, firmware 4.3.1. Checked 2026-11-27.

## M4 acceptance

- [x] The user tried the layout size controls, imported a font and a background image, and reported that the appearance and redraws looked good.
- [x] Android tests confirm a removed or corrupt font falls back to the system font and an invalid image is rejected without leaving a partial file.
- [x] Android tests check original, grayscale, monochrome, custom images, and the monochrome fallback using real Android drawables. Five of 28 installed launcher activities exposed a monochrome layer during the device check.
- [x] Background tests cover fit, fill, caching, posterization, missing files, and showing the processed image. A cold launch with the user's image completed successfully.
- [x] Font and image imports were also exercised through Android's document picker on an emulator.
- [x] Temporary files placed in Downloads for the check were removed. Imported assets and the user's selected settings remain in rover.

## E-ink rules

- [x] R1: window and app launches retain zero-duration transitions.
- [x] R2: the banned animation API unit test passes.
- [x] R3: controls use instant press feedback or no indication, without ripple.
- [x] R4: home and drawer remain fixed pages; settings sections fit without scrolling on the target device.
- [ ] R5: verify the search cursor when search is added in M5.
- [x] R6: app menus and settings use in-composition panels; Android's document picker is used for file imports.
- [ ] R7: measure status updates when the status line is added in M5. Background processing runs off the UI thread and the processed image is cached.
- [ ] R8: verify keyboard-driven search reflow when search is added in M5.
- [x] R9: the M1 splash theme is unchanged.
- [x] R10: the default appearance remains flat and high-contrast.
