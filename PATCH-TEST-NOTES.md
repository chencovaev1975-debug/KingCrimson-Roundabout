# Time Erase V and B variants

## V key — original effect
- Preserve the original V activation recording (`time_erase_full.ogg`).
- Restore the original moving terrain fragments: capture them on V activation and render them only while the V scene is active.
- Preserve the original V second-track cue.
- Keep the existing King Crimson pink screen transition and red future-image layer unchanged.

## B key — cosmic-only variant
- Keep the original six-face cosmic skybox.
- Do not capture or render terrain fragments, stone debris, fractures, aura, or camera shake.
- Keep the original pink King Crimson transition frames `frame_0.png`–`frame_9.png` at 0.50 seconds.
- World blocks fade from 1.35 seconds and are fully hidden at 1.50 seconds.
- Play the supplied recording through a separate B-only event; never replace V's original recording.
- The separate `time_erase_pvp_main.ogg` track starts at 3.75 seconds.
- The B scene duration remains 265 ticks (13.25 seconds).

## B activation audio asset
- The supplied 2.74-second recording is packaged as Minecraft-compatible mono Vorbis (32 kbps, 32 kHz).
- Required path: `patches/assets/time_erase_b_activation.ogg`.
- Expected size: 12,739 bytes. Expected SHA-256: `66e95988434636317ae84387a195ec9b81d6db82aad174a47405b4cc5fd2e66d`.
- CI refuses to publish a mod if this exact file is missing or mismatched.

## Verification
- GitHub Actions checks patch application, compilation and the exact B OGG inside the built JAR.
- In-game V/B separation and sound playback still need a live Minecraft test.
