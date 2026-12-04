# Time Erase fractured-surface update — verification notes

## Implemented timeline

- Ticks 0–38 (0.00–1.95 s): ordinary world blocks remain visible.
- Ticks 39–40 (1.95–2.05 s): normal world chunks receive an overbright white flash.
- Tick 41 (2.05 s): normal chunk rendering is suppressed and the custom 30-block surface field appears.
- Ticks 41–77: broad, irregular, low-profile stone plates remain visible over the native cosmic skybox.
- Ticks 78–79 (3.90–4.00 s): the plate field fades out.
- Tick 80 (4.00 s): only the native cosmic skybox remains.
- Camera shake timing remains unchanged and still starts at tick 46 (2.30 s).

The field uses deterministic shared polygon edges, then insets each plate so neighboring slabs remain separate. Their tops share a common plane with no more than roughly 2 cm of visible relief/hover. Geometry is client-side; no blocks, collision, or server entities are modified.

## Verification status

GitHub Actions will compile this source against the pinned Fabric 1.20.1 / Roundabout 3.7.3 checkout. An in-game visual test is still required to confirm appearance and tune the mesh if needed.
