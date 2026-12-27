# Nano-punk — Genesis v0.3.0

First-person vector-wireframe immersive RPG for Android. **GOD TECH — NO LIFE.** Restore a district damaged by the nanoplague. The legacy Recovery scenario remains in the engine and tests; the Android entry point now opens Genesis.

## Build

- JDK 21 (required for the existing Robolectric API 36 tests; JDK 17 is sufficient for APK build alone), Android SDK Platform 36.1 and build tools 36.0.0.
- The checked-in official Gradle 9.3.1 wrapper is used with existing AGP 9.1.1.
- Android minSdk 24. Release signing is separate; debug uses AGP's local debug keystore.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

Windows: `gradlew.bat :app:testDebugUnitTest :app:assembleDebug`.

APK: `app/build/outputs/apk/debug/app-debug.apk`.
GitHub Actions produces an APK artifact and unit test reports for pushes to `main` or `audit/**`.

CI restores a cached development signing key and saves it immediately after a successful build. APKs from the first cold-cache builds (or after cache expiry) may use a different signing key. If reinstalling a differently signed build fails, uninstall the older test APK first (this erases its local data).

## Recovery changes

- Mission completion driven by terminal override, pickup and lift events, not proximity or animation.
- Shared three-wall room collision/navigation model; real entrances, aligned LOS, no Unicode-based navigation.
- One engine-owned Willpower balance; scan and hacking pay actual costs.
- Correct dash length, forcefield floor membership, noise normalization.
- Fixed simulation step, continuous touch/gamepad movement, no per-tick position log.
- Audio streams stop with Activity; normal scan no longer teleports or revives the player.
- Regression tests include the complete six-objective mission.

The Kotlin Canvas implementation is the Android runtime. `rust_engine/` is an **unintegrated experimental** Bevy/WGSL project and is not required to build the APK. No secret API key is needed to play: the bundled offline dialogue path is the default. Do not embed a production Gemini key in a distributable APK.

## Touch controls (0.2.1)

- Full-display first-person view in portrait or landscape; immersive system bars.
- Left stick moves/strafe continuously, with a radial dead zone and normalized diagonals. Swipe the right half to turn and look up/down (relative, density-independent). Movement and looking can be used together.
- Scan, dash and contextual USE/LIFT remain at thumb reach. Objective, floor, Willpower and detection stay in the minimal HUD.
- The tactical console pauses the game and contains radar, map, ping, decoy, EMP, upgrades and optional diagnostics. Resume to continue. Android Back pauses/resumes or dismisses an open panel.
- Regression tests verify movement/looking direction, density normalization, simultaneous two-finger movement/looking and release.

## Genesis vertical slice (0.3.0)

- A seamless authored 64 × 64 m district, three elevation levels, two ground/mezzanine lifts, a crown lift, elevated terraces and connected skybridges.
- Three independent source terminals. Activate in any order, watch a simulation-time radial stability wave, and remain free to explore after all three are online.
- Stable areas damp noise, restore Willpower and neutralize local hostile drones. Dormant life geometry appears in stable zones. Unrestored outskirts remain available for later expansion.
- Five offline records are scattered in-world; recovered text is readable in the tactical journal. The signal indicator guides search without an omniscient source marker. The map shows floors, walkable decks, lifts and recovered areas.
- Source IDs and read records are saved in Android SharedPreferences. Reopening the app or respawning restores completed waves; player position, upgrades and transient AI state are not saved in this slice.
- Existing mobile touch controls retained; global camera jitter and screen grid disabled in Genesis, local architecture moves subtly until stabilized.
- Legacy Recovery mode remains in source/tests and in the untouched `audit/recovery` branch. Experimental hybrid renderer is disabled for Genesis because it does not use the same collision layout.

## Next

Validate the APK on real hardware (especially Mali-T830 / Galaxy J7 2016), profile render time and allocation pressure, then separately validate Rust and experimental spatial rendering. The CI is the first real Android compilation gate for this recovery branch.
