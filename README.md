# King Crimson — Clean Cosmic Time Erase

Personal modified Roundabout build for Minecraft Java 1.20.1 / Fabric. Based on the latest successful single-scene build before the separate B-key Time Erase scene was introduced.

## Time Erase visuals

- Roundabout's native six-face cosmic skybox remains the only world background during Time Erase, including the existing fade in and fade out.
- Ordinary world blocks remain visible through 1.75 seconds.
- At 1.75 seconds, their textures and faces receive a 0.10-second brightness lift. They become noticeably whiter, but are not covered by a solid-white flash.
- At that exact same 1.75-second moment, the surface breaks into individually generated volumetric 3D rock fragments across a 30-block radius.
- Every fragment gets its own low-poly mesh: independently randomized 5–7-sided rings, chipped vertices, top and bottom caps, irregular faces, and optional real concave impact dents/branching cracks. No PNG cards, decals, or shared repeated mesh.
- Every piece has a separate random yaw, pitch and roll. Some lean down into the ground, some lift one edge upward, and others lie on a diagonal; the orientations are static, not a spinning animation.
- Exactly 36 large slabs retain the same existing positions, placement rings, scales and 30-block distribution.
- At 1.75 seconds, each large slab already displays its own recessed volumetric 3D fracture geometry; the cracks are not PNG cards, decals or overlays.
- From 1.75–2.55 seconds, the 36 large slabs crumble into three medium angular shards per slab.
- From 2.55–3.05 seconds, each medium shard breaks into two smaller 3D chips. The chips continue to separate until 3.55 seconds and fade completely by 4.00 seconds.
- Medium and small pieces are generated from their parent fragments; the 36 large fragment placements are not resampled or repositioned.
- Each piece takes its atlas particle texture from the actual solid surface block at its own location. Individual faces use a dominant-axis UV projection, so stone texture follows each 3D face instead of repeating one triangular texture crop.
- After the 0.10-second brightness pulse, the gaps between plates reveal the native cosmic skybox.
- The slab field fades away from 3.90 to 4.00 seconds, leaving only the native cosmic skybox at 4.00 seconds.
- The existing subtle camera shake still begins at 2.30 seconds; normal world rendering returns immediately when Time Erase ends.
- Debris uses an opaque, double-sided cutout render type and is drawn in the late camera-relative LevelRenderer pass before the second endLastBatch flush, while the camera rotation transform is still active. The TAIL hook only restores the camera-shake translation.
- Roundabout's legacy whole-block terrain fragments are suppressed during Time Erase, so beds and other recognisable block models cannot linger in the void.
- Dropped item entities, experience orbs, all standard ParticleEngine particles, and all block-entity models are hidden for the same scene window; living entities and their red future projections remain visible.
- The 36 large 3D slabs are assigned to three staggered radial rings (near, middle and outer), with per-piece scale, shape and independent 3-axis tilt; fallback sampling searches for a valid ground anchor if a ring position is unavailable.
- The geometry is client-side only: no block states, collision, entities, or server world state are modified.
- The existing screen-space neon transition is retained unchanged.
- Existing red future-position projections, smoothing, body offset, and subtle residue remain enabled.
- The vertical camera shake still begins at 2.30 seconds and has been reduced further to a very subtle amplitude.
- A client-side, continuous three-layer neon-magenta flame shell surrounds the local player throughout Time Erase. It uses broad connected mesh surfaces with a ragged, upward-flickering flame edge; it does not spawn orbiting rods, beams, stick particles or detached streaks.
- These visual effects are client-side; no block states, collision, entities, or server world state are modified.

## Audio and ability behavior

- The first original Time Erase recording starts immediately when V activates the ability (2.507755 s).
- After it ends, the second original recording starts after a 1.0 s pause (about 3.50 s after activation); its duration is 9.473741 s.
- Time Erase lasts 260 ticks (13.00 s), matching the combined 12.981496 s audio sequence to the nearest 20 TPS tick.
- The local player's automatic Roundabout V-key activation copy is suppressed so it cannot overlap the two scheduled tracks; remote observers retain the normal positional activation sound.
- Keeps the original Time Erase ending sound.
- Keeps the existing Diavolo theme timing and stop behavior.
- Keeps local Time Erase audio isolation, allowing activation/end sounds, the theme, and the player's own nearby King Crimson attacks while muting ordinary world sounds.
- Keeps the established cooldown settings.

## Build and install

GitHub Actions checks out Roundabout at pinned revision `16ae85aa2338269192923418ad42930215a74f0c`, applies this patch, and builds the Fabric jar with Java 17.

This output is a modified Roundabout jar, not a standalone addon. Install it with the dependencies normally required by Roundabout, and remove the original Roundabout jar from `mods` so there is only one copy.

## Credits

Upstream source: https://github.com/Hydraheads/RoundaboutMod  
The upstream license and attribution are retained in the built jar. This is an unofficial personal modification and is not affiliated with the Roundabout authors or JoJo's Bizarre Adventure rights holders.
