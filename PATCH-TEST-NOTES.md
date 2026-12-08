# Time Erase grounded 3D rock crumble

## Scope

- Only debris placement, debris motion, staged crumble timing and camera-shake duration are changed.
- The pink transition, Stand/character visuals, aura, sound routing, 1.60 s ground-crack start and world-hide timing are left untouched.

## Shape and placement

- Large pieces are generated from exposed ground columns within a 13-block radius.
- A 5-block near-player clearance and a camera-forward exclusion corridor prevent large boulders from spawning directly around the player or directly in front of the current view.
- Each large boulder uses its actual lowest mesh vertex to calculate the world Y position, so its bottom rests on the sampled surface instead of being placed at an approximate floating height.
- Large boulders no longer receive artificial lift or hover motion before the crumble.
- Large pieces remain irregular volumetric 3D boulders with substantial width, height and depth; they are not thin plates.
- Child fragments launch farther and use a sharper initial easing so the debris movement coincides with the start of camera shake.
- There is no purple underglow.

## Hard debris limit and cascade

- Maximum generated mesh count: **300 total** (up to 100 large, 140 medium and 60 small meshes).
- 1.75 s (tick 35): large boulders appear settled on the ground.
- 2.30–2.50 s (ticks 46–50): large boulders crumble into medium chunks during the shatter flash.
- 2.50–3.10 s (ticks 50–62): medium chunks crumble into smaller angular fragments.
- 3.10–4.00 s (ticks 62–80): small fragments fade out gradually.
- Camera shake begins on the same 2.30 s tick as the debris launch and now ends at 4.20 s, one second later than before.

## Performance and verification

- The three fragment lists remain capped at 300 meshes combined.
- The fragment renderer retains distance/view checks and a translucent block-atlas pass per tier.
- GitHub Actions verifies patch application, source compatibility and JAR packaging.
- Build success does not prove in-game visual fidelity or FPS; those still need a live Minecraft gameplay test.
