# M2 device checklist

Device: Boox Go Color 7 Gen 2, Android 13, firmware 4.3.1. Checked 2026-11-27.

## M2 acceptance

- [x] Unit tests cover pinned-page reflow and the perpendicular paging axis.
- [x] Pin seven apps and verify they occupy two pages. ADB drove the app's own menus and confirmed the saved page contents; the user checked the display.
- [x] Swipe and tap page dots to switch between pages. The user confirmed both work.
- [x] Long-press an item and dismiss its menu without visible animation. The user confirmed this and reviewed the updated panel.
- [x] Hide an app and restore it through Hidden apps. The device check restored the app afterward.
- [x] Remove the seven temporary test pins after the check.

## E-ink rules

- [x] R1: the user observed no app-launch or window animation in M1; the M2 menus are drawn in the existing window.
- [x] R2: the banned animation API unit test passes.
- [x] R3: press feedback is an immediate inversion with no ripple; the device test checks press and release.
- [x] R4: home and drawer use fixed pages without scrolling.
- [ ] R5: verify the search cursor when search is added in M5. The rename field uses a transparent cursor.
- [x] R6: item menus and rename are in-composition overlays.
- [ ] R7: measure clock and battery updates when the status line is added in M5.
- [ ] R8: verify keyboard-driven search reflow when search is added in M5.
- [x] R9: the user confirmed the M1 cold start has no animated splash; the splash theme is unchanged.
- [x] R10: default panels are flat and opaque, with black text on white.

The physical buttons initially sent volume keys. The user selected page-turning in rover's BOOX per-app settings and confirmed paging worked. A subsequent test runner uninstall may have reset that BOOX setting; rover itself still handles page-up and page-down.
