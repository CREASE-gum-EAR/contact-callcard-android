# Call detection findings

What Android and Google Voice (GV) actually report during an incoming call, measured on a Pixel 8 on 2026-12-02 with
the logging app in [tools/call-detection-spike](../tools/call-detection-spike/README.md). These results are the basis
for the architecture in [SPEC.md](SPEC.md). Names and numbers from the test calls have been left out.

## Summary

| Question | Result |
|---|---|
| Number for carrier calls | Yes: the second copy of the `PHONE_STATE` broadcast carries it |
| Number for GV app calls | Yes: in the notification's `callPerson` URI |
| GV app calls visible to Telecom | Yes, as self-managed calls |
| Address-book lookup, all fields | 7–45 ms |
| Ringing to card on screen | 0.1–0.75 s carrier, 0.5–1.06 s GV |
| Works after a reboot without opening the app | Yes |
| Overlay from the background without a foreground service | Yes |
| Card over the lock screen | Yes, with `FLAG_SHOW_WHEN_LOCKED` |

## Carrier calls

- Each state change sends `PHONE_STATE` twice: first without the number, then 10–100 ms later with `incoming_number`
  in E.164 format (`+1XXXXXXXXXX`).
- The number is present for saved contacts and unknown numbers.
- Ringing to card took 0.1–0.37 s normally, and 0.73 s on the first call after a reboot.

## Call screening

- With the call-screening role granted, `onScreenCall` fired 0.15–0.35 s before `PHONE_STATE`, including for saved
  contacts.
- Not used: `PHONE_STATE` is fast enough, and taking the role displaces the Pixel's own spam filtering.

## Google Voice app calls

- An incoming call is a notification from `com.google.android.apps.googlevoice` on channel `INCOMING_CALL`, with
  category `call` and `android.callType=1`.
- The number is in `android.callPerson`, URL-encoded: `tel:%2B1XXXXXXXXXX`. Decode it. Stripping it to digits leaves a
  stray `2` from `%2B`.
- After the call is answered, GV posts a separate `callType=2` "Ongoing call" notification, which must be ignored.
- The incoming notification is removed when the call is answered, declined or missed.
- `PHONE_STATE` also fires for these calls, with a null number. That gives one answered or ended signal for both kinds
  of call.
- The card can't appear before GV's notification arrives, which sets the 0.5–1.06 s timing.
- GV's name for a caller can differ from the device contact, so the number is always looked up on the device.

## GV calls forwarded to the carrier number

These arrive as ordinary carrier calls showing the original caller's number.

## Lock screen

A plain overlay was added successfully but stayed hidden behind the lock screen. Two fixes were tested:

- **Overlay with `FLAG_SHOW_WHEN_LOCKED`: works** for carrier and GV calls.
- **A small activity with `showWhenLocked`: doesn't work.** It started but was never visible.

A card 220 px from the top sat mostly under the incoming-call notification, so the app defaults to the middle.

## Not yet tested

- The phone left for several days without the app being opened.
- Force stop. Android is expected to block the app until it is opened again.
