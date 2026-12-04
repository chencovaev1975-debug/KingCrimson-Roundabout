# King Crimson — Clean Cosmic Time Erase

Personal modified Roundabout build for Minecraft Java 1.20.1 / Fabric. Based on the latest successful single-scene build before the separate B-key Time Erase scene was introduced.

## Time Erase visuals

- Roundabout's native six-face cosmic skybox remains the only world background during Time Erase, including the existing fade in and fade out.
- Ordinary world blocks remain visible through the opening 1.95 seconds.
- At 1.95 seconds, normal world blocks receive an extremely sharp white overexposure flash lasting 0.10 seconds.
- At 2.05 seconds, normal chunks are hidden and replaced by large, angular, low-profile 3D stone plates in a 30-block circular radius.
- The plates are separate neighboring polygons with irregular sharp edges, beveled sides, and individual shallow 3D fractures. They are packed close together but never stacked or intersecting.
- Plate tops remain almost level: small facet differences and weak hovering stay within roughly 2 cm. There is no strong rotation or launch animation.
- Narrow gaps between the slabs reveal the native cosmic skybox.
- The slab field fades away from 3.90 to 4.00 seconds, leaving only the native cosmic skybox at 4.00 seconds.
- The existing subtle camera shake still begins at 2.30 seconds; normal world rendering returns immediately when Time Erase ends.
- The geometry is client-side only: no block states, collision, entities, or server world state are modified.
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
