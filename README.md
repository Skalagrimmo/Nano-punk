# Nano-punk — Genesis Architecture v0.3.1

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

## Architecture & impulse projector (0.3.1)

- Three walkable bidirectional connections in addition to lifts: west service ramp, east maintenance stairs, crown access stairs. The player moves continuously in elevation; step geometry is visible but the camera height is smoothed. Rails enforce physical edges. Uphill/downhill movement and dash use the same traversal rule.
- Authored interior partitions, ceiling ribs, lift shafts, two new route/equipment records. The map marks the selectable decks plus stairs and ramps, and the existing source/journal save schema is unchanged.
- The Genesis projector is an explicitly **nonlethal** directed impulse, not a damaging gun. Initial tuning: 18 m range, ~26° cone, 12 WP, 4 s cooldown, 2.5 s frozen then 8 s walking at 35% of normal speed. Aim before firing. Same-level walls block impulse. Existing EMP upgrade levels increase range and both status durations; Recovery keeps its original EMP surge.
- PULSE button with cooldown, a compact original wireframe emitter and an expanding directional wave. SCAN and DASH remain. Gamepad R1 or keyboard R also activates pulse.
- Regression tests cover actual traversal up and down all three connectors, rails, dash, line of sight, pulse direction, cooldown, and post-freeze slowdown.
- Limitations: NPC pathfinding remains deck-local and drones do not traverse the new ramps yet. No new district streaming or photonics system in this iteration.

## Design north stars

- World scale and density comparable in spirit to Gothic II, with original geography and architecture.
- Outlast: oppressive exploration and vulnerability; Observer: perceptual/technological unease; Scorn: unsettling material continuity and architecture. Use these as broad atmosphere references, never duplicate their assets, maps, characters, or particular sequences.
- Lighting and color should express nanomaterial structure (future Photonics iteration). Enemies should morph a continuous wireframe through multiple flexible segments without visible hinges (future Morphogenesis iteration).
- Defensive pulse projector is the sole ranged combat tool. Encounters emphasize movement, timing, observation and restoring the world instead of weapon escalation.

## Next

Validate the APK on real hardware (especially Mali-T830 / Galaxy J7 2016), profile render time and allocation pressure, then separately validate Rust and experimental spatial rendering. The CI is the first real Android compilation gate for this recovery branch.

### Development APK signing

CI explicitly prepares and caches a development-only debug keystore (`nanopunk-debug-keystore-v2`). This does not replace release signing. Older debug APKs may use a different certificate; Android will reject an in-place update if signatures differ. Do not uninstall to resolve this unless local progress has been backed up or its loss is acceptable. CI retries only the Robolectric native-runtime dependency using the alternate Maven Central hostname if necessary.
