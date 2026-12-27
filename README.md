# Nano-punk — Shift v0.11.0

First-person vector-wireframe immersive RPG for Android. **GOD TECH — NO LIFE.** Restore a continuous world damaged by the nanoplague. The legacy Recovery scenario remains in the engine and tests; the Android entry point now opens Genesis.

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

The full Android regression suite remains separate. Future work: near-plane segment clipping for static architecture and true world streaming beyond the initial three districts.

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

## Districts (0.4.0)

- One continuous absolute-coordinate world: Genesis (original 64 × 64 m), Foundry (east; industrial furnace bays and overhead gantries), Nursery (north; high greenhouse ribs, open atrium and canopy). Ground footprint 10,528 m², 2.57× the original, plus three levels of platforms. Five seamless links: two ground causeways, Foundry F1 skybridge, Nursery F1 maintenance bridge and F2 canopy aqueduct. No level transition, teleports or loading screen between districts.
- Seven sources (original three IDs/locations plus Kiln, Relay, Root and Canopy), sixteen lore records, seven morphing sentinel spawns, six bidirectional lift pairs, six real ramps/stairs. District patrols are authored; the existing nonlethal pulse, alert timing, touch controls and photonics remain. All source activation remains optional in order.
- World and focused district maps with deck tabs; current region in the existing small HUD, source signal now guides toward a remaining floor or district. Unactivated source positions remain hidden.
- Existing sources and journal preferences are retained. An optional checkpoint ID is written only upon activating a source; rematerialization/cold launch uses the last activated valid source, or the original Genesis start for older saves without a checkpoint. This is not a full pose/inventory save.
- Shared Java topology drives collision, geometry, and the rectangular 129 × 129 A* grid. Reusable path cost/parent buffers and admissible octile heuristic; diagonal corner/edge checks. Drone path planning/locomotion sleeps beyond 52 m (freeze/slow and source neutralization continue). NPC navigation remains deck-local. Photonics groups static edge centers into 16 m spatial buckets and queries nearby buckets before checking individual edges. Geometry is still resident; this is distance culling, **not** full asynchronous streaming. Hardware FPS is to be measured.
- All seven source locations, sixteen logs, six lift pairs, five physical links and six ramp/stair landings checked independently against actual authored data. Android regression additionally exercises movement across the links and checkpoint migration.

```sh
mkdir -p /tmp/nanopunk-districts
javac --release 11 -d /tmp/nanopunk-districts app/src/main/java/com/example/engine/DistrictPlan.java app/src/main/java/com/example/engine/DistrictNavigator.java tools/DistrictsCheck.java
java -cp /tmp/nanopunk-districts DistrictsCheck
```

## Reconstitution (0.5.0)

- Same three districts, seven freely activatable sources and all original connections. Conduit + Relay form the eastern carrier; Crown + Root form the northern carrier. Both endpoints must settle before transmission begins. The existing individual expanding fields still work, and a district's wider coherence now rises with completed local structure, incoming carrier power and life. Regional background coherence blends smoothly at causeways; power follows the physical bridge rails as distinct amber/green spectral bands.
- Completed local structure plus a linked carrier reconstructs a memory lift pair and archive alcove in each district (three new two-way lift pairs, three new read-only archives, nineteen records total). These are optional shortcuts to existing floors, never locks on the original routes. Their wireframes fade in before they become usable. Both carriers plus a completed local district allow its organic lattice to gradually germinate. On full restoration the whole world becomes coherent, and exploration remains open.
- Fold pursues more quickly, Arc senses farther, Coil patrols faster and responds more strongly to partial coherence. Their stable identities have distinct neutral hues while all retain continuous morphing, identical pulse freeze/slow rules and same full-stability neutralization. No extra actors or expensive AI planning.
- All phase and availability state derives from settled source IDs, so existing saves remain valid; reopening restores the settled result rather than replaying growth. Existing journal can store the three new IDs. No new persistent fields. A new player can restore all seven sources in any order.
- Visibility changes use preauthored geometry and the existing spatial cache; district blend weights are baked per vertex, and only three region values are snapped per frame. Existing halo budget stays 48. No new shaders, textures or streaming. New life is stylized non-colliding branching geometry, not a biological simulation; architecture alcoves and lifts do not add physical rooms or change collision.
- Independent tests exhaust all 128 source subsets, save reconstruction, boundary continuity and enemy profile differences; topology checks cover all seven sources, nineteen records and nine lift pairs. Android regression exercises reconstruction, memory lift travel and archive persistence. On-device rendering/performance still needs verification.

