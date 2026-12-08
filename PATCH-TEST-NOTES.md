# Time Erase medium-fragment reveal and synchronized shatter audio

## Revised fracture sequence (relative to local Time Erase activation)

- 0.00 s: the standard Time Erase activation request begins; owner-side playback is deferred.
- 1.60 s: the existing world-surface crack phase starts; it is unchanged.
- 1.75 s (tick 35): the existing white flash, original Time Erase recording, and medium 3D fragments begin on the same client tick.
- No large slab meshes are rendered. Medium fragments start already separated around each anchor and spread outward.
- 2.55 s (tick 51): medium fragments begin handing off to their smaller chips.
- 3.05 s (tick 61): only small fragments remain.
- 3.55–4.00 s (ticks 71–80): small fragments fade out.

## Visibility and positioning corrections

- The custom debris render pass now uses a fresh PoseStack and explicitly applies the active camera quaternion. It no longer relies on LevelRenderer's incoming PoseStack after the renderer has unwound its camera rotation.
- The pass remains at LevelRenderer TAIL, but supplies its own camera-relative view matrix and the existing vertical shake offset.
- Medium fragments no longer start practically on top of their parent centre. Their initial radius and outward travel distance were increased so the pieces are visibly separated at reveal.
- Height-map outliers are clamped to within 3 blocks below / 2 blocks above the local player's feet, preventing a single fragment from appearing far beneath the player on a lower terrain column.
- The 30-block radial field, mesh topology, per-piece random orientation, material sampling and crack geometry remain intact.

## Audio synchronization

- The server's immediate owner-side time_erase_full playback is suppressed.
- The same original sound event is played client-side at tick 35, together with the white flash and the first medium fragments.
- The Diavolo theme timing and Time Erase end sound remain unchanged.

## Verification status

GitHub Actions compilation can verify source compatibility, mixin application and the packaged Fabric JAR. It cannot prove the live Minecraft image or final perceived synchronization. A gameplay capture is still required to confirm those visually and aurally.

The build patch modifies the clean upstream LevelRenderer TAIL hook, then inserts a separate shake-restore hook.
