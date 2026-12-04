# King Crimson — Clean Cosmic Time Erase

Personal modified Roundabout build for Minecraft Java 1.20.1 / Fabric, based on the feature-complete build from November 23 (build #147).

## Time Erase visuals

- The original Roundabout six-face cosmic skybox remains the only world background during Time Erase, including its existing fade in and fade out.
- Ordinary world chunks remain hidden for the ability duration.
- No world-block capture or re-rendering is performed.
- No ground cracks, cracked blocks, block shards, floating debris, or rock meshes are spawned or rendered.
- The existing screen-space neon transition is retained unchanged.
- The existing red future-position projections and their smoothing/residue remain enabled.
- The short vertical camera shake remains at its existing timing.
- No King Crimson aura is added.
- Time Erase remains local/client-side for the visual effects; world blocks, collision, entities, and server state are not modified.

## Audio and ability behavior

- Keeps the existing custom Time Erase activation recording in Minecraft-compatible Ogg Vorbis.
- Keeps the original Time Erase ending sound.
- Keeps the existing Diavolo theme timing and stop behavior.
- Keeps the local Time Erase sound isolation: ordinary world sounds are muted while the allowed activation/end, theme, and local King Crimson/player hit sounds remain audible.
- Keeps the 28-second Time Erase duration and 30-second cooldown settings from the base build.

## Build and install

GitHub Actions checks out Roundabout at pinned revision `16ae85aa2338269192923418ad42930215a74f0c`, applies this patch, and builds the Fabric jar with Java 17.

This output is a modified Roundabout jar, not a standalone addon. Install it with the dependencies normally required by Roundabout, and remove the original Roundabout jar from `mods` so there is only one copy.

## Credits

Upstream source: https://github.com/Hydraheads/RoundaboutMod  
The upstream license and attribution are retained in the built jar. This is an unofficial personal modification and is not affiliated with the Roundabout authors or JoJo's Bizarre Adventure rights holders.