```sh
mkdir -p /tmp/nanopunk-reconstitution
javac --release 11 -d /tmp/nanopunk-reconstitution app/src/main/java/com/example/engine/Reconstitution.java tools/ReconstitutionCheck.java
java -cp /tmp/nanopunk-reconstitution ReconstitutionCheck
```

## Materialization (0.5.1)

- Default presentation: opaque, color-coded physical wall and floor plates beneath the high-resolution photonic lattice. Unstable matter is still muted violet/graphite; stable regions gain district-specific mineral/industrial/organic color. Actual doorway gaps and unsupported voids remain open. Existing ramps and stair treads/risers receive solid surfaces. Roof ribs, railings, enemies and memory/organic growth remain wire geometry. The floor/wall mesh is derived from the exact same canonical topology as collision; no new geometry blocks the player's traversal.
- A bounded software reciprocal-depth pass (256-pixel long edge, 256×144 in 16:9) obtains foreground color and occlusion; the bitmap is filtered to the original display. Near-plane clipping keeps walls solid up close. The existing high-resolution lines, enemy meshes, terminal/upgrade outlines, source hearts, wave fronts and impulse wave are clipped into visible runs using that depth layer. Deliberate scan/ping indicators remain able to show hidden targets. Thin occlusion edges can have a small pixel halo due to the low-resolution buffer and conservative coplanar-line tolerance. The material is spatially sampled per plate, not full physically based illumination.
- Static faces cached and bucketed, fixed primitive raster arrays, single persistent bitmap, no new textures from disk or shader requirements. Tactical console → Diagnostics → MATERIAL toggles between solid and original wireframe for visual comparison and hardware profiling; defaults to solid on a new app session. No additional combat HUD buttons. Actual device FPS and traversal appearance still require handset testing.
- Preserves original pulse timing. The prior generic-drone regression assumed the original patrol speed; only explicitly authored Fold/Arc/Coil variants now get specialised speeds, and a new Android test checks the exact 35% movement multiplier for all three.
- Standalone topology/depth tests cover the full deck footprint, authored opening, occlusion draw order, near clipping, visible line fragments, perspective-intersecting planes and bounded portrait/landscape buffers.

```sh
mkdir -p /tmp/nanopunk-materialization
javac --release 11 -d /tmp/nanopunk-materialization app/src/main/java/com/example/engine/DistrictPlan.java app/src/main/java/com/example/engine/SurfacePlan.java app/src/main/java/com/example/ui/render/SurfaceRaster.java tools/MaterializationCheck.java
java -cp /tmp/nanopunk-materialization MaterializationCheck
```

## Clearance (0.5.2)

- All six ramp/stair specifications now live in the canonical Java district plan. Their exact-width upper-deck shafts are physically cut from the authored footprint and overlapping wall fragments; collision, A*, map, opaque plates and wire outline consume the same non-overlapping deck sections. The lower tread/ramp joins an actual top landing. A short player-radius apron ensures seamless crossing in both directions without allowing entry from the upper side of a shaft. Shaft-side rails and original piers are generated without putting split-deck piers across the ramp.
- Fix three plausible causes of the reported flashing squares: eliminate overlapping coplanar deck interiors, use correct normalized sphere/side-plane culling, clip quads against the near and all four side planes before projection. Very close reciprocal-depth ties keep their first material. Radial fog reaches the background before range culling; no plate brightness change just from rotating the view. The software image is explicitly opaque and rotates among three low-res bitmaps to avoid mutating the most recently submitted HWUI frame on older devices. Pixel dimensions remain bounded at 256 on the long side. Hardware-specific flicker is not asserted fixed until tested on the original handset.
- Standalone tests verify six full-width shaft clearances, all 49 nonoverlapping sections against the original union minus shafts, no solid plate over a shaft, proper side-plane culling, 180 rotating portrait/landscape views with no uncovered pixels on tiled surfaces, stable depth ties and far fog. Android tests also exercise all six climb/descent paths and landing seam ownership. Source IDs, journal, and checkpoint schema unchanged. Lifts remain instant transfers, not physical lift shafts.

