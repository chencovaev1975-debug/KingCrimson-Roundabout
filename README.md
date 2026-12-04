# King Crimson — Clean Cosmic Time Erase

Personal modified Roundabout build for Minecraft Java 1.20.1 / Fabric. Based on the latest successful single-scene build before the separate B-key Time Erase scene was introduced.

## Time Erase visuals

- Roundabout's native six-face cosmic skybox remains the only world background during Time Erase, including the existing fade in and fade out.
- Ordinary world chunks remain hidden for the ability duration.
- The client no longer scans or re-renders world blocks during Time Erase.
- No surface cracks, fractured blocks, block shards, floating debris, or rock meshes are created or rendered.
- The existing screen-space neon transition is retained unchanged.
- Existing red future-position projections, smoothing, body offset, and subtle residue remain enabled.
- The existing brief vertical camera shake remains at its original timing.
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
