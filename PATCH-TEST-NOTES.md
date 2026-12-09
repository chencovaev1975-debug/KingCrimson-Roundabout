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

- The active render path uses up to 18 client-side terrain snapshots; the older fragment cascade above remains inactive.
- Six inner positions sit about 9 blocks from the player and twelve outer positions about 16.5 blocks away. Candidate ground anchors are rejected when they would put two fragment centres closer than 6.6 blocks, leaving visible gaps between terrain patches.
- Fragments remain at their sampled terrain height: artificial vertical offsets, lift, bobbing, pitch and roll are removed so they do not tear upward out of the ground.
- Flowers, grass, ferns, mushrooms, crops, saplings, leaves and logs are captured inside each fragment's own ground footprint. Tree canopies are no longer expanded seven blocks beyond the fragment, preventing them from overlapping neighboring chunks.
- Fragments become visible at 1.15 s (0.10 s later); their initial lift is synchronized with that appearance.
- Chunks start moving horizontally away from the player on the same frame they appear at 1.15 s; they travel 2.8–4.2 blocks over the following second, completing movement at 2.15 s.
- After that one-second movement, a shared alpha fade starts at 2.15 s and finishes at 2.40 s; entire fragments and their attached plants disappear together rather than crumbling into individual blocks.
- Every fish entity is hidden during the erased scene. Other mobs are hidden only when their vertical center is more than 2.5 blocks below the local world-surface height, so cave mobs disappear without hiding ordinary surface mobs.
- The second sound begins 1.50 s after the 2.507755 s activation sound finishes (about 4.007755 s after activation). Its 9.473741 s duration gives a 13.481496 s total; the ability is set to 270 ticks (13.50 s), the nearest duration available at 20 TPS (about 18.5 ms later).
- Camera shake is a weak vertical-only movement (0.010-block peak); no sideways motion or yaw/pitch rotation is applied.
- GitHub Actions verifies patch application, source compatibility and JAR packaging. In-game placement, overlap, vegetation and FPS still require a live Minecraft test.

## King Crimson aura

- Time Erase draws a continuous three-layer magenta-red flame shell around the local player.
- The aura is a connected translucent mesh with broad flickering flame tongues and a jagged outer contour; it is not built from thin rods, beam lines or detached particles.
- The aura is client-side and rendered in the same camera-relative world pass as the existing Time Erase scene.
- The aura's appearance and in-game visibility still require a live Minecraft visual check.