```sh
mkdir -p /tmp/nanopunk-shafts
javac --release 11 -d /tmp/nanopunk-shafts app/src/main/java/com/example/engine/DistrictPlan.java app/src/main/java/com/example/engine/SurfacePlan.java app/src/main/java/com/example/engine/ViewFrustum.java app/src/main/java/com/example/ui/render/SurfaceRaster.java tools/ShaftsCheck.java
java -cp /tmp/nanopunk-shafts ShaftsCheck
```

## Contact (0.5.3)

- Shared Java collision kernel for walking, sprint/dash and recovery. Movement is subdivided into <= 0.10m proposals; wall sweeps test the full moving player radius against all vertically intersecting wall segments, even while on a connector. Player cylinder height 1.65m; camera remains at 1.2m. Walking retains axis-wise sliding. Developer Noclip is still an explicit override.
- Six closed stair/ramp bases block flank and rear access on their lower decks. Entry requires the correct mouth, direction and rail clearance. The upper floor retains real open shafts and the landing apron. Solid side/back plates and sparse wireframe braces explain the physical footprint; the map shows open versus closed ends. Decorative roof ribs, light frames and vegetation are not additional walls.
- Ground plane/navigation, source IDs and save schema remain unchanged; all 7 sources, 19 logs, 9 lift pairs and six connectors remain reachable. Standalone checks exercise 198 invalid entry attempts, every real wall in both sweep directions, doorway/slide behaviour, height transitions, and visible base coverage. Android tests additionally exercise actual player walking/dash.
- No increase in raster resolution. Actual performance and previously reported device-specific flashing still require handset verification.

```sh
mkdir -p /tmp/nanopunk-contact
javac --release 11 -d /tmp/nanopunk-contact app/src/main/java/com/example/engine/{DistrictPlan,GenesisCollision,SurfacePlan,DistrictNavigator}.java tools/CollisionCheck.java
java -cp /tmp/nanopunk-contact CollisionCheck
```

## Lattice (0.6.0)

- Structural photonics is now an explicit visual hierarchy, not a generic ambient light. Muted mesh/ribs recede behind clear wall outlines; amber guard rails mark dangerous edges, pale lit treads and threshold strips mark real walkable access. 70 sparse inlaid segments on five continuous district links and all twelve lower/upper connector mouths are generated against the canonical collision plan. They do not guide to objectives or introduce barriers. Their projection is anchored even in unstable matter. Inlays are one-sided, and deck undersides have a darker response so overhead bridges cannot masquerade as routes. No new HUD elements.
- Restore distinctive mineral (Genesis), copper (Foundry) and green organic (Nursery) spectra; smoothly blend at district boundaries. Stable ramp/tread plates are lighter than risers and closed bases; material role and wall orientation also differentiate surfaces in unrecovered areas. Guide response is baked by distance on the same floor. The source's moving front still converts the material; no conventional point-light/shadow simulation. All spectral math is independent of view rotation (the underside response depends on which side of the physical plane the viewer occupies). Line illumination uses horizontal radial fade rather than camera-forward depth; existing memory, life and carrier roles retain their distinct colors.
- Existing 256px opaque software depth buffer, collision, pulse timing, source IDs, player camera and save schema are unchanged. Added strips use the existing spatial vertex cache; ordered colors and guide weights are baked once. Halo budget stays 48. Diagnostics → LIGHT switches between LATTICE and CLASSIC while MATERIAL remains independently switchable. CLASSIC hides the added floor markings and uses the previous material treatment. Performance on J710 requires device verification.
- Standalone checks cover guide support, all physical mouths, deck-local response, connector material classification, contrast in every district/state, regional blends, complete far fog, unchanged raster limits and guide occlusion. Android regression checks authored line roles in the actual engine.

