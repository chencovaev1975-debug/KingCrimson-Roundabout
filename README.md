# King Crimson — Clean Cosmic Time Erase

Personal modified Roundabout build for Minecraft Java 1.20.1 / Fabric. Based on the latest successful single-scene build before the separate B-key Time Erase scene was introduced.

## Time Erase visuals

- Roundabout's native six-face cosmic skybox remains the only world background during Time Erase, including the existing fade in and fade out.
- Ordinary world blocks remain visible at activation and throughout the opening 2.30 seconds.
- At 2.30 seconds, on the same tick the camera shake begins, world blocks smoothly darken into the cosmic void over 0.15 seconds; chunk rendering is then suppressed.
- When Time Erase ends, normal world rendering is restored immediately without a delayed fade-in.
- The client does not scan or re-render block geometry; no cracks, shards, debris, rocks, or aura are created.
- No surface cracks, fractured blocks, block shards, floating debris, or rock meshes are created or rendered.
- The existing screen-space neon transition is retained unchanged.
- Existing red future-position projections, smoothing, body offset, and subtle residue remain enabled.
- The vertical camera shake still begins at 2.30 seconds and has been reduced further to a very subtle amplitude.
- The King Crimson aura layer remains removed.
- These visual effects are client-side; no block states, collision, entities, or server world state are modified.

## Audio and ability behavior

- Keeps the existing custom Time Erase activation recording in Minecraft-compatible Ogg Vorbis.
- Keeps the original Time Erase ending sound.
- Keeps the existing Diavolo theme timing and stop behavior.
- Keeps local Time Erase audio isolation, allowing activation/end sounds, the theme, and the player's own nearby King Crimson attacks while muting ordinary world sounds.
- Keeps the established Time Erase duration and cooldown settings from the base build.

## Build and install

GitHub Actions checks out Roundabout at pinned revision `16ae85aa2338269192923418ad42930215a74f0c`, applies this patch, and builds the Fabric jar with Java 17.

This output is a modified Roundabout jar, not a standalone addon. Install it with the dependencies normally required by Roundabout, and remove the original Roundabout jar from `mods` so there is only one copy.

## Credits

Upstream source: https://github.com/Hydraheads/RoundaboutMod  
The upstream license and attribution are retained in the built jar. This is an unofficial personal modification and is not affiliated with the Roundabout authors or JoJo's Bizarre Adventure rights holders.
