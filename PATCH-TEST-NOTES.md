# Time Erase massive 3D rock breakup

## Scope

- Only debris generation, geometry, mesh rendering and breakup timing are changed.
- The pink transition, Stand/character visuals, aura, sound routing, camera shake, existing world-crack network and hide-world timing are untouched.

## Shape and placement

- The debris field is sampled from exposed ground columns in a 13-block radius.
- Large pieces are **volumetric irregular boulders**, built from three offset vertex rings, a thick central body, top/bottom caps and connected chipped facets.
- The large mesh profiles have substantial height and depth; they are not thin plates or flat sheets.
- Large chunks are scaled to roughly 3–6 blocks wide, with different width/height/depth proportions and varied rotation.
- Most chunks remain close to the fractured surface; a smaller share rises into the air at varied heights.
- Neutral stone material and grayscale face shading are used; there is no purple underglow.

## Hard debris limit and cascade

- Maximum generated mesh count: **300 total**.
- Up to 100 large boulders.
- Up to 140 medium 3D chunks.
- Up to 60 smaller angular fragments.
- 1.75 s (tick 35): large boulders appear.
- 1.95–2.50 s (ticks 39–50): large boulders shrink/fade while medium chunks move apart from their parent positions.
- 2.50–2.90 s (ticks 50–58): medium chunks shrink/fade while small fragments emerge.
- 3.40–4.00 s (ticks 68–80): remaining debris fades out.
- Medium/small children use the same connected 3D rock mesh generator, at smaller scales.

## Performance and verification

- The previous thousands-of-chips cascade is removed; the three fragment lists are capped at 300 meshes combined.
- The fragment renderer uses distance/view checks and a single translucent block-atlas pass per tier.
- GitHub Actions verifies patch application, source compatibility and JAR packaging.
- Build success does not prove in-game visual fidelity or FPS; those still need a live Minecraft gameplay test.
