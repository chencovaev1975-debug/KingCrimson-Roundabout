# King Crimson — Clean Cosmic Time Erase

Personal modified Roundabout build for Minecraft Java 1.20.1 / Fabric. Based on the latest successful single-scene build before the separate B-key Time Erase scene was introduced.

## Time Erase visuals

- Roundabout's native six-face cosmic skybox remains the only world background during Time Erase, including the existing fade in and fade out.
- Ordinary world blocks remain visible through 1.75 seconds.
- At 1.75 seconds, their textures and faces receive a 0.10-second brightness lift. They become noticeably whiter, but are not covered by a solid-white flash.
- At that exact same 1.75-second moment, large, sharp 3D stone plates appear in a 30-block circular radius.
- The plate draw runs in the late internal LevelRenderer pass with the camera transform active, after normal terrain has been drawn.
- Each slab samples its own local terrain height so slopes do not bury the whole field.
- The plates are broad, irregular slabs rather than small square tiles, with thick bevelled sides and distinct shallow branching fractures. They sit close together without stacking or intersecting.
- Plate tops remain almost level relative to the terrain beneath each plate, about 1–2 cm above the local surface. Hovering is barely perceptible; there is no strong rotation or launch animation.
- After the 0.10-second brightness pulse, the gaps between plates reveal the native cosmic skybox.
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
