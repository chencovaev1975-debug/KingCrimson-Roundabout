# Time Erase slab visibility fix — verification notes

## Implemented timeline

- Ticks 0–34 (0.00–1.75 s): ordinary world blocks remain visible.
- Tick 35 (1.75 s): slab field appears in the late internal LevelRenderer pass, while the camera-transformed pose is active; block brightness rises to 1.85x.
- Ticks 35–36 (1.75–1.85 s): 0.10-second texture-preserving brightness lift.
- Tick 37 (1.85 s): ordinary chunk layers are suppressed, revealing the cosmic gaps between plates.
- Ticks 78–79 (3.90–4.00 s): slab field fades away.
- Tick 80 (4.00 s): only the native cosmic skybox remains.
- Camera shake timing remains unchanged at 2.30 seconds.

## Rendering corrections

- The previous draw call was at renderLevel TAIL, after the renderer's internal camera transform had been restored. The meshes use camera-relative world coordinates. Rendering was moved to the later internal renderLevelLead injection, immediately before the second endLastBatch, when the camera pose remains active and normal terrain has already been drawn.
- Removed the mismatched manual forward-vector filter; normal GPU frustum clipping handles visibility.
- Slabs now sample terrain height per cell instead of sharing the player's centre height, preventing them from being buried on slopes.
- Top faces are grouped before bevel triangles so all upper faces receive the correct top texture mapping.

## Geometry

- 4.35-block irregular slabs, 0.18–0.30-block bevelled bodies and shallow unique fractures.
- Top faces remain nearly level, approximately 1–2 cm above the local ground plane.

## Verification status

GitHub Actions must compile the updated patch and Fabric JAR. A real Minecraft in-game test is still required to confirm rendering and visual appearance.
