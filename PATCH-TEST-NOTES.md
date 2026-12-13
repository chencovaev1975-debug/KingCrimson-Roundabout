# Current Time Erase (B) scene

## Visuals

- Keep the original Roundabout six-face cosmic skybox.
- Keep the original pink King Crimson screen transition: the same ten `frame_0.png`–`frame_9.png` images, unchanged at 0.50 seconds.
- Do not render terrain chunks, stone debris, fracture fragments, or the player aura.
- Do not register the Time Erase camera-shake mixin.
- World blocks fade smoothly from 1.35 seconds and are fully hidden at 1.50 seconds. Block entities and dropped world clutter follow the same hide timing.
- The existing red future-image layer remains enabled.
- All scene rendering changes are client-side; the server world and actual blocks are not modified.

## Audio

- Replace the activation recording with the newly supplied OGG.
- The activation track starts immediately when Time Erase begins.
- Keep the separate `time_erase_pvp_main.ogg` track. It starts at 3.75 seconds, preserving approximately one second after the new 2.74-second activation sound.
- The ability runs for 265 ticks (13.25 seconds), allowing both tracks to finish.
- Existing end sound and allowed local King Crimson combat audio remain routed as before.

## Build and verification

- The build checks the uploaded activation OGG before compiling and verifies the exact OGG bytes inside the built Fabric JAR.
- GitHub Actions verifies patch application, source compatibility, compilation and JAR packaging.
- In-game visual timing and actual sound playback still require a live Minecraft test.
