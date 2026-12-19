# Call detection spike

Throwaway logging app that recorded what Android and Google Voice report during a call. It is a separate project and not
part of CallCard. The results are in [call-detection-findings.md](../../docs/call-detection-findings.md). Keep it for
investigating again if an Android or Google Voice update breaks detection.

**Its log contains real names and phone numbers. Don't commit it.**

It also runs two early risk checks: whether an overlay can be shown from the background with
no foreground service, and whether it draws over the lock-screen ring UI.

## What each piece tests

| File | Spike | What it logs |
|---|---|---|
| `PhoneStateReceiver` | 1a | Every `PHONE_STATE` broadcast: state, whether `EXTRA_INCOMING_NUMBER` is present and its value, then a contact lookup with timings |
| `ScreeningService` | 1b (optional) | `onScreenCall` number and verification status. Only runs if you grant the call-screening role |
| `NotifListener` | 2, 3 | Full dump of every Google Voice and Pixel Phone notification (extras, actions, category, CallStyle `Person`), plus any `category=call` notification from any app |
| `CallStateProbe` | 3 | Attached to every event: telephony state, `TelecomManager.isInCall` / `isInManagedCall`, audio mode |
| `ContactProbe` | priority | How long `PhoneLookup` and the Data-table query take, and which mimetypes the contact has |
| `OverlayProbe` | risk check | Shows a plain test card on ring, hides it on answer, hang-up, tap, or after 45 s |
| `BootReceiver`, `SpikeApp` | reboot | "boot" and "process started" lines show cold starts and post-reboot behavior |

## Build and install

1. Install Android Studio. Open the `tools/call-detection-spike` folder. Let it sync; accept the Gradle/AGP upgrade suggestions if offered.
2. On the Pixel: Settings → About phone → tap Build number 7 times → Developer options → turn on USB debugging.
3. Connect the phone, then press **Run** in Android Studio. Or from a terminal in that folder:

   ```
   gradle wrapper        # one time, only needed for command-line builds
   ./gradlew installDebug
   ```

4. Open **CallCard Spike** and tap **Fix** on each red row. The call-screening role is optional (see below).

If **Notification access** is grayed out: Settings → Apps → CallCard Spike → ⋮ → **Allow restricted settings**, then try again.

> **Call-screening role warning:** only one app can hold it. Granting it to the spike may turn off the Pixel's own Call Screen and spam filtering until you give the role back (Settings → Apps → Default apps → Caller ID & spam app). Skip it unless 1a turns out unreliable.

## Test calls to make

Tap **Add marker** before each test so the log is easy to split up.

1. **Carrier, saved contact**, phone unlocked. Let it ring a few seconds, then answer. Then hang up.
2. **Carrier, saved contact**, phone locked with the screen off. Does the test card appear over the lock-screen ring UI?
3. **Carrier, unknown number**: check that no number lookup crashes or misbehaves.
4. **Google Voice number → forwarded to carrier**, from a saved contact.
5. **Google Voice app over Wi-Fi** (turn mobile data off or use airplane mode + Wi-Fi), from a saved contact. Once unlocked, once locked.
6. **Missed call**: let one ring out without answering. The card should hide on idle.
7. **After a reboot**, without opening the app: repeat test 1, then check the log for `boot` and `process started`.
8. **After force-stop**: Settings → Apps → CallCard Spike → Force stop, then repeat test 1. Expected: nothing fires until the app is opened again. That's normal Android behavior; worth confirming.

## Getting the log out

- **Share log** in the app sends it to email, Drive, etc. Or
- Watch live: `adb logcat -s CallCardSpike`, or
- Pull the file: `adb shell run-as com.callcard.spike cat files/spike.log > spike.log`

## Questions the log should answer

- **1a:** Does each ring produce two `PHONE_STATE` broadcasts, one with the number? How fast after ring?
- **Speed:** How many ms do `phoneLookup` and the data query take? Is the overlay shown well under 1 s?
- **2:** Does the GV incoming-call notification carry a number (in `android.callPerson` URI, title or text), or only a name?
- **3:** During a GV Wi-Fi call, is `telecom.inCall=true` with `managed=false` (GV is in Telecom as self-managed), or does Telecom not see it at all?
- **Risk:** Did `addView` succeed from the background? Did the card show on the lock screen? Did it ever get hidden by the system?
