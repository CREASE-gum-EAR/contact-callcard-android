# Manual tests

Incoming calls can't easily be simulated, so these are done by hand before each release.

**You need:** every setup item granted, a saved contact with a company, job title and note to call you from, and a
phone that isn't in your contacts. Uninstall the call detection spike first, or two cards will appear.

| # | Setup | Call | Expected |
|---|---|---|---|
| 1 | Unlocked | Saved contact → carrier number | Card within 1 second of ringing, chosen fields in chosen order, no GV badge |
| 2 | Locked, screen off | Saved contact → carrier number | Card over the lock-screen ring screen |
| 3 | Unlocked | Unknown number → carrier number | No card |
| 4 | GV set to forward to the carrier number | Saved contact → GV number | Same as test 1 |
| 5 | GV app calling over Wi-Fi or data, unlocked | Saved contact → GV number | Card with the "via Google Voice" badge |
| 6 | Same as test 5, locked | Saved contact → GV number | Card over the lock screen, with badge |
| 7 | Any | Three calls from a saved contact: answer, decline, let it ring out | Card disappears each time |
| 8 | Card in its default position | Saved contact | Answer and decline stay visible and work |
| 9 | Any | Saved contact | Drag moves the card, tap shrinks and expands it, long-press dismisses it |
| 10 | Card was dragged in test 9 | Saved contact | Card appears where you left it. **Reset** in settings returns it to the preset |
| 11 | Phone restarted, CallCard not opened | Saved contact → carrier number | Card appears |
| 12 | CallCard not opened for 3 or more days | Saved contact → carrier number, then GV number | Cards appear |
| 13 | Two separate contacts share a number, one has a company | Call from that number | One card with both names, the company and a "2 contacts combined" badge |
| 14 | Settings changed: fields, order, labels, size, position, theme | Test card, then a real call | Both match the settings |
| 15 | Test card | Type a saved number, then an unknown one | Card for the first, a "Not in your contacts" message for the second |

If something fails, note the time and run `adb logcat -s CallCard` while repeating it.
