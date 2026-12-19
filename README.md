# CallCard

An Android app that shows the contact details you choose (company, job title, notes and more) on a card over the
incoming-call screen. It works with carrier calls and Google Voice calls, including when the phone is locked.

- **Uses your own contacts.** Callers who aren't in your address book show no card.
- **Private.** The app has no internet permission, so your contacts stay on the phone.
- **Leaves your phone app alone.** You still answer and decline calls as usual.
- **Adjustable.** Choose the fields, their order and size, and where the card sits.

Requires Android 14 or newer. It has only been tested on a Pixel 8.

## Install

Download the APK from this repository's **Releases** page and open it on your phone. If there is no release yet,
build it yourself as described below.

On first run, the setup screen explains each permission and links to the right setting. If **Notification access**
is grayed out, tap **App info → ⋮ → Allow restricted settings**.

## Build from source

1. Open this folder in [Android Studio](https://developer.android.com/studio) and wait for the Gradle sync.
2. Connect a phone with USB debugging turned on.
3. Press **Run**.

From a terminal, `.\gradlew assembleDebug` (Windows) or `./gradlew assembleDebug` (Mac and Linux) puts the APK in
`app/build/outputs/apk/debug/`.

## Find your way around

| Path | Contents |
|---|---|
| `app/` | The CallCard app |
| `docs/` | [Specification](docs/SPEC.md), [manual tests](docs/TESTING.md), [release steps](docs/RELEASING.md) and [call detection findings](docs/call-detection-findings.md) |
| `gradle/libs.versions.toml` | Library and plugin versions |
| `tools/call-detection-spike/` | Separate logging app used to research call detection |
| `CHANGELOG.md` | What changed in each version |

The app code is in `app/src/main/java/io/github/creasegumear/callcard/`:

| Package | Job |
|---|---|
| `detect` | Notices incoming calls |
| `data` | Looks up contacts and stores settings |
| `model` | Describes contacts, settings and card lines |
| `overlay` | Draws the card |
| `ui` | Setup and settings screens |

## Troubleshooting

- Run `adb logcat -s CallCard` during a call to see what the app is doing.
- If a required permission is turned off, the status bar at the top of the settings screen turns red.
- After a force stop, open CallCard once. Android blocks the app until you do.

## License

GNU General Public License v3.0. See [LICENSE](LICENSE).
