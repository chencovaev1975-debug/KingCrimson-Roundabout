# Time Erase first-cut debris visibility and fracture cascade

## Fracture sequence (relative to the existing activation sound)

- 0.00 s: the existing activation sound starts; it is not modified.
- 1.60 s: the existing world-surface crack phase starts; it is not modified.
- 1.75 s (tick 35): the existing white flash remains unchanged. The 36 large slabs appear with pre-built concave, volumetric 3D damage visible immediately.
- 1.75–2.55 s (ticks 35–51): large slabs crumble into three medium angular 3D shards each. This transition is quick and readable, not a long crack-growth animation.
- 2.55–3.05 s (ticks 51–61): medium shards crumble into two smaller chips each.
- 3.05–3.55 s (ticks 61–71): small chips continue separating.
- 3.55–4.00 s (ticks 71–80): the small chips fade fully. All debris is gone by the end of the existing approximately four-second activation sound.
- Existing chunk hide timing (1.85 s), white flash, activation audio, camera shake, theme timing, ability duration and cooldown are not changed.

## Why the large slabs were not visible

A regression in the previous patch moved mesh rendering to the `renderLevel` TAIL hook. By that point Minecraft has already popped the camera-rotation transform from the incoming pose stack, while the fragment renderer still supplies camera-relative world coordinates. The render call could therefore compile and execute without producing visible geometry. The renderer is now called before the second `endLastBatch` flush, while the camera transform is still active. The TAIL hook only restores the camera-shake translation. No fragment coordinates, ring radii, count or placement logic are changed.

The previous fragment culling used a three-dimensional camera distance. Because placement is already limited to a 30-block horizontal radius, a vertical height difference could incorrectly cull otherwise valid pieces. The renderer now checks the horizontal radius only. The 36 large slab positions, radii, and existing placement algorithm are unchanged.

The final render call remains active through `renderTimeErase()`'s existing fade window and no longer requires the transient `ClientUtil.isUsingTimeErase` input flag after the local effect starts.

## Cleanup during the cut

- The client ParticleEngine render pass is suppressed, hiding vanilla and mod particles using that engine. The custom 3D stone meshes render independently.
- Experience-orb entities and dropped item entities are not rendered.
- All block-entity models are suppressed, including chests, ender chests, hoppers, brewing stands, barrels and shulker boxes.
- Ordinary chunk geometry still hides at its existing 1.85-second point; legacy Roundabout TerrainFragments remain suppressed.
- Beds are hidden with ordinary chunk geometry when the world disappears.

## Geometry

- The existing 36 large slab meshes and placements are kept.
- Each large slab has an actual 3D concave dent, raised chipped lip and irregular branching grooves; these are mesh changes, not image overlays.
- Three medium 3D meshes are generated as children of every large slab; two small 3D chips are generated as children of every medium shard.
- The child pieces have independent irregular geometry, texture/material, rotations and short parent-to-child separation animation.

## Verification status

GitHub Actions compilation verifies source compatibility and Mixin application. It cannot prove the live Minecraft image. A gameplay capture is still necessary to confirm the final image and the perceived sound synchronization.
