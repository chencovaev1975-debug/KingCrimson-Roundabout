# Time Erase oversized stone debris

## Scope

- Only debris generation, geometry, visibility and breakup timing are changed.
- The pink transition, Stand/character visuals, aura, sound routing, camera shake, existing world-crack network and hide-world timing are untouched.

## Reference-matched appearance

- The debris field spans a 13-block radius around the player.
- The visible effect is capped at **300 total meshes**: up to 200 large slabs, 65 medium plates and 35 small chips.
- Large pieces are wide, thin, irregular 3D stone plates, generally several blocks across, with 4–6 angular sides and visible thickness.
- Most slabs stay just above the broken surface; a smaller share rises into the air at varied heights and tilts.
- All fragments use a neutral dark-grey stone texture and grayscale face shading. There is no purple underglow or colored emissive light beneath them.
- Dark gaps between separated slabs reveal the already-hidden world/void.

## Breakup sequence

- 1.75 s (tick 35): large slabs appear with the existing white flash.
- 1.90–2.40 s (ticks 38–48): selected medium plates peel away while the large slabs remain visible.
- 2.40–2.90 s (ticks 48–58): 35 small chips appear as accents; large slabs remain the dominant visual mass.
- 3.40–4.00 s (ticks 68–80): all debris fades away.

## Performance safeguards

- The generated fragment lists have a hard combined ceiling of 300 meshes; the previous multi-thousand-chip cascade is removed.
- The renderer keeps distance and camera-forward visibility checks.
- Geometry is low-poly; large pieces use broad, thin polygon meshes rather than detailed block models or vanilla block particles.

## Verification

- GitHub Actions verifies patch application, source compatibility and JAR packaging.
- It does not measure live-game FPS or prove the final in-game appearance. Those still require a Minecraft gameplay test.
