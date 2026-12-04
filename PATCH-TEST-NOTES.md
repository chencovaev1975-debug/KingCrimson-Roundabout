# Time Erase visible fractured-surface fix — verification notes

## Implemented timeline

- Ticks 0–34 (0.00–1.75 s): ordinary world blocks remain visible.
- Ticks 35–36 (1.75–1.85 s): block shader brightness is lifted to 1.85x, preserving surface textures and face detail; no white overlay is used.
- Tick 35 (1.75 s): the large fractured slab field appears in the same frame as the brightness lift.
- Tick 37 (1.85 s): ordinary chunk layers are suppressed, so the gaps between slabs reveal the native cosmic skybox.
- Ticks 78–79 (3.90–4.00 s): slab field fades away.
- Tick 80 (4.00 s): only the native cosmic skybox remains.
- Camera shake timing remains unchanged at 2.30 seconds.

## Rendering correction

The previous implementation injected slab drawing at the HEAD of `renderSky`. That happens before vanilla sky drawing and later world passes. This update moves slab drawing to the TAIL of `renderLevel`, after sky, chunks, entities and particles have completed, so the renderer cannot cover the plates afterward.

## Geometry correction

- Plate cell size increased from 2.45 to 4.35 blocks.
- Each slab has an irregular 8-vertex boundary, a thick 0.18–0.30-block bevelled body, and individual shallow fractures.
- Top surfaces remain within about 2 cm of the common ground plane; slabs do not stack, rotate, or launch.

The effect is client-side only. It does not alter block states, collision, entities, or server world data.

## Verification status

GitHub Actions must compile the updated source against the pinned Fabric 1.20.1 / Roundabout 3.7.3 checkout. A real in-game test is still required to confirm the final appearance.
