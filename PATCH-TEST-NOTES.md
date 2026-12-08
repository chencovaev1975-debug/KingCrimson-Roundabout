# Time Erase fracture visibility, motion and activation audio

## Sequence

- 0.00 s: the original Time Erase activation sound plays on the V activation request.
- 1.60 s (tick 32): the existing world-surface crack phase starts; crack geometry and topology are unchanged.
- 1.75 s (tick 35): the white flash reveals 36 medium 3D fragments. Large slab meshes are not rendered.
- 2.55 s (tick 51): medium fragments begin handing off to 72 smaller chips (2 per medium fragment).
- 3.05 s (tick 61): only small fragments remain.
- 3.55–4.00 s (ticks 71–80): small fragments fade out.

## Fragment count and visibility

- The target is now exactly 36 main medium fragments: one medium fragment per each of 36 ground anchors.
- A deterministic three-ring fallback fills any missing anchors if terrain heightmap sampling fails, so the count does not silently collapse on uneven or partially unloaded terrain.
- The minimum vertical placement remains bounded to 3 blocks below the player's feet to avoid the previous deeply buried outlier. Higher local terrain is no longer clamped down to player height, which could bury fragments inside elevated surfaces.
- Fragment rendering is moved to immediately AFTER the first LevelRenderer opaque-world batch flush. The original active camera-relative PoseStack is retained, but opaque terrain can no longer be drawn over the custom fragment meshes afterward.
- Fragments retain individual low-poly meshes, material sampling and random 3-axis orientation. Crack generation is untouched.

## Motion

- Medium fragments travel a shorter radial distance: start offset 0.18–0.25 of the anchor scale, final offset 0.56–0.72 of the anchor scale.
- Their interpolation uses an ease-out cubic power curve: the first movement is sharp and fast, then the speed falls smoothly toward a slow stop.
- Medium fragments receive a small upward lift rather than drifting downward into the surface.
- The same fast-start / slow-stop curve is used for the small-fragment handoff.

## Audio

- The server's immediate owner-side activation sound is no longer suppressed.
- The delayed client-side replay at tick 35 has been removed, preventing the 3-second delay and avoiding a duplicate activation sound.
- The Diavolo theme timing and Time Erase end sound are unchanged.

## Verification

GitHub Actions confirms patch application, source compatibility and JAR packaging. It does not prove that the rendered result is correct in a live Minecraft session; that still requires a gameplay test.