```sh
mkdir -p /tmp/nanopunk-lattice
javac --release 11 -d /tmp/nanopunk-lattice app/src/main/java/com/example/engine/{DistrictPlan,LatticeGuide,SurfacePlan,Reconstitution}.java app/src/main/java/com/example/ui/render/{PhotonField,SurfaceRaster,LatticeLighting}.java tools/LatticeCheck.java
java -cp /tmp/nanopunk-lattice LatticeCheck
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


## Underworks (0.7.0)

- Foundry now has four elevations: B1 (-6 m), F0 (0 m), F1 (+6 m) and F2 (+12 m). B1 is 1,284 m² of real service tunnels under the production floor, with two enclosed cores, separate north/south return channels and a central heat-exchanger corridor. Both the western stair and eastern incline are bidirectional. The F2 observation ring surrounds an open furnace atrium; separate west/east stairways connect it to F1. An additional F0–F1 east stair offers a kiln bypass.
- The five new connectors bring the total to eleven. Existing lift pairs, seven source IDs/locations, original F0/F1/F2 indices, checkpoint and journal save schema are unchanged. Five optional lore terminals extend the archives to 24. No new mandatory objectives or sentinel spawns.
- All geometry, wall collision, deck height, shaft subtraction, navigation, lift transfer and terminal placement use the same canonical elevation identities. Basement walls end at the F0 ceiling, not above it. Physical walking skins, rails and solid stair bases are retained. The tactical map has B1/F0/F1/F2 tabs. 140 inlaid markings cover nine routes and 22 connector mouths.
- Standalone checks: 56 assertions grouped as check cases across nine suites, including both directions on all 11 connectors, 363 invalid flank/back/shaft attempts, 96 wall segments in both directions, reachable sources/archives, separate B1/F2 loops and vertical isolation. New geometry remains spatially culled with the existing raster/halo limits. Not a handset performance measurement. Sentinels remain on their original decks.


## Germination (0.8.0)

- Nursery has a membrane bridge on F1, pollination walk on F2, an eastern incubation stair (F0–F1) and western canopy incline (F1–F2). The existing north loops and open central atrium remain: two further cross-wing routes, not a filled-in rectangular platform. All 13 ramps/stairs share the same canonical collision and surface model. Four new optional records bring the archive total to 28; the existing seven sources, lift/checkpoint IDs, enemies and save format are unchanged.
- Twelve attached vascular structures (six wall-mounted root crowns on F0, six overhead bridge ribs on F1/F2) grow in place. Dormant forms are absent; their stems extend continuously as local structure returns. Linked Crown–Root carrier extends the vessels and the existing complete life network unfolds mature crowns. 246 authored directed edges have causal birth intervals: a branch cannot grow until its parent exists. At player height stems stay at wall/rail margins; overhead forms do not add colliders or create new terrain. The physical decks are always available. Nursery's old scattered generic trees are replaced by this coherent silhouette; existing small source accents remain.
- Growth uses only derived simulation-time network fields; all 128 settled-source subsets give identical geometry after loading a save. No extra mission requirements or save keys. Actual depth-clipped segments extend from each root instead of fading in an already completed mesh. A fixed scratch buffer, per-group frustum/distance culling, three tone batches and smooth far crown detail fade keep the additional work bounded; no extra halo budget, textures, raster resolution or full-screen pass. Hardware FPS still requires a handset test.
- 166 inlaid markings, eleven marked routes, 26 ramp/stair mouths. Standalone verification: 61 grouped checks in ten suites, including 429 invalid entry attempts, both directions on every connector, every source/record path, genuine atrium gaps, attached growth geometry and body clearance, stage continuity and save convergence.


## Polymorph (0.9.0)

- Three stable families replace the common worm-like tube: Fold is a four-legged angular crawler with a diamond torso and continuous articulated ribbons; Arc is a hovering radial crown with six flexible membrane petals; Coil is a contracting open ring that rolls and stretches along its heading. Each continuously changes its own silhouette rather than cycling all three families into one another. No external models, joints or textures. Diagnostic Morph Lab previews every family and pulse freeze/thaw.
- Fold has a broad front sector and 8 s sight memory, Arc has omnidirectional vision, a longer stationary scan at patrol points and 12 s memory, Coil has a narrower forward sector, 6 s memory and pulsing pursuit speed. Close sensing remains omnidirectional. Walls and actual unsupported deck gaps block deck sight; a sentinel can remember the far landing of a connector only after observing a player entering from its own deck (or on the same connector). It does not know the player's later position; on reaching its last observation it searches, then returns to its original patrol deck. Strong coherence breaks hostile memory and still slows/neutralizes sentinels as before.
- Authored sentinels use a shared multi-deck A* with 13 paired physical portals. Cached static grid adjacency and reusable primitive search/heap arrays; exact approach/exit points, continuous player collision on every movement step. No teleportation, lift shortcuts or flight through deck slabs. A pulse on a connector preserves the physical pose and remaining exit leg; after thaw movement and geometry use the existing 35% multiplier. Seven original spawns, sources, archive IDs, save format and legacy Recovery AI retained. The introductory movement collider remains center-based; extended visual limbs may overhang narrow rails, with existing depth clipping.
- Separate indexed topology and coarser LOD for each family, 46–56 vertices and at most 90 near edges (only used vertices projected at distance). Reused native line batches and existing depth layer; no extra halo or raster budget. Standalone checks: 67 grouped cases in eleven suites, 48,000 mesh updates, 26 connector traversals in both directions, cross-district route validity, sensor occlusion, sight memory and return, interrupted traversal and exact freeze/slow pose rates. Android tests also exercise pursuit following an observed ramp entrance and exact slow speed on a patrol. Real J710 frame rate and balance require handset testing.


## Resonance (0.10.0)

- Actual displacement emits short-lived lattice vibrations: light analog movement is quieter, full stride carries up to 7 m, and a successful dash carries up to 16 m before species sensitivity and local coherence. Blocked or stationary movement is silent. The system is simulation-time, not microphone input or media volume; no propagation between different physical decks or across unsupported gaps, and no footsteps emitted during intermediate stair/ramp traversal. Walls attenuate vibration to 42% of its radius; restored matter dampens the stimulus to zero at full stability. Arc senses 1.25× the radius, Fold 1× and Coil 0.8×.
- Hearing does not grant vision, detection or the player's position. An amber investigation state follows the remembered vibration origin along real collision-aware paths, sweeps at arrival, then resumes patrol; actual sight and sight memory have priority. Strong coherence and pulse interruption cancel investigation. Existing pulse freeze and recovery multipliers remain unchanged.
- Six optional environmental resonance forks (two per district) appear as compact amber wire constructs. Approach and press LURE: 1.2 s delay before a 19 m vibration, 12 s cooldown, no Willpower cost or dialog. The core flashes white during arming, then dims during cooldown. A fully coherent fork cannot attract enemies. Three existing records explain the mechanic. No new objectives, sources, enemies, journal entries or save keys; transient vibrations and device cooldowns reset on respawn. Existing tactical decoy remains available.
- Fixed 12-event buffer, six tiny device timers, range/deck rejection before geometry checks, no new renderer pass or particle budget. Standalone verification: 73 grouped checks in twelve suites, including six new cases for hearing, wall/void isolation, event identity/expiry, six reachable forks, investigation and priority. Android regression covers actual movement/dash stimuli, contextual arming, delay, cooldown, save invariance and investigation without detection. Frame rate and encounter balance still need on-device testing.


## Shift (0.11.0)

- Six local shutters in existing doorway gaps: Archive and workshop (Genesis), kiln bypass and B1 service vault (Foundry), root gallery and incubator (Nursery). Both sides have a small control; use the contextual SHIFT button to raise/lower the panel in 1.1 simulation seconds. Three start open and three closed. Each doorway has a longer real alternate route, and every mandatory source remains reachable even with all shutters closed. No resource cost, new objectives, dialogue panel or extra permanent HUD button.
- Same moving panel geometry for walking/dash, sentinel movement, A* edge filtering, line of sight, directional pulse and acoustic attenuation. The body can pass as soon as the lower edge clears its height. Mid-motion reversals are allowed; the safety interlock refuses to close on an occupied doorway and reopens if a player or sentinel enters while it is closing. A* keeps the static adjacency cache and filters moving shutters as a small per-world overlay; route revisions occur only on actual clearance changes. Agents do not operate switches in this iteration, but can use physically valid detours. Existing sight memory and pulse slow multipliers retained.
- Solid materialized panels submit to the same depth buffer as architecture, and have coherent ribs in both visual modes. Amber closed, cyan clear, white moving; tactical map displays the current clearance state. Closed shutters provide local stealth cover. The six state slots are transient and reset to authored defaults on respawn/reopening; existing seven source state/checkpoint and 28 record identities are unchanged. Local switch interactions (including LURE) need not stop joystick movement.
- Standalone verification: 80 grouped checks in thirteen suites, including six genuine two-sided interactions/physical swept collisions, bounded route revisions and line-of-sight/acoustic isolation, all-closed reachability, dynamic route replanning and anti-crush interlocks. Android tests cover actual contextual switches, panel clearance, dash and pulse occlusion. Actual J710 performance and tactical balance remain to be checked on-device.
