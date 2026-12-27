# Nano-punk — Genesis Morphogenesis v0.3.3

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

CI restores or creates an explicit cached development signing key before the build. A cold/expired cache can change the signing certificate. Do not uninstall a differently signed APK unless local progress has been backed up or its loss is acceptable.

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
- Limitations: NPC pathfinding remains deck-local and drones do not traverse the new ramps yet. No new district streaming in this iteration.

## Photonics (0.3.2)

- Coherence belongs to geometry: muted amethyst/graphite ruins, a soft amber conversion front, mineral turquoise and pearl restored structure, and distinct jade life. The field agrees with the existing source-stability rule and does not change mission logic. Nearby sources emit a separate 3D falloff; nanomaterial conducts light through architecture rather than simulating conventional shadows.
- Subtle slow carrier waves run along the lattice, while shared wireframe vertices deform locally only while unstable. Dormant organic wire geometry fades in as coherence reaches completion. Activated sources have a steady crystalline heart. The expanding field contour is drawn only on supported deck segments.
- Existing impulse projector timing, movement, enemy logic, touch layout and source/journal save schema are unchanged. Legacy renderer remains unchanged.
- Static edge bounds, source distances and phase coefficients are cached; a shared vertex is sampled and projected at most once per rendered frame. One base stroke per visible edge, at most 48 extra narrow halo strokes, plus small bounded source accents. No full-screen bloom, shaders, extra render targets, or new textures. Real handset FPS has yet to be measured; this is not a benchmark claim.
- Standalone JVM math checks do not need Gradle, Android SDK or Robolectric:

```sh
mkdir -p /tmp/nanopunk-photonics
javac --release 11 -d /tmp/nanopunk-photonics app/src/main/java/com/example/ui/render/PhotonField.java tools/PhotonicsCheck.java
java -cp /tmp/nanopunk-photonics PhotonicsCheck
```

The full Android regression suite remains separate. Future work: near-plane segment clipping for the static architecture and broader world streaming.

## Morphogenesis (0.3.3)

- Three original sentinel starting silhouettes: Fold (four angular spine portions), Arc (elongated serpentine arch) and Coil (helical body). All continuously migrate through the same three forms, using nine shared axial stations and six longitudinal ribs, with a staggered diagonal membrane. No displayed hinges, detached pieces or rigid moving sub-meshes.
- Alert stretches and tensions the lattice gradually; it relaxes gradually afterward. Turns follow the current travel direction with a bounded turn rate. No animation uses wall-clock time.
- The existing nonlethal pulse freezes phase, morph cycle, alert tension and heading in addition to translation. The cyan frozen geometry thaws into amber at 35% animation and locomotion speed. The existing range, timing, WP, collision, LOS, enemy AI and persistence rules are unchanged. The mesh is a visual envelope; it does not enlarge hit/interaction ranges, and can intersect narrow architecture as drones still use their existing center-based pathfinding.
- Near model: 54 vertices and 84 lines; far LOD: 30 projected vertices and 48 lines, same underlying mesh. Reused primitive vertex/projection buffers, two batched native line draws per drone, near-plane clipping for enemy edges. No skinning shaders, textures or external assets. Legacy enemies retain their renderer.
- Optional **Tactical console → Diagnostics → Morph Lab** offers a non-world specimen viewer with three starting shapes and a freeze/slow pulse test. It does not spawn anything in the district, alter progress or add gameplay HUD controls; it is usable even when all hostile drones were neutralized.
- Independent JVM tests verify one connected lattice in both LODs, distinct forms, continuity and bounds across 48,000 simulated ticks, full freeze, 35% slow recovery and reversible alert tension. The Android regression also asserts that pulse freezes every vertex. Device FPS and narrow-space visual clipping require hardware testing.

```sh
mkdir -p /tmp/nanopunk-morphogenesis
javac --release 11 -d /tmp/nanopunk-morphogenesis app/src/main/java/com/example/engine/Morphogenesis.java tools/MorphogenesisCheck.java
java -cp /tmp/nanopunk-morphogenesis MorphogenesisCheck
```

## Design north stars

- World scale and density comparable in spirit to Gothic II, with original geography and architecture.
- Outlast: oppressive exploration and vulnerability; Observer: perceptual/technological unease; Scorn: unsettling material continuity and architecture. Use these as broad atmosphere references, never duplicate their assets, maps, characters, or particular sequences.
- Lighting and color express nanomaterial structure (Photonics 0.3.2). Enemies morph a continuous wireframe through multiple flexible segments without visible hinges (Morphogenesis 0.3.3).
- Defensive pulse projector is the sole ranged combat tool. Encounters emphasize movement, timing, observation and restoring the world instead of weapon escalation.

## Next

Validate the APK on real hardware (especially Mali-T830 / Galaxy J7 2016), profile render time and allocation pressure, then separately validate Rust and experimental spatial rendering. The CI is the first real Android compilation gate for this recovery branch.

### Development APK signing

CI explicitly prepares and caches a development-only debug keystore (`nanopunk-debug-keystore-v2`). This does not replace release signing. Older debug APKs may use a different certificate; Android will reject an in-place update if signatures differ. Do not uninstall to resolve this unless local progress has been backed up or its loss is acceptable. CI retries only the Robolectric native-runtime dependency using the alternate Maven Central hostname if necessary.
