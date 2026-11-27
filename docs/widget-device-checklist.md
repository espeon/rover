# Widget device checklist

Device: Boox Go Color 7 Gen 2, Android 13, firmware 4.3.1. Checked 2026-11-27.

- [x] The user checked the widget on the home screen, its spacing relative to pinned apps, the left padding for the placement just above the app list, and text alignment for left, right, and center pinned sides.
- [x] Unit tests and lint passed. All 49 Android tests passed on the device for the initial widget; 24 focused widget and home checks passed after the placement and padding changes. The six alignment checks passed on the final app build; the longer run was stopped after the device returned to the home screen. All 30 focused checks passed on the emulator.
- [x] Tests cover widget placement, alignment, transparent background, independent text sizes, pinned positions, page dots, and avoiding overlap when space is limited.
- [x] The widget shares the existing minute and battery update state. Tests check unchanged values do not cause another redraw, and an emulator check confirmed live battery changes with the status line off.
- [x] Version 1 configurations and `.rover` backups migrate to version 2 without discarding pins, settings, or asset references. The user's existing configuration and assets were retained on device.
- [x] The widget is built into rover; no third-party widgets or animations were added. There is only one widget, so cycling controls are not shown.
