# CallCard specification

## Goal

When a call comes in, show a card over the stock Phone app's incoming-call screen with the contact fields the user
chose. It must work for carrier calls and Google Voice (GV) calls. The app is sideloaded, not published on the Play
Store.

**Priority:** show caller info from the on-device address book as quickly and reliably as possible. That comes before
every other feature.

## Non-goals

- Replacing the default dialer or implementing `InCallService`.
- Answer and decline buttons. The stock Phone app handles call controls.
- A spam database or online lookup.
- Any card, number display or location lookup for numbers that aren't in contacts.

## Platform

- Kotlin. Jetpack Compose for the app's screens, plain Views for the card so it draws quickly.
- Android 14 (API 34) or newer. Tested on a Pixel 8.
- No internet permission. Everything stays on the device.

## Architecture

The reasons behind these choices are in [call-detection-findings.md](call-detection-findings.md).

### Call detection

`CallDetector` receives calls from two sources and ignores a repeat of the same number within 3 seconds.

- **Carrier:** a manifest-registered `PHONE_STATE` receiver. Use the `RINGING` broadcast that carries a number.
- **Google Voice:** a `NotificationListenerService`. React only to package `com.google.android.apps.googlevoice`,
  `category=call`, `android.callType=1` (incoming). The number is the URL-decoded `android.callPerson` URI.
- **Dismissal:** `PHONE_STATE` `OFFHOOK` or `IDLE`, which fires for both kinds of call, or removal of the GV
  notification.
- **No `CallScreeningService`.** It isn't needed and would displace the Pixel's spam filtering.

### Contact lookup

- `ContactResolver` finds the number with `PhoneLookup`, then reads the contact's rows from the `Data` table.
- Names come from the device address book, not from Google Voice, because the two can differ.
- Separate contacts sharing a number are merged: each field lists every distinct value.

### Card

- A `TYPE_APPLICATION_OVERLAY` window added directly from the receiver or listener, with no foreground service. Add
  one only if long-idle testing shows failures.
- The window must set `FLAG_SHOW_WHEN_LOCKED`, or Android hides it on the lock screen.
- As wide as its contents, up to the screen width.
- Drag to move (the spot is remembered), tap to shrink to a pill, long-press to dismiss.
- Hides on answer, hang-up, or after 60 seconds.

### Settings

Stored with DataStore.

- Fields: on or off, order, label, text size, and a maximum number of lines.
- Contact photo and "via Google Voice" badge.
- Position: top, middle or bottom, and left, center or right. The default is middle and center, because the
  incoming-call notification covers the top and the answer controls are at the bottom.
- Theme: system, light or dark.
- Test card for a picked contact or a typed phone number.

### Permissions

The setup screen explains and links to each one, and shows whether it is granted: contacts, phone, call log, display
over other apps, notification access, unrestricted battery and notifications.

## Acceptance criteria

- Carrier call from a saved contact: the card appears within 1 second of ringing, with the chosen fields in the chosen
  order.
- GV call forwarded to the carrier number: same result.
- GV call through the Google Voice app: the card appears with the GV badge.
- Number not in contacts: no card.
- The card doesn't block the answer and decline controls in its default position, and disappears when the call is
  answered or ends.
- Works with the screen locked.
- Still works after a reboot, and after the app hasn't been opened for days.

[TESTING.md](TESTING.md) has a manual test for each of these.
