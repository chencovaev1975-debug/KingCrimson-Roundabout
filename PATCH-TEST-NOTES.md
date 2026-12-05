# Time Erase large 3D debris visibility correction — verification notes

## Implemented timeline

- Ticks 0–34 (0.00–1.75 s): ordinary world blocks remain visible.
- Tick 35 (1.75 s): 36 large individual 3D fragments appear in a late LevelRenderer camera-relative pass; block brightness lifts at the same time.
- Ticks 35–36: texture-preserving brightness lift at 1.85x.
- Tick 37 (1.85 s): ordinary chunk layers are suppressed, so only the cosmic sky and large fragments remain.
- Ticks 78–79 (3.90–4.00 s): large fragments fade out.
- Tick 80 (4.00 s): only the native cosmic skybox remains.
- Camera shake remains at 2.30 seconds; existing sound and screen-transition timing are preserved.

## Render-order correction

The previous mesh draw was inserted into Roundabout's first `endLastBatch` pass (`ordinal=0`). That point is early enough for later world geometry to overdraw the fragments. The new `roundabout$renderTimeEraseDebris` injection draws at the second batch boundary (`ordinal=1`), after the main terrain/entity pass while the camera-relative PoseStack is still in scope. The existing `renderLevel` TAIL hook now only restores the camera shake.

Fragments use `entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS)` rather than a translucent entity pass, giving solid opaque stone faces with backface culling disabled. They flush their own render type immediately.

## Geometry and texture

- Exactly 36 large meshes are generated; medium and small tiers stay disabled.
- Every fragment has its own `RockMesh` vertices/faces, size, material, yaw, pitch and roll.
- Large pieces now sit slightly farther out of the terrain, while their lower halves remain embedded.
- Each face uses a dominant-axis UV projection rather than the same triangular UV patch, so texture maps across the actual facet.

## Verification status

GitHub Actions must compile the updated source and produce a JAR. The new JAR will be inspected for the ordinal-1 render hook, the opaque no-cull render type and the large-only generator. A live Minecraft visual test remains necessary to confirm the final image.
