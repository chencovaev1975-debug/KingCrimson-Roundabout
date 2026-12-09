# Time Erase 3D rock crumble

## Placement

- Large boulders are sampled from exposed ground columns in a 13-block radius.
- The forward sector is open again: pieces can appear in front, to the sides and behind the player.
- A live camera-distance guard still keeps oversized fragments out of the immediate space around the camera, so forward pieces remain at a readable distance rather than spawning against the player's face.
- Each large boulder uses its actual lowest mesh vertex to calculate the world Y position, keeping its base against the sampled surface.
- Large pieces remain irregular volumetric 3D boulders, not thin plates.
- Child fragments launch outward with fast initial easing and increased spin.

## Cascade timing

- 1.75 s (tick 35): large boulders become visible on the ground.
- 2.30–2.45 s (ticks 46–49): large boulders crumble quickly into medium chunks during the shatter phase.
- 2.50–2.80 s (ticks 50–56): medium chunks crumble quickly into small angular fragments.
- 2.80–4.00 s (ticks 56–80): small fragments fade out gradually.
- Camera shake starts with the debris launch and runs until 4.20 s (tick 84).

## Limits and verification

- The three fragment tiers remain capped at 300 meshes total: 100 large, 140 medium and 60 small.
- The renderer checks distance and camera visibility; forward pieces are no longer excluded by a central camera cone.
- Pink transition, characters/Stand visuals, aura, audio routing and the 1.60 s crack-start timing are untouched.
- GitHub Actions verifies patch application, source compatibility and JAR packaging. In-game visual fidelity and FPS still require a live Minecraft test.


## Active terrain-chunk Time Erase revision

- The active render path uses 18 client-side terrain snapshots; the older fragment cascade above remains inactive.
- The 18 capture positions are moved closer to the player, approximately 6–12.5 blocks from the centre, subject to valid terrain being available.
- Chunks start departing at 1.30 s, travel only 2.0–3.25 blocks, and complete their departure by 2.10 s.
- A single shared alpha fade begins at 1.60 s and makes each complete chunk disappear by 2.10 s; individual blocks are not removed in a staggered pattern.
- Screen shake is position-only (0.008 / 0.004 / 0.005 block axes); camera yaw and pitch remain unchanged so the first-person hand does not rotate with the shake.
