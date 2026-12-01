# LUXRIFT — Android arcade game

LUXRIFT is a portrait, offline-first reflex arcade game. Shift between three lanes and two energy phases. Cyan and violet gates test both your position and your timing; gold rings reward a correctly aligned pass. Runs are short, difficulty rises dynamically, and earned shards unlock six visual cores.

## Product identity
- Store name: **LUXRIFT**
- Short description: **Shift lanes. Flip phases. Survive the signal.**
- Category: Arcade
- Package ID: `com.zero.luxrift`
- Version: `1.1.0` (version code 2)
- Orientation: portrait; full-screen immersive play
- Monetization: none in this build; no ads, analytics, account, or network access

## Gameplay and systems
- Three-lane movement with one-finger tap controls.
- Two-phase mechanic: switch between cyan and violet to pass phase gates safely.
- Gold shard gates, combo scoring, rising difficulty, near-miss feedback, particles and haptics.
- Persistent best score, shard wallet, lifetime stats, unlocked cores and equipped core.
- Six collectible core appearances with in-game shard prices.
- Daily deterministic run seed and daily best score.
- First-run interactive tutorial, pause/resume, retry and game-over flows.
- Claimable mission rewards, core lab and settings for sound, haptics and reduced motion.
- Offline play and local-only persistence using Android SharedPreferences.

## Build
1. Install Android Studio and Android SDK Platform 36.
2. Open this project folder and allow Gradle sync.
3. Run the `app` configuration on a device or emulator.
4. For Play Console, use **Build → Generate Signed Bundle / APK → Android App Bundle** and sign with your own upload key. Keep the key and passwords private and backed up.

Command line: `gradle :app:assembleDebug` (requires a compatible Gradle installation; this source archive does not include a Gradle wrapper).

## Google Play release checklist
This source is a release candidate foundation, not a guarantee of acceptance. Before submission:
- Build and test a signed AAB on multiple physical Android devices and screen sizes.
- Run Android Studio lint, accessibility checks, performance profiling and Play pre-launch report; fix all crashes, ANRs and warnings that affect users.
- Test pause/resume, app backgrounding, process death, touch controls, all six unlock states, daily reset, save persistence and low-memory behavior.
- Confirm the then-current Play target API deadline and SDK requirements in Play Console.
- Prepare a 512×512 store icon, 1024×500 feature graphic, phone screenshots, localized listing, accurate content rating and Data safety answers.
- Publish a privacy policy URL even if the app does not collect personal data, and make the disclosure match the final binary and all SDKs.
- Complete Play App Signing, release track testing and any account-specific testing requirements shown in Play Console.

No backend, cloud leaderboard, ads, purchases or third-party analytics are included. Do not claim those features in the store listing. The icon source is in `app/src/main/res/drawable/Luxrift_icon.png` and launcher density assets are in `app/src/main/res/mipmap-*`.
