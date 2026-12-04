# Time Erase individually generated 3D debris — verification notes

## Implemented timeline

- Ticks 0–34 (0.00–1.75 s): ordinary world blocks remain visible.
- Tick 35 (1.75 s): individually generated 3D fragments appear in the late internal LevelRenderer camera pass, at the same moment as the block-brightening pulse.
- Ticks 35–36 (1.75–1.85 s): 0.10-second texture-preserving brightness lift at 1.85x.
- Tick 37 (1.85 s): normal chunk layers are suppressed, opening the cosmic gaps between fragments.
- Ticks 78–79 (3.90–4.00 s): debris fades away.
- Tick 80 (4.00 s): only the native cosmic skybox remains.
- Camera shake remains at 2.30 seconds; existing sound and transition hooks are not changed.

## Geometry

- Uses the unique low-poly `createRockMesh` generator for each fragment, not the flat grid-plate mesh.
- Every fragment owns its own vertices/faces, bevels/chips, optional crater damage, source surface block texture and transform.
- Independent yaw is random across 360 degrees. Pitch and roll independently receive positive/negative tilts, including some stronger 27–39 degree inclines.
- Size tiers: 22 large, 26 medium and 52 small fragments across the 30-block radius.
- A spacing check prevents fragments from intersecting; each centre is height-sampled from the terrain below it.
- Weak hover remains under 2 cm. There is no strong spinning or launch animation.

## Rendering

- Uses the late internal LevelRenderer pass while the camera-transformed PoseStack is active.
- Mesh faces are emitted as degenerate quads because `entityTranslucent` expects QUADS; each face is still a genuine 3D triangle.
- The actual block particle texture is sampled per fragment from the solid block at its anchor.

## Verification status

GitHub Actions must compile the updated patch and Fabric JAR. A real Minecraft in-game test is still required to confirm appearance and tune the geometry if needed.
