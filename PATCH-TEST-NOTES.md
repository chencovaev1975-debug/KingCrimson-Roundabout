# Time Erase large 3D debris visibility fix — verification notes

## Implemented timeline

- Ticks 0–34 (0.00–1.75 s): ordinary world blocks remain visible.
- Tick 35 (1.75 s): 36 individually generated large 3D fragments appear in the late internal LevelRenderer camera pass, together with the brief block-brightening pulse.
- Ticks 35–36 (1.75–1.85 s): 0.10-second texture-preserving brightness lift at 1.85x.
- Tick 37 (1.85 s): ordinary chunk layers are suppressed, revealing cosmic gaps around the fragments.
- Ticks 78–79 (3.90–4.00 s): large fragments fade away.
- Tick 80 (4.00 s): only the native cosmic skybox remains.
- Camera shake remains at 2.30 seconds; existing sound and screen transition code is unchanged.

## Quantity and geometry

- Exactly one size tier is generated: 36 large meshes. Medium and small tiers are not called.
- Each fragment uses its own unique `createRockMesh` output with 5–7-sided rings, chipped vertices, top and bottom caps, irregular faces and optional concave hammer dents/branching cracks.
- Large fragment scale is 1.55–2.05, making each piece roughly 3–5 blocks across depending on mesh profile.
- Each fragment has its own random yaw plus independent positive/negative pitch and roll. Some edges angle down into the ground while others lift up.
- Spacing prevents the meshes from intersecting. Anchors are sampled over a 30-block radius and use the local terrain block's texture.
- Hover stays weak, 0.6–2 cm; there is no strong spinning or launch animation.
- Roundabout's default tiny one-block Time Erase fragments are disabled while the dedicated large field is active.

## Rendering correction

- The previous draw call was appended to renderLevel TAIL, after the camera pose had been restored. The new draw call is appended to the late `roundabout$renderLevelLead` injection at the first `endLastBatch` call, matching the camera-relative pass used by Roundabout afterimages.
- The TAIL hook only removes the temporary camera shake.

## Verification status

GitHub Actions must compile the updated patch and Fabric JAR. A real Minecraft in-game test is still required to confirm appearance and tune the geometry if needed.
