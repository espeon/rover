# M1 device checklist

Run on the Boox Go Color 7 Gen 2. Record firmware, date, and any failures when this checklist is completed. Visual behavior must be checked on the device; an emulator or screenshot cannot show e-ink refresh behavior.

## M1 acceptance

- [x] Select rover as the default home app in Android settings. If the firmware does not expose that choice, use `adb shell cmd package set-home-activity vg.nat.rover/.HomeActivity`. Record which method worked.
- [x] From home, swipe up to open the app drawer. Verify the grid is alphabetical and does not scroll.
- [x] Use each physical page-turn button to move between drawer pages. Record the keycodes if they differ from page up (92) and page down (93).
- [x] Swipe horizontally over an app to change pages without launching the app.
- [x] Tap an app and return home. Verify the drawer is closed. Press Home with the drawer open and verify it closes.
- [x] Observe that opening, paging, launching and returning show no animation, ripple, or scrolling.
- [ ] Restore the previous default home app if desired.

## E-ink rules

- [x] R1: no window or app-launch transitions are visible.
- [x] R2: the banned Compose animation API unit test passes.
- [x] R3: no ripple or other Material motion appears on press.
- [x] R4: home and drawer do not scroll.
- [ ] R5: no blinking cursor. Search is not present in M1; check when it is added.
- [ ] R6: no system dialog or popup is used by rover. Menus are not present in M1; check when they are added.
- [ ] R7: no idle redraws are visible. Clock and battery are not present in M1; measure their updates when added.
- [ ] R8: no keyboard-driven reflow. Search is not present in M1; check when it is added.
- [x] R9: cold-start rover and verify there is no splash animation.
- [x] R10: default visuals are flat black and white, with no shadows or gradients.

## Device findings

- Firmware: `2026-11-13_15-37_4.3.1-rel_1113_12291938f` (Android 13, build 682).
- Date: 2026-11-27.
- Home selection method: selected by the user in device settings; ADB confirms rover is the resolved home activity.
- Page-button keycodes: the buttons sent Linux `KEY_VOLUMEUP` and `KEY_VOLUMEDOWN` in the current device configuration. Rover listens for Android page up/down only, per the user's choice. The user set the per-app side-button option to page-turning and confirmed both physical buttons work.
- Refresh mode: not yet recorded.
- Results: the user reported no animations, animated splash, or ripple. ADB input opened the drawer, moved between pages with a page-down key and a swipe, launched Calculator, and returned to rover. The user confirmed that physical paging works after changing the BOOX setting. ADB confirmed Home returns to rover with the drawer closed.
