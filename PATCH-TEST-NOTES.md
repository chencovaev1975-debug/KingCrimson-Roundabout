# Time Erase debris-only fracture cascade

## Scope

- Only client-side debris generation, geometry, visibility and breakup timing are changed.
- The pink transition, Stand/character visuals, aura, sound routing, camera shake, existing world-crack network and hide-world timing are untouched.

## Debris shape and source

- One large, thin, irregular 3D plate is generated for each exposed solid top-surface block in a 10-block radius around the player (up to approximately 314 surface columns on flat terrain).
- Each large plate uses the source block's actual top-surface material.
- Plate silhouettes use 3–5 uneven polygon points with pointed tips, shallow 3D thickness and separate side faces. They are not cubes, spheres, or vanilla block particles.
- Pieces remain near their source block. The animation is a crumble, not a long projectile-like launch.

## Breakup sequence

- 1.75 s (tick 35): large surface plates appear with the existing white flash.
- 1.90–2.00 s (ticks 38–40): each large plate breaks into 3 medium pieces.
- 2.10–2.20 s (ticks 42–44): each medium piece breaks into 8 small chips.
- 2.50–2.75 s (ticks 50–55): small chips fade out quickly.
- On a flat 10-block-radius field, the generated target is approximately 314 large plates, 942 medium pieces and 7,536 small chips. Actual counts depend on valid exposed terrain columns.

## Performance safeguards

- Only the 10-block debris field is used; the separate 30-block world/scene settings are unchanged.
- The debris renderer rejects pieces outside its distance and camera-forward visibility checks.
- Block-atlas sprites are cached per source block state for each draw pass.
- Small fragments use thin low-polygon meshes without expensive crater/crack geometry.

## Verification

- GitHub Actions verifies patch application, source compatibility and JAR packaging.
- It cannot prove the in-game visual appearance or FPS. Those still require a live Minecraft gameplay test.
