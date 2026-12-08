# Time Erase 3D fracture chain and render visibility — verification notes

## Implemented activation timeline

- Ticks 0–34 (0.00–1.70 s): the established opening sequence and world rendering remain unchanged.
- Tick 35 (1.75 s): the existing white flash remains unchanged; the 36 existing large slab meshes become visible and their 3D fracture geometry is already present.
- Ticks 35–53 (1.75–2.65 s): large slabs break into medium fragments. Their appearance is staggered by at most four ticks and remains clustered around each parent slab.
- Ticks 53–64 (2.65–3.20 s): medium fragments break into two small chips each.
- Ticks 64–80 (3.20–4.00 s): small chips fade away; all three fragment tiers are gone at tick 80.
- Existing activation audio, white flash, ground-crack start and camera-shake timing are not changed.

## Fragment counts and placement

- The original large-slab generator call remains `createGroundFragmentTier(level, random, 36, 0)`. Its ring placement, sampling, radius, sizes and orientations were not edited in this change.
- Each large slab generates three child medium chunks (up to 108 total).
- Each medium chunk generates two child small chips (up to 216 total).
- Medium and small children are placed locally relative to their parent fragment; they do not get a new scatter across the 30-block radius.
- All three tiers use unique procedural low-poly mesh geometry and the same sampled block material. No PNG crack cards or decal overlays are used.
- Large pieces now always receive their concave 3D impact dent / branching mesh-groove treatment; medium pieces receive it for a majority of generated meshes.

## Visibility correction and filters

- The custom fragment renderer is called from the existing `LevelRenderer.renderLevel` TAIL injection, after Roundabout's level-finish callbacks and normal world render batches. It no longer relies on the earlier intermediate `endLastBatch` ordinal hook.
- Standard Minecraft particles are suppressed while Time Erase is active. The custom mesh fragments are rendered separately and remain visible.
- Dropped item entities and experience orbs are suppressed.
- Chest, ender-chest and other inventory/container block entities are suppressed.
- Beds, hoppers, brewing stands, barrels, shulker boxes, furnaces, dispensers, lecterns, beehives, jukeboxes, chiseled bookshelves and decorated pots are filtered from block rendering.
- Roundabout's legacy whole-block terrain-fragment renderer remains suppressed, preventing old block models such as beds from floating in the void.

## Verification limits

- GitHub Actions applies the patch to the pinned Roundabout source and compiles the Fabric 1.20.1 JAR using Java 17.
- A successful CI build verifies patch application and compilation only. It does not prove that the visual effect is correct in a live Minecraft session.
- The large-slab coordinates are intentionally unchanged; the in-game check must confirm whether moving the mesh draw to the completed render pass makes them visible.
