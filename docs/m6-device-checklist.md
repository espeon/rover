# M6 device checklist

Device: Boox Go Color 7 Gen 2, Android 13, firmware 4.3.1. Checked 2026-11-27.

## M6 acceptance

- [x] The user exported a backup to Downloads, reset rover, imported everything, and reported that the restored home looked good.
- [x] The exported archive passed its integrity check and matched a separate pre-reset copy of the configuration, font, and background image.
- [x] The restored configuration and asset contents matched the export. Asset paths may change during import to avoid overwriting existing files.
- [x] Tests cover theme-only restore, the reset confirmation, missing assets, corrupt or truncated archives, path traversal, newer versions, failed writes, and concurrent config updates. Unit tests and lint passed; all 40 Android tests passed on the device.
- [x] The temporary refresh test app was removed. The `.rover` export remains in Downloads.

## Refresh support

- [x] The generic build uses a no-op refresher and defaults to no forced refresh.
- [ ] Onyx SDK full refresh is unavailable on this firmware with rover's target SDK. SDK 1.1.11 selected the generic device implementation; SDK 1.3.7 detected the device but Android denied access to the hidden refresh method. No Onyx flavor is included.

## E-ink rules

- [x] R1: window and app launches retain zero-duration transitions.
- [x] R2: the banned animation API unit test passes.
- [x] R3: controls retain instant press feedback or no indication.
- [x] R4: home and drawer remain fixed pages.
- [x] R5: search retains its non-blinking cursor behavior.
- [ ] R6: rover's backup choices and reset confirmation use in-composition panels. Android's document picker and text-selection controls use system windows; the user chose to retain standard text selection.
- [x] R7: backup work runs only when requested; the status receiver behavior is unchanged.
- [x] R8: search continues to use the keyboard's final inset.
- [x] R9: the splash theme remains unchanged.
- [x] R10: the default appearance remains flat and high-contrast.
