# Victorious Framework — Living Guide for VictorAPI

> Living document. Keep it in sync with every change to the project.
> Last updated: 2026-12-08 (third sweep: `DialogAPI` and `SensorAPI`, branch `ccr-c93b34f9-vkqea9`).

Confidence labels used below: **[Certain]** established by execution or by reading the code,
**[Likely]** strong inference from API documentation or code reading but not executed,
**[Guessing]** assumption made to fill a gap.

## 1. What this project is

VictorAPI is a fork of the Termux:API Android app (`com.termux.api`, v0.53.0). It exposes Android
APIs (camera, TTS, SMS, sensors, Wi-Fi, ...) to shell scripts running in Termux. [Certain]
[Likely] — the 50-commit history shows only upstream authors, so nothing Victorious-specific is
known to exist before this pass.

## 2. Current status

| State | Items |
|---|---|
| Finished | **Pass 1 (PR #1, merged into `master`):** argument parser extracted and fixed (float / `--esa` / `--el`); Android-side bug fixes; locale hardening; Wi-Fi 7 + `wifi_standard` + rx/tx speed; unit tests and CI step |
| Finished | **Pass 2 (PR #2, merged into `master`):** SMS, location, wallpaper, share, notification, keystore, job scheduler, telephony, SAF, USB and NFC fixes; three new test classes |
| Finished (pending review) | **Pass 3 (PR on this branch):** `DialogAPI` and `SensorAPI` fixes (section 6); two new test classes; suite is now 56 tests. Every API class in `apis/` has now been read at least once |
| In progress | Review of the pass-3 pull request; **on-device verification** of every Android-side fix (see section 6) |
| Deferred (proposed, not user-confirmed) | Lint errors listed in section 7; trailing-backslash string values |
| Abandoned | none |

## 3. Generated artifacts

| File | Purpose |
|---|---|
| `app/src/main/java/com/termux/api/CommandLineParser.java` | Pure-Java parser for the `am broadcast`-style command line; no Android dependencies so it is unit-testable |
| `app/src/test/java/com/termux/api/CommandLineParserTest.java` | 25 tests for the parser |
| `app/src/test/java/com/termux/api/apis/MediaScannerWalkTest.java` | 6 tests for the recursive directory walk |
| `app/src/test/java/com/termux/api/apis/OutputFormattingTest.java` | Locale-independence of time strings, Wi-Fi standard names |
| `app/src/test/java/com/termux/api/apis/NotificationShellEscapeTest.java` | 7 tests that round-trip hostile reply text through a real `/bin/sh` |
| `app/src/main/java/com/termux/api/apis/NdefPayloadDecoder.java` | Android-free NDEF text/payload decoding used by `NfcAPI` |
| `app/src/test/java/com/termux/api/apis/NdefPayloadDecoderTest.java` | 7 tests for the decoder (UTF-8, UTF-16, language length, URI, malformed) |
| `app/src/test/java/com/termux/api/apis/DialogResultTest.java` | 3 tests: per-instance dialog `index`, result snapshot, speech error names |
| `app/src/test/java/com/termux/api/apis/SensorNameMatchTest.java` | 6 tests: sensor name matching (case, blanks, Turkish locale) and JSON-safe values |
| `VICTORIOUS_GUIDE.md` | This guide |

## 4. Architecture (as relevant to this pass)

1. The `termux-api` client in Termux connects to the abstract socket `com.termux.api://listen`
   (`SocketListener`) and sends one length-prefixed command line. [Likely] — the client source is
   a separate repository that was not read.
2. `SocketListener` checks the peer UID, hands the text to `CommandLineParser`, builds an `Intent`
   from the typed extras and sends an ordered broadcast to `TermuxApiReceiver`.
3. `TermuxApiReceiver.doWork()` dispatches on the `api_method` string extra to one class in
   `apis/`.
4. Each API returns output via `ResultReturner.returnData(...)`, which connects back to the
   `socket_output` / `socket_input` addresses given by the client. Calling it twice for one command
   raises an error notification by design.

## 5. Implementation decisions

- **Parser extraction.** The parsing logic was inline in a socket thread and untestable. It now lives
  in `CommandLineParser` and keeps the original stage order (strings first, so option-looking text
  inside a string is never parsed) and the original error messages.
- **`--ef` uses `Float.parseFloat`**, exactly like `am` does, instead of a hand-written pattern.
  A bad value now reports `Invalid float extra` rather than `Unsupported argument type`.
- **`--el` was added** because `ResultReturner` reads `api_server_starttime` with `getLongExtra()`
  while the listener could not deliver a long extra. Whether the client sends `--el` through this
  path is **[Guessing]**; accepting it is a harmless superset.
- **Machine-readable output uses fixed locales** (`Locale.ROOT` / `Locale.US`). Reproduced on this
  JDK: `ar-EG` / `fa-IR` produce non-ASCII digits, `th-TH` produces year 2569.
- **`DialogAPI`'s user-supplied date format was left on the default locale** on purpose, since users
  may legitimately want localized month names.
- **Output quirks were kept on purpose** because scripts may depend on them: `data_enabled` is the *string*
  `"true"`/`"false"`, the HSDPA network type is spelled `"hdspa"`, a `CellInfoTdscdma` cell is written as an
  empty object, and `termux-contact-list` keeps only one number per contact. Fixing any of these changes what
  scripts see, so it needs the owner's decision.
- **`shellEscape` now escapes `\`, `"`, `$` and a backtick.** A notification reply is spliced into `sh -c`, and
  `sh` still expands all of those inside double quotes.
- **A scheme-less wallpaper URL now defaults to `https://`** because the app targets API 28, where cleartext HTTP is
  blocked by default. [Likely] The old `http://` default could therefore never work.
- **NDEF URI records still go through `NdefRecord.toUri()`**; the framework owns the 36-entry prefix table and
  copying it from memory would add risk for no gain.
- **New Wi-Fi JSON fields are additive** and API-level guarded, so existing scripts keep working.

## 6. Verification matrix

| Change | How it was verified | Confidence |
|---|---|---|
| Parser: whole-number / `.5` / `1e3` floats (TTS `pitch`/`rate`) | 25 JUnit tests executed; with the original patterns restored 7 tests fail | [Certain] for the parser; [Likely] that the client sends `--ef` for `termux-tts-speak` |
| Parser: `--esa` unescapes every `\,` | Same suite | [Certain] |
| Parser: `--el` long extras | Same suite | [Certain] for the parser |
| `MediaScannerAPI` walk: symlink cycle, unreadable dir ends walk | 6 tests; the unreadable-dir case was run as a non-root user and the original algorithm was shown to miss the sibling directory | [Certain] |
| Locale-stable time strings | JUnit + mutation (reverting the fix fails the test) | [Certain] |
| Brightness permission flow (`NEW_TASK`, double `returnData`) and `auto` overwriting brightness with 0 | Compiled only | [Likely] |
| TTS hang when `speak()` fails / `onStop` | Compiled only | [Likely] |
| SMS null subscription list; errors now printed | Compiled only | [Likely] |
| Camera `onDisconnected` hang; `SurfaceTexture` leak | Compiled only | [Likely] |
| MediaPlayer error-state crash; MicRecorder `stop()` crash | Compiled only | [Likely] |
| SpeechToText crash without recognizer; null result lists | Compiled only | [Likely] |
| Wi-Fi location check; 320 MHz; `wifi_standard`; rx/tx speed | Compiled only (names covered by a unit test) | [Likely] |
| Torch / StorageGet null handling | Compiled only | [Likely] |
| `shellEscape` (notification reply) | 7 JUnit tests that run the result through `/bin/sh`; with the old one-line escape 3 of 7 fail | [Certain] |
| NDEF record decoding (UTF-8/UTF-16 text, URI prefix byte, malformed) | 7 JUnit tests; with the original offset arithmetic 3 of 7 fail | [Certain] for the decoder; [Likely] that real tags behave as modelled |
| NFC: per-record URI, empty tag, write guards, `onPause` null | Compiled only | [Likely] |
| SMS: null address no longer throws; `Locale.US` dates | Compiled only | [Likely] |
| Location: thread quit on failed request, `once` timeout message, late callbacks ignored | Compiled only | [Likely] |
| Wallpaper: silent failure, timeouts, executor shutdown, https default | Compiled only | [Likely] |
| Share: unknown action, int-cast file size, extension without a dot | Compiled only | [Likely] |
| NotificationList error when listener not connected; channel without a name returns once | Compiled only | [Likely] |
| Keystore: unknown command answered, `verify` short-read branch, file closed | Compiled only | [Likely] |
| JobScheduler: `getRequiredNetwork()` null for `--network none` | Compiled only (AOSP nullability recalled from memory) | [Likely] |
| SAF: every failure path answers; `COLUMN_SIZE` as long | Compiled only | [Likely] |
| USB: exceptions in worker tasks are reported; executor shut down in `onDestroy` | Compiled only | [Likely] |
| Telephony call: `ActivityNotFoundException` caught | Compiled only | [Likely] |
| Dialog `InputResult.index` no longer static; result copied before it is written | 3 JUnit tests; with `index` static again 1 of 3 fails | [Certain] for the data handling; [Likely] that the copy removes the observed race |
| Dialog: counter range error reported from `create()`, unknown method finishes, speech returns/destroys recognizer, spinner without values | Compiled only | [Likely] |
| Sensor name matching: shortest match, blanks ignored, locale-independent | 6 JUnit tests; without the blank guard 1 of 6 fails | [Certain] |
| Sensor: semaphore released in `finally`, NaN/Infinity written as `null`, writer stops on `checkError()`, second stream answered | Compiled only | [Likely] |

**Nothing in this pass was run on a device or emulator.** "Compiled only" means `assembleDebug`
passes, not that the behavior was observed.

## 7. Known open items

- Lint still reports **8 errors, unchanged from the baseline**: 6 `RestrictedApi`
  (`FingerprintManagerCompat` in `FingerprintAPI`), 1 `MissingPermission` (`NotificationAPI`
  `POST_NOTIFICATIONS`), 1 `MissingPermission` (`WifiAPI.getScanResults`; the dispatcher checks the
  permission, lint cannot see that).
- A string value that ends in a backslash can swallow the following arguments, because the closing
  quote is then treated as escaped. [Likely] A proper fix needs the client to escape backslashes.
- `SensorAPI`: the writer now stops when `PrintWriter.checkError()` reports a closed client (pass 3). This
  assumes that a write to a closed local socket raises an `IOException`; that was not observed on a device.
- `DialogAPI`: rotating the screen cancels a dialog and returns code `-2` (the activity is recreated on purpose
  and the old instance posts a cancel result). Left alone: it is the existing design, not a crash.
- Dead code: `TorchAPI.legacyToggleTorch`, `SpeechToTextAPI.runFromActivity`, `KeystoreAPI.printErrorMessage`
  (the app's `minSdk` is 24, so the pre-Marshmallow branch can never run).
- `--message-selection` for `termux-sms-list -c` is concatenated with `thread_id == '<id>'` without an `AND`, so the
  caller has to supply the trailing `AND` themselves. [Likely] Not changed: the client's usage is unverified.
- `AudioAPI` builds three `AudioTrack`s without guarding `UnsupportedOperationException`. [Guessing] Rare.
- `termux-contact-list` keeps one number per contact (see section 5). `ContactListAPI` was reviewed, not changed.
- Services started by `ResultReturner`-based APIs never call `stopSelf()`; the system stops them. A suspected
  per-command thread leak in `UsbService` was checked and is **not** real, because the one service instance is
  reused. Only the OS-recycle case remained, and `onDestroy` now shuts the executor down.
- `DialogAPI` keeps the user-supplied `date_format` on the default locale on purpose (section 5).
- 969 `UnusedResources` lint warnings (bundled icon set).

## 8. Maintenance procedures

Build and test (JDK 17+; the CI uses 17, this pass ran 21):

```
export ANDROID_HOME=/path/to/android-sdk      # platforms;android-35, build-tools;35.0.0
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lintDebug                           # reports in app/build/reports/
```

If Maven Central answers HTTP 429, a throw-away Gradle init script that rewrites
`repo.maven.apache.org` to a mirror works without touching the repository's build files
(`-I mirror.init.gradle`).

When adding a parser option, add a test in `CommandLineParserTest` first. When touching any API
class, record in section 6 how the change was verified.

## 9. Remaining work

1. Verify every "Compiled only" row on a real device (Termux + this APK, signed with the same key).
2. Decide on the deferred items and output quirks in sections 5 and 7.
3. Confirm with the `termux-api-package` client source which extra types it sends through the
   socket path.
4. Optional: Robolectric or instrumentation tests for the dialog and sensor service paths, which are only compiled today.

## 10. Future improvements

- Migrate `FingerprintAPI` to `BiometricPrompt` and clear the lint errors.
- Add Robolectric or instrumentation tests for the service-based APIs (TTS, MediaPlayer,
  MicRecorder), which cannot be unit tested on a plain JVM.
- Extend `wifi-connectioninfo` with more `WifiInfo` fields (for example max supported link speeds).
