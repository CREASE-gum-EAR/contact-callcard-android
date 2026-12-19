# Making a release

A release has three parts: a **version number** in the code, a Git **tag** marking the exact commit, and a
**GitHub Release** where people download the APK. The APK itself is never committed.

## Version numbers

Both are in `app/build.gradle.kts`.

| Setting | Example | Rule |
|---|---|---|
| `versionCode` | `2` | Add 1 for every release. Android refuses to install a lower number over a higher one. |
| `versionName` | `1.1.0` | The version people see. The tag is the same with a `v` in front: `v1.1.0`. |

Parts of `versionName`, left to right:

- **Major** (`2.0.0`): a change that breaks or replaces how the app worked.
- **Minor** (`1.1.0`): new features.
- **Patch** (`1.0.1`): bug fixes only.

## One-time setup: the signing key

Android only installs an update if it is signed with the same key as the installed app.

1. In Android Studio, choose **Build → Generate Signed App Bundle or APK → APK → Next → Create new**.
2. Save the key **outside this repository**, for example `C:/Users/you/keys/callcard.jks`. Use the alias `callcard`.
3. Optional, only for building releases from a terminal: create `keystore.properties` in the top folder of the
   repository. Git ignores this file. Use forward slashes:

   ```properties
   storeFile=C:/Users/you/keys/callcard.jks
   storePassword=your-store-password
   keyAlias=callcard
   keyPassword=your-key-password
   ```

4. Back up the key and its passwords somewhere safe, such as a password manager. If you lose them, you can't update
   installed copies. If someone else gets them, they can sign an app that passes as an update to yours.

## Each release

1. Raise `versionCode` and `versionName`. The first release can use the numbers already there.
2. In `CHANGELOG.md`, rename **Unreleased** to the version and date, and add a new empty **Unreleased** heading above.
3. Build the APK in one of two ways:
   - **Android Studio:** choose **Build → Generate Signed App Bundle or APK → APK**, pick your key, then **release**.
   - **Terminal:** run `.\gradlew clean assembleRelease`. This needs `keystore.properties`.
4. Find `app-release.apk` in `app/release/` (Android Studio) or `app/build/outputs/apk/release/` (terminal). If the name
   ends in `-unsigned.apk`, `keystore.properties` is missing.
5. Install it on a phone and run the checks in [TESTING.md](TESTING.md).
6. Commit the changes, push, and wait for the green tick on GitHub.
7. On GitHub, choose **Releases → Draft a new release**. Type a new tag such as `v1.0.0` with `main` as the target.
8. Paste in the changelog entry, attach the APK renamed to `callcard-1.0.0.apk`, and publish.

## Debug and release builds

| | Debug | Release |
|---|---|---|
| Made by | Pressing **Run** | `assembleRelease` |
| Signed with | An automatic key on your PC | Your private key |
| Used for | Developing | Sharing and everyday use |

The two have different signatures, so one can't install over the other. Uninstall first, which erases the app's
settings.
