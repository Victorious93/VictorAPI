# CLAUDE.md — VictorAPI

Victorious Framework fork of Termux:API (`com.termux.api`, 0.53.0): exposes Android APIs (camera, TTS, SMS, sensors, Wi-Fi, …) to shell scripts in Termux.

Read [VICTORIOUS_GUIDE.md](VICTORIOUS_GUIDE.md) before changing anything. It is the living guide: status by pass, architecture of the socket → parser → receiver → API path, implementation decisions, known open items (section 7), maintenance (section 8) and remaining work (section 9). Keep it in sync with every change, as its header asks.

## Build and test

```bash
./gradlew assembleDebug testDebugUnitTest lintDebug
```

If Maven Central answers HTTP 429, use a throw-away Gradle init script that points at a mirror (guide section 8); don't edit the build files for it.

## Rules for working here

- This APK must be signed with the same key as the Termux app it serves (upstream README). In the fleet that app is VictorSuite (`com.termux`), so keep the two signing setups in step or the API calls are refused.
- Keep output quirks that scripts may depend on (guide section 5); machine-readable output uses fixed locales.
- New parser options get a test in `CommandLineParserTest` first; every API change records how it was verified (guide section 6).
- Label claims [Certain], [Likely] or [Guessing], as the guide does.
- Open draft PRs. No releases unless the owner asks.

Next build item: guide section 9, item 1 (verify the "Compiled only" fixes on a device).

---
Victorious Framework · written 2026-12-12 from the code at e5014e4

## Standing documentation rule

Whenever you add a feature, add new code, or merge a PR that changes behavior in this repo, you MUST:

1. Update this repo's README to mirror the change, so a reader knows what the project does now.
2. Record the change for the Fleet Guide handbook (the offline fleet to-do manual maintained by the Fleet Guide bot), so the handbook stays current.

Shared fleet standard: [victorious-fleet CLAUDE.md](https://github.com/Victorious93/victorious-fleet/blob/main/CLAUDE.md) and [fleet-manifest ROADMAP.md](https://github.com/Victorious93/fleet-manifest/blob/main/ROADMAP.md).
