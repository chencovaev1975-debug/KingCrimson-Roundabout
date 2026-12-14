from pathlib import Path

root = Path(".")
client = root / "common/src/main/java/net/hydra/jojomod/client/ClientUtil.java"
renderer = root / "common/src/main/java/net/hydra/jojomod/mixin/ZLevelRenderer.java"


def replace_once(path: Path, old: str, new: str, label: str) -> None:
    source = path.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected exactly one match, found {count}")
    path.write_text(source.replace(old, new, 1), encoding="utf-8")


# Disable Roundabout's stock floating terrain fragments. The custom fracture pass
# below renders selected world blocks and its own non-rotating stone chips locally.
replace_once(
    client,
    """                if (PKC.isUsingTimeErase()){
                    if (clientTicker % 2 == 0) {
                        ClientEffectUtil.spawnTerrainFragment(player);
                    }
                    isUsingTimeErase = true;""",
    """                if (PKC.isUsingTimeErase()){
                    if (!isUsingTimeErase) {
                        ClientEffectUtil.terrainFragments.clear();
                    }
                    isUsingTimeErase = true;""",
    "disable stock Time Erase terrain fragments"
)

# Keep ordinary chunks hidden; only the bounded client-side fracture snapshot is re-rendered.
renderer_class = """@Mixin(LevelRenderer.class)
public abstract class ZLevelRenderer implements ILevelRenderer {"""
renderer_source = renderer.read_text(encoding="utf-8")
if "roundabout$timeEraseTintApplied" not in renderer_source:
    replace_once(
        renderer,
        renderer_class,
        renderer_class + """
    @Unique
    private boolean roundabout$timeEraseTintApplied = false;""",
        "add per-render shader tint state"
    )

replace_once(
    renderer,
    """        if (ClientUtil.isUnderRTZ() && ClientUtil.rtzTicks >= 4 && ClientUtil.rtzTicks < ClientUtil.RTZ_DURATION - 4) {
            ci.cancel();
        }
    }""",
    """        if (ClientUtil.isUnderRTZ() && ClientUtil.rtzTicks >= 4 && ClientUtil.rtzTicks < ClientUtil.RTZ_DURATION - 4) {
            ci.cancel();
        }
        if (TimeEraseFractureEffect.shouldHideWorldBlocks()) {
            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);
            this.roundabout$timeEraseTintApplied = false;
            ci.cancel();
            return;
        }
        float worldFadeBrightness = TimeEraseFractureEffect.getWorldBlockFadeBrightness();
        if (Math.abs(worldFadeBrightness - 1.0F) > 0.0001F) {
            RenderSystem.setShaderColor(
                    worldFadeBrightness, worldFadeBrightness, worldFadeBrightness, 1.0F);
            this.roundabout$timeEraseTintApplied = true;
        }
    }""",
    "hide normal world chunks and track the fade tint"
)

# Restore the chunk shader tint after every normally completed layer.
renderer_source = renderer.read_text(encoding="utf-8")
if "roundabout$restoreTimeEraseWorldFade" not in renderer_source:
    close = renderer_source.rfind("}")
    if close < 0:
        raise SystemExit("world fade reset hook: class closing brace not found")
    renderer.write_text(renderer_source[:close] + "\n    @Inject(method = \"renderChunkLayer\", at = @At(\"RETURN\"), require = 1)\n    private void roundabout$restoreTimeEraseWorldFade(RenderType renderType, PoseStack matrices,\n                                                       double cameraX, double cameraY, double cameraZ,\n                                                       Matrix4f positionMatrix, CallbackInfo ci) {\n        if (this.roundabout$timeEraseTintApplied) {\n            RenderSystem.setShaderColor(1.0F, 1.0F, 1.0F, 1.0F);\n            this.roundabout$timeEraseTintApplied = false;\n        }\n    }\n\n" + renderer_source[close:], encoding="utf-8")


# Never render Roundabout's native red projection for StandEntity models during Time Erase.
# The matching future-image layer also excludes StandEntity, preventing a red duplicate
# of King Crimson while retaining projections of ordinary living entities.
replace_once(
    renderer,
    """                    if (entity instanceof LivingEntity lv){
                    Player pl = ClientUtil.getPlayer();""",
    """                    if (entity instanceof LivingEntity lv
                            && !(entity instanceof net.hydra.jojomod.entity.stand.StandEntity)){
                    Player pl = ClientUtil.getPlayer();""",
    "exclude StandEntity from native Time Erase red projections"
)

# Let the native Roundabout six-face skybox remain visible and keep clouds out of it.
replace_once(
    renderer,
    "if (ClientUtil.isUsingTimeErase || ClientUtil.isUnderRTZ()) {",
    "if (ClientUtil.isUsingTimeErase || ClientUtil.isUnderRTZ()) {",
    "hide clouds during the Time Erase skybox fade"
)

# Restore the native End sky on the same frame the Time Erase ability is released.
# Locate the injection by method name so this remains robust to local-variable names.
end_sky_source = renderer.read_text(encoding="utf-8")
end_sky_start = end_sky_source.find("private void roundabout$renderEndSky")
if end_sky_start < 0:
    raise SystemExit("End sky restoration: renderEndSky injection not found")
next_inject = end_sky_source.find("@Inject", end_sky_start + 1)
end_sky_condition = end_sky_source.find(
    "if (ClientUtil.renderTimeErase() || ClientUtil.isUnderRTZ()) {",
    end_sky_start
)
if end_sky_condition < 0 or (next_inject >= 0 and end_sky_condition > next_inject):
    raise SystemExit("End sky restoration: expected condition not found in renderEndSky")
end_sky_source = (
    end_sky_source[:end_sky_condition]
    + end_sky_source[end_sky_condition:].replace(
        "if (ClientUtil.renderTimeErase() || ClientUtil.isUnderRTZ()) {",
        "if (ClientUtil.isUsingTimeErase || ClientUtil.isUnderRTZ()) {",
        1
    )
)
renderer.write_text(end_sky_source, encoding="utf-8")

# Muted charcoal tint for the six Time Erase skybox faces.
sky_source = renderer.read_text(encoding="utf-8")
sky_start = sky_source.find('@Inject(method = "renderSky"')
sky_end = sky_source.find("if (ClientUtil.isUnderRTZ())", sky_start)
if sky_start < 0 or sky_end < 0:
    raise SystemExit("Time Erase skybox tint: could not locate renderSky section")
sky_section = sky_source[sky_start:sky_end]
tint_anchor = "color(1F, 1F, 1F, alpha)"
tint_count = sky_section.count(tint_anchor)
if tint_count != 4:
    raise SystemExit(f"Time Erase skybox tint: expected four vertex colors, found {tint_count}")
sky_section = sky_section.replace(tint_anchor, "color(0.30F, 0.31F, 0.33F, alpha)")
renderer.write_text(sky_source[:sky_start] + sky_section + sky_source[sky_end:], encoding="utf-8")



# Add the local-only fracture effect. The class is deliberately client-only and only
# snapshots block states: it never edits blocks, entities, collision, or server state.
fracture_class = root / "common/src/main/java/net/hydra/jojomod/client/TimeEraseFractureEffect.java"
fracture_class.parent.mkdir(parents=True, exist_ok=True)
fracture_source = Path(__file__).with_name("TimeEraseFractureEffect.java")
if not fracture_source.exists():
    raise SystemExit("Missing addon source: patches/TimeEraseFractureEffect.java")
fracture_class.write_text(fracture_source.read_text(encoding="utf-8"), encoding="utf-8")

# Install the screen slash and the two player/entity render layers.
addon_files = {
    "TimeEraseFutureLayer.java": root / "common/src/main/java/net/hydra/jojomod/client/models/layers/TimeEraseFutureLayer.java",
    "TimeEraseParticleEngineMixin.java": root / "common/src/main/java/net/hydra/jojomod/mixin/TimeEraseParticleEngineMixin.java",
    "TimeEraseTerrainChunks.java": root / "common/src/main/java/net/hydra/jojomod/client/TimeEraseTerrainChunks.java",
    "TimeEraseCameraMixin.java": root / "common/src/main/java/net/hydra/jojomod/mixin/TimeEraseCameraMixin.java",
}
for filename, target in addon_files.items():
    source = Path(__file__).with_name(filename)
    if not source.exists():
        raise SystemExit(f"Missing addon source: patches/{filename}")
    target.parent.mkdir(parents=True, exist_ok=True)
    target.write_text(source.read_text(encoding="utf-8"), encoding="utf-8")

mixins = root / "common/src/main/resources/roundabout.mixins.json"
replace_once(
    mixins,
    """    "ZLevelRenderer",
    "ZLivingEntityRenderer",""",
    """    "ZLevelRenderer",
    "TimeEraseParticleEngineMixin",
    "TimeEraseCameraMixin",
    "ZLivingEntityRenderer",""",
    "register client-only particle filtering and V-only camera shake"
)

# Generate two tiny white/alpha textures locally. The tint and alpha are supplied
# by the render layers, so no external image dependency or network fetch is needed.
def write_rgba_png(path, width, height, pixel_fn):
    import struct
    import zlib

    def chunk(kind, data):
        return (struct.pack(">I", len(data)) + kind + data
                + struct.pack(">I", zlib.crc32(kind + data) & 0xffffffff))

    rows = bytearray()
    for y in range(height):
        rows.append(0)  # PNG filter: None
        for x in range(width):
            rows.extend(pixel_fn(x, y))
    png = (b"\x89PNG\r\n\x1a\n"
           + chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
           + chunk(b"IDAT", zlib.compress(bytes(rows), 9))
           + chunk(b"IEND", b""))
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)

texture_root = root / "common/src/main/resources/assets/roundabout/textures/misc"
write_rgba_png(texture_root / "flat_white.png", 1, 1,
               lambda x, y: (255, 255, 255, 255))

# A soft, turbulent alpha texture breaks up the flame shell into cloudy,
# irregular fire instead of smooth polygonal ribbons or pointed triangles.
import math

def smooth01(value):
    value = max(0.0, min(1.0, value))
    return value * value * (3.0 - 2.0 * value)

def lattice_noise(ix, iy):
    n = (ix * 374761393 + iy * 668265263 + 0x9E3779B9) & 0xFFFFFFFF
    n = ((n ^ (n >> 13)) * 1274126177) & 0xFFFFFFFF
    n ^= n >> 16
    return (n & 0xFFFFFF) / 16777215.0

def periodic_value_noise(u, v, period_x, period_y):
    px = u * period_x
    py = v * period_y
    x0 = math.floor(px)
    y0 = math.floor(py)
    tx = px - x0
    ty = py - y0
    tx = tx * tx * (3.0 - 2.0 * tx)
    ty = ty * ty * (3.0 - 2.0 * ty)

    def sample(ix, iy):
        return lattice_noise(ix % period_x, max(0, min(period_y, iy)))

    a = sample(x0, y0) * (1.0 - tx) + sample(x0 + 1, y0) * tx
    b = sample(x0, y0 + 1) * (1.0 - tx) + sample(x0 + 1, y0 + 1) * tx
    return a * (1.0 - ty) + b * ty

def flame_texture_pixel(x, y):
    u = x / 128.0
    v = y / 192.0
    warp = periodic_value_noise(u, v, 5, 7)
    warped_u = (u + (warp - 0.5) * 0.045) % 1.0

    # Anisotropic noise creates soft upward fire flow, while finer layers
    # keep the outline ragged and smoky instead of making pointed polygons.
    broad = periodic_value_noise(warped_u, v, 8, 3)
    medium = periodic_value_noise(warped_u, v, 19, 8)
    fine = periodic_value_noise(warped_u, v, 38, 18)
    detail = periodic_value_noise(warped_u, v, 61, 32)
    turbulence = broad * 0.38 + medium * 0.30 + fine * 0.22 + detail * 0.10

    threshold = 0.27 + v * 0.15
    cloudy_alpha = smooth01((turbulence - threshold) / 0.42)
    body = 0.91 - 0.24 * v
    ragged_top = 1.0 - smooth01((v - 0.88) / 0.12)
    alpha = (0.27 + 0.73 * cloudy_alpha) * body * ragged_top
    return (255, 255, 255, max(0, min(255, round(alpha * 255.0))))

write_rgba_png(texture_root / "time_erase_flame.png", 128, 192, flame_texture_pixel)




# Start the effect on the local client's Time Erase rising edge, and let its own
# incremental client snapshot timer advance independently of server-side world data.
replace_once(
    client,
    """                if (PKC.isUsingTimeErase()){
                    if (!isUsingTimeErase) {
                        ClientEffectUtil.terrainFragments.clear();
                    }
                    isUsingTimeErase = true;""",
    """                if (PKC.isUsingTimeErase()){
                    TimeEraseFractureEffect.tick(player, true);
                    if (!isUsingTimeErase) {
                        ClientEffectUtil.terrainFragments.clear();
                    }
                    isUsingTimeErase = true;""",
    "start local Time Erase fracture effect"
)
replace_once(
    client,
    """                } else {
                    isUsingTimeErase = false;
                    if (TimeErase > -1){
                        TimeErase--;
                    }
                }
            } else {
                isUsingTimeErase = false;
                if (TimeErase > -1){
                    TimeErase--;
                }
            }""",
    """                } else {
                    TimeEraseFractureEffect.tick(player, false);
                    isUsingTimeErase = false;
                    if (TimeErase > -1){
                        TimeErase--;
                    }
                }
            } else {
                TimeEraseFractureEffect.tick(player, false);
                isUsingTimeErase = false;
                if (TimeErase > -1){
                    TimeErase--;
                }
            }""",
    "advance local Time Erase fracture timer"
)

# Import the fracture renderer for the final LevelRenderer pass.
if "import net.hydra.jojomod.client.TimeEraseFractureEffect;" not in renderer.read_text(encoding="utf-8"):
    source = renderer.read_text(encoding="utf-8")
    marker = "import net.hydra.jojomod.client.ClientUtil;"
    if source.count(marker) != 1:
        raise SystemExit("import TimeEraseFractureEffect: expected one ClientUtil import")
    renderer.write_text(source.replace(marker, marker
        + "\nimport net.hydra.jojomod.client.TimeEraseFractureEffect;", 1), encoding="utf-8")
# Suppress Roundabout's legacy whole-block fragments during Time Erase.
# These render complete block models and can leave beds/chests floating in the void.
replace_once(
    renderer,
    """    public void rdbt$renderTerrainFragments(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Camera camera,
            float partialTick
    ) {
        Player pl = Minecraft.getInstance().player;""",
    """    public void rdbt$renderTerrainFragments(
            PoseStack poseStack,
            MultiBufferSource buffer,
            Camera camera,
            float partialTick
    ) {
        if (TimeEraseFractureEffect.shouldHideWorldObjects()) {
            ClientEffectUtil.terrainFragments.clear();
            return;
        }
        Player pl = Minecraft.getInstance().player;""",
    "hide legacy whole-block TerrainFragments during Time Erase"
)

# Hide dropped items, experience orbs, fish and cave-dwelling mobs during Time Erase.
replace_once(
    renderer,
    """        if (entity != null){
            IEntityAndData entityAndData = ((IEntityAndData)entity);""",
    """        if (entity != null){
            if (TimeEraseFractureEffect.shouldHideTimeEraseEntity(entity)
                    || (TimeEraseFractureEffect.shouldHideWorldObjects()
                    && (entity instanceof net.minecraft.world.entity.item.ItemEntity
                    || entity instanceof net.minecraft.world.entity.ExperienceOrb))) {
                ci.cancel();
                return;
            }
            IEntityAndData entityAndData = ((IEntityAndData)entity);""",
    "hide dropped items, experience orbs, fish and cave mobs during Time Erase"
)

# Hide chest block-entity models, rendered separately from chunk geometry.
renderer_source = renderer.read_text(encoding="utf-8")
if "roundabout$hideTimeEraseChests" not in renderer_source:
    close = renderer_source.rfind("}")
    if close < 0: raise SystemExit("Time Erase chest filter: class closing brace not found")
    chest_redirect = """
    @org.spongepowered.asm.mixin.injection.Redirect(
            method = "renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/client/renderer/blockentity/BlockEntityRenderDispatcher;render(Lnet/minecraft/world/level/block/entity/BlockEntity;FLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;)V"),
            require = 1)
    private void roundabout$hideTimeEraseChests(
            net.minecraft.client.renderer.blockentity.BlockEntityRenderDispatcher dispatcher,
            net.minecraft.world.level.block.entity.BlockEntity blockEntity,
            float partialTick, PoseStack poseStack, MultiBufferSource buffer) {
        // Beds and all chest variants must disappear from the very first frame;
        // other block entities retain the existing post-fade world-hide behavior.
        if (TimeEraseFractureEffect.shouldHideTimeEraseBlockEntity(blockEntity)
                || TimeEraseFractureEffect.shouldHideWorldObjects()) {
            return;
        }
        dispatcher.render(blockEntity, partialTick, poseStack, buffer);
    }
"""
    renderer.write_text(renderer_source[:close] + chest_redirect + renderer_source[close:], encoding="utf-8")

# Move the lead hook to immediately AFTER the first opaque-world batch flush.
# Its PoseStack still carries the active camera transform, but fragment meshes are
# now drawn after terrain so the opaque terrain pass cannot paint over them.
replace_once(
    renderer,
    """    @Inject(method = "renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endLastBatch()V",ordinal = 0,shift = At.Shift.BEFORE))
    private void roundabout$renderLevelLead""",
    """    @Inject(method = "renderLevel(Lcom/mojang/blaze3d/vertex/PoseStack;FJZLnet/minecraft/client/Camera;Lnet/minecraft/client/renderer/GameRenderer;Lnet/minecraft/client/renderer/LightTexture;Lorg/joml/Matrix4f;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;endLastBatch()V",ordinal = 0,shift = At.Shift.AFTER))
    private void roundabout$renderLevelLead""",
    "render debris after the opaque world batch"
)

# Rename the injected handler parameters explicitly, then add both scene renderers.
# Avoid depending on the upstream source's obfuscated local parameter names.
renderer_source = renderer.read_text(encoding="utf-8")
hook_marker = "    private void roundabout$renderLevelLead("
hook_start = renderer_source.find(hook_marker)
if hook_start < 0:
    raise SystemExit("Time Erase render hook: method declaration not found")

header_marker = "Matrix4f matrix, CallbackInfo ci) {"
header_end = renderer_source.find(header_marker, hook_start)
if header_end < 0:
    raise SystemExit("Time Erase render hook: parameter list terminator not found")
header_end += len(header_marker)

new_header = """    private void roundabout$renderLevelLead(PoseStack poseStack, float partialTick, long frameTime, boolean renderBlockOutline,
                                        Camera camera, GameRenderer gameRenderer, LightTexture lightTexture,
                                        Matrix4f matrix, CallbackInfo ci) {"""
renderer_source = renderer_source[:hook_start] + new_header + renderer_source[header_end:]

body_marker = "        Player player = Minecraft.getInstance().player;"
body_pos = renderer_source.find(body_marker, hook_start)
if body_pos < 0:
    raise SystemExit("Time Erase render hook: method body anchor not found")

# The renderer method draws the original V terrain fragments and no-ops for B.
if "TimeEraseFractureEffect.render(" not in renderer_source:
    render_calls = """        TimeEraseFractureEffect.render(
                poseStack, this.renderBuffers.bufferSource(), camera, partialTick);

"""
    renderer_source = renderer_source[:body_pos] + render_calls + renderer_source[body_pos:]

# The rest of the upstream handler still referred to the old obfuscated parameter names.
# Rewrite only this handler's source segment so the original Epitaph/afterimage logic
# continues to use the exact same PoseStack and Camera instances.
next_inject = renderer_source.find("\n    @Inject(", hook_start)
if next_inject < 0:
    raise SystemExit("Time Erase render hook: next method boundary not found")
hook_source = renderer_source[hook_start:next_inject]
dollar = chr(36)
hook_source = hook_source.replace(dollar * 2 + "0", "poseStack").replace(dollar * 2 + "4", "camera")
renderer_source = renderer_source[:hook_start] + hook_source + renderer_source[next_inject:]
renderer.write_text(renderer_source, encoding="utf-8")



# Add the user's second, client-local Time Erase theme as a separate sound.
# The activation event itself remains untouched.
def update_source_once(path, old, new, label):
    source = path.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected one anchor, found {count}")
    path.write_text(source.replace(old, new, 1), encoding="utf-8")

# Silence the activating client's world audio during Time Erase while retaining
# only its activation/end sounds, Diavolo theme, and nearby King Crimson impacts.
sound_manager_mixin = root / "common/src/main/java/net/hydra/jojomod/mixin/soft_and_wet/SoftAndWetSoundManager.java"
update_source_once(
    sound_manager_mixin,
    "import net.hydra.jojomod.access.ILevelAccess;",
    """import net.hydra.jojomod.access.ILevelAccess;
import net.hydra.jojomod.client.TimeEraseFractureEffect;
import net.minecraft.client.resources.sounds.TickableSoundInstance;
import net.minecraft.sounds.SoundSource;""",
    "import the local Time Erase sound filter"
)
update_source_once(
    sound_manager_mixin,
    """    public void roundabout$play(SoundInstance $$0, CallbackInfo ci) {
        if (Minecraft.getInstance().player != null){""",
    """    public void roundabout$play(SoundInstance $$0, CallbackInfo ci) {
        SoundInstance routed = TimeEraseFractureEffect.routeTimeEraseSound($$0);
        if (routed == null) {
            ci.cancel();
            return;
        }
        // Four SoundManager ticks at 20 TPS = 0.20 seconds after charge preparation.
        if (TimeEraseFractureEffect.isKingCrimsonBarrageSound(routed)
                && !TimeEraseFractureEffect.consumeBarrageSoundDelay(routed)) {
            TimeEraseFractureEffect.markBarrageSoundDelayed(routed);
            ci.cancel();
            Minecraft.getInstance().getSoundManager().playDelayed(routed, 4);
            return;
        }
        if (routed != $$0) {
            ci.cancel();
            Minecraft.getInstance().getSoundManager().play(routed);
            return;
        }
        // Allow our approved MASTER-channel Time Erase tracks through without
        // the unrelated Sound Plunder positional filter.
        if (routed.getSource() == SoundSource.MASTER
                && TimeEraseFractureEffect.isAllowedTimeEraseSound(routed)) {
            return;
        }
        if (Minecraft.getInstance().player != null){""",
    "filter and route ordinary world sounds during Time Erase"
)
sound_mixin_source = sound_manager_mixin.read_text(encoding="utf-8")
if "roundabout$filterTimeEraseDelayedSound" not in sound_mixin_source:
    close = sound_mixin_source.rfind("}")
    if close < 0:
        raise SystemExit("Time Erase audio filter: SoundManager mixin closing brace not found")
    sound_injections = """
    @Inject(method = "playDelayed", at = @At("HEAD"), cancellable = true)
    public void roundabout$filterTimeEraseDelayedSound(SoundInstance sound, int delay, CallbackInfo ci) {
        SoundInstance routed = TimeEraseFractureEffect.routeTimeEraseSound(sound);
        if (routed == null) {
            ci.cancel();
        } else if (routed != sound) {
            ci.cancel();
            Minecraft.getInstance().getSoundManager().playDelayed(routed, delay);
        }
    }

    @Inject(method = "queueTickingSound", at = @At("HEAD"), cancellable = true)
    public void roundabout$filterTimeEraseMasterLoop(TickableSoundInstance sound, CallbackInfo ci) {
        if (TimeEraseFractureEffect.isWorldAudioMuted()
                && sound.getSource() == SoundSource.MASTER
                && !TimeEraseFractureEffect.isAllowedTimeEraseSound(sound)) {
            ci.cancel();
        }
    }

"""
    sound_manager_mixin.write_text(
        sound_mixin_source[:close] + sound_injections + sound_mixin_source[close:],
        encoding="utf-8"
    )

# Attach only the red future-image layer.
living_renderer = root / "common/src/main/java/net/hydra/jojomod/mixin/ZLivingEntityRenderer.java"
update_source_once(
    living_renderer,
    "import net.hydra.jojomod.client.models.layers.FrozenLayer;",
    """import net.hydra.jojomod.client.models.layers.FrozenLayer;
import net.hydra.jojomod.client.models.layers.TimeEraseFutureLayer;""",
    "import only the Time Erase future-image layer"
)
def insert_line_after_unique(path, marker, line_to_insert, label):
    lines = path.read_text(encoding="utf-8").splitlines()
    matches = [i for i, line in enumerate(lines) if marker in line]
    if len(matches) != 1:
        raise SystemExit(f"{label}: expected one line marker, found {len(matches)}")
    lines.insert(matches[0] + 1, line_to_insert)
    path.write_text("\n".join(lines) + "\n", encoding="utf-8")

insert_line_after_unique(
    living_renderer,
    "this.addLayer(new FrozenLayer<>",
    "        this.addLayer(new TimeEraseFutureLayer<>(this));",
    "attach the future hologram to living renderers"
)
update_source_once(
    living_renderer,
    """    private void roundabout$applyInvisibilityFade(T entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {

        byte sam = ((StandUser)entity).roundabout$getStandAnimation();""",
    """    private void roundabout$applyInvisibilityFade(T entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {

        // Render the real body a small step along its predicted path, behind the
        // 1.25-second red future image. This changes only the client model pose;
        // the real entity position, hitbox, collision and server state are intact.
        net.minecraft.world.phys.Vec3 visualOffset =
                TimeEraseFractureEffect.getVisualBodyOffset(entity, partialTicks);
        if (visualOffset != null) {
            poseStack.translate(visualOffset.x, visualOffset.y, visualOffset.z);
        }

        byte sam = ((StandUser)entity).roundabout$getStandAnimation();""",
    "move the rendered body slightly behind its future hologram"
)

powers = root / "common/src/main/java/net/hydra/jojomod/stand/powers/PowersKingCrimson.java"
update_source_once(
    powers,
    """        } else if (soundChoice == TIME_ERASE) {
            return ModSounds.TIME_ERASE_FULL_EVENT;""",
    """        } else if (soundChoice == TIME_ERASE) {
            // The local player uses the separately timed two-part soundtrack.
            // Suppress Roundabout's automatic V-key copy only for that player;
            // remote observers keep the normal positional activation sound.
            if (self.level().isClientSide() && ClientUtil.getPlayer() == self) {
                return null;
            }
            return ModSounds.TIME_ERASE_FULL_EVENT;""",
    "suppress the stock V-key Time Erase sound for the local player only"
)

update_source_once(
    powers,
    "return ClientNetworking.getAppropriateConfig().kingCrimsonSettings.timeEraseDuration;",
    "return 265;",
    "set Time Erase to 265 ticks (13.25 seconds), covering the new 2.739955 s activation track + 1.0 s pause + 9.473741 s second track (13.213696 s total)"
)

update_source_once(
    powers,
    """                if (!(self instanceof Player pl && pl.isCreative())) {
                    ticksOfEraseLeft--;
                    if (ticksOfEraseLeft == 0) {
                        if (self.level().isClientSide()) {
                            C2SPacketUtil.trySingleBytePacket(PacketDataIndex.SINGLE_STAND_TRIGGER_2);
                        } else {
                            timeErase();
                        }
                    }
                }""",
    """                ticksOfEraseLeft--;
                if (ticksOfEraseLeft == 0) {
                    if (self.level().isClientSide()) {
                        C2SPacketUtil.trySingleBytePacket(PacketDataIndex.SINGLE_STAND_TRIGGER_2);
                    } else {
                        timeErase();
                    }
                }""",
    "auto-end the audio-timed Time Erase in both Survival and Creative"
)

update_source_once(
    powers,
    """    public int getTimeEraseCooldown(){
        int maxTicks = timeEraseMaxTicks();
        int ticksEaten = maxTicks - ticksOfEraseLeft;
        ticksEaten = Math.max(ticksEaten,0);

        int cooldownOverall = ClientNetworking.getAppropriateConfig().
                kingCrimsonSettings.timeEraseMinimumCooldown;
        cooldownOverall += (int)(((float)ticksEaten)
                *((ClientNetworking.getAppropriateConfig().kingCrimsonSettings.
                additionalCooldownPerSecondsUsed2 *0.05)));

        if (isBeyondRange()) {
            cooldownOverall+=ClientNetworking.getAppropriateConfig().
                    kingCrimsonSettings.additionalCooldownFromPlayerRunning;
        }

        return cooldownOverall;
    }""",
    """    public int getTimeEraseCooldown(){
        return 30 * 20;
    }""",
    "set Time Erase cooldown to 30 seconds"
)

update_source_once(
    powers,
    """    public int getTimeEraseCooldownMax(){
        int maxTicks = timeEraseMaxTicks();
        int ticksEaten = maxTicks;
        ticksEaten = Math.max(ticksEaten,0);

        int cooldownOverall = ClientNetworking.getAppropriateConfig().
                kingCrimsonSettings.timeEraseMinimumCooldown;
        cooldownOverall += (int)(((float)ticksEaten)
                *((ClientNetworking.getAppropriateConfig().kingCrimsonSettings.
                additionalCooldownPerSecondsUsed2 *0.05)));

        if (isBeyondRange()) {
            cooldownOverall+=ClientNetworking.getAppropriateConfig().
                    kingCrimsonSettings.additionalCooldownFromPlayerRunning;
        }

        return cooldownOverall;
    }""",
    """    public int getTimeEraseCooldownMax(){
        return 30 * 20;
    }""",
    "set Time Erase maximum cooldown display to 30 seconds"
)

update_source_once(
    powers,
    """            int minCo = ClientNetworking.getAppropriateConfig().
                    kingCrimsonSettings.timeEraseMinimumCooldown;""",
    """            int minCo = 30 * 20;""",
    "keep Time Erase cooldown at 30 seconds after switching back to the stand"
)

mod_sounds = root / "common/src/main/java/net/hydra/jojomod/sound/ModSounds.java"
update_source_once(
    mod_sounds,
    "    public static SoundEvent TIME_ERASE_END_EVENT = SoundEvent.createVariableRangeEvent(TIME_ERASE_END_ID);",
    """    public static SoundEvent TIME_ERASE_END_EVENT = SoundEvent.createVariableRangeEvent(TIME_ERASE_END_ID);
    public static final String TIME_ERASE_PVP_MAIN = "time_erase_pvp_main";
    public static final ResourceLocation TIME_ERASE_PVP_MAIN_ID = new ResourceLocation(Roundabout.MOD_ID+":"+TIME_ERASE_PVP_MAIN);
    public static SoundEvent TIME_ERASE_PVP_MAIN_EVENT = SoundEvent.createVariableRangeEvent(TIME_ERASE_PVP_MAIN_ID);
    public static final String TIME_ERASE_B_ACTIVATION = "time_erase_b_activation";
    public static final ResourceLocation TIME_ERASE_B_ACTIVATION_ID = new ResourceLocation(Roundabout.MOD_ID+":"+TIME_ERASE_B_ACTIVATION);
    public static SoundEvent TIME_ERASE_B_ACTIVATION_EVENT = SoundEvent.createVariableRangeEvent(TIME_ERASE_B_ACTIVATION_ID);""",
    "register second PvP Time Erase sound event"
)

fabric_sounds = root / "fabric/src/main/java/net/hydra/jojomod/registry/FabricSounds.java"
update_source_once(
    fabric_sounds,
    "        addSound(ModSounds.TIME_ERASE_END_ID, ModSounds.TIME_ERASE_END_EVENT);",
    """        addSound(ModSounds.TIME_ERASE_END_ID, ModSounds.TIME_ERASE_END_EVENT);
        addSound(ModSounds.TIME_ERASE_PVP_MAIN_ID, ModSounds.TIME_ERASE_PVP_MAIN_EVENT);
        addSound(ModSounds.TIME_ERASE_B_ACTIVATION_ID, ModSounds.TIME_ERASE_B_ACTIVATION_EVENT);""",
    "register second PvP Time Erase sound on Fabric"
)

sounds_json = root / "common/src/main/resources/assets/roundabout/sounds.json"
update_source_once(
    sounds_json,
    """  "time_erase_end": {""",
    """  "time_erase_b_activation": {
    "sounds": [
      "roundabout:time_erase_b_activation"
    ]
  },
  "time_erase_pvp_main": {
    "sounds": [
      "roundabout:time_erase_pvp_main"
    ]
  },
  "time_erase_end": {""",
    "add second PvP Time Erase sound definition"
)

# Install the two user-supplied PvP Time Erase tracks.
assets_dir = Path(__file__).with_name("assets")
audio_targets = [
    (assets_dir / "time_erase_activation.ogg",
     root / "common/src/main/resources/assets/roundabout/sounds/time_erase_full.ogg"),
    (assets_dir / "time_erase_pvp_main.ogg",
     root / "common/src/main/resources/assets/roundabout/sounds/time_erase_pvp_main.ogg"),
    (assets_dir / "time_erase_b_activation.ogg",
     root / "common/src/main/resources/assets/roundabout/sounds/time_erase_b_activation.ogg"),
    (assets_dir / "king_crimson_barrage.ogg",
     root / "common/src/main/resources/assets/roundabout/sounds/king_crimson_barrage.ogg"),
]
for audio_source, audio_target in audio_targets:
    if not audio_source.is_file():
        raise SystemExit(f"Missing user-supplied audio file: {audio_source.name}")
    audio_bytes = audio_source.read_bytes()
    if not audio_bytes.startswith(b"OggS"):
        raise SystemExit(f"{audio_source.name} is not a valid Ogg container")
    audio_target.parent.mkdir(parents=True, exist_ok=True)
    audio_target.write_bytes(audio_bytes)
    print(f"Installed PvP Time Erase audio: {audio_source.name} -> {audio_target.name}")


# Install a dedicated King Crimson barrage recording. The full recording starts
# on the initial charge input; it is intentionally not trimmed or time-stretched.
powers = root / "common/src/main/java/net/hydra/jojomod/stand/powers/PowersKingCrimson.java"
update_source_once(
    powers,
    """    @Override
    public SoundEvent getImpaleSound() {""",
    """    // Use Roundabout's native charge-sound routing so the recording starts
    // on the original barrage-charge input, with no animation or timing changes.
    @Override
    public SoundEvent getBarrageChargeSound() {
        return ModSounds.KING_CRIMSON_BARRAGE_EVENT;
    }

    // The full Diavolo recording already covers the combo; suppress the inherited
    // The World barrage cry when the active punching phase begins.
    @Override
    public byte chooseBarrageSound() {
        return SoundIndex.NO_SOUND;
    }

    @Override
    public SoundEvent getImpaleSound() {""",
    "route the recording through the native charge sound and suppress the inherited The World cry"
)

# Keep the entire supplied OGG at its original 1x playback speed rather than
# letting Roundabout's default charge-duration pitch scaling alter the voice.
update_source_once(
    powers,
    """    @Override
    public float getSoundPitchFromByte(byte soundChoice){
        if (soundChoice == SUMMON_ARMS) {
            return 1.6F;
        } else {
            return super.getSoundPitchFromByte(soundChoice);
        }
    }""",
    """    @Override
    public float getSoundPitchFromByte(byte soundChoice){
        if (soundChoice == SUMMON_ARMS) {
            return 1.6F;
        } else if (soundChoice == SoundIndex.BARRAGE_CHARGE_SOUND) {
            return 1.0F;
        } else {
            return super.getSoundPitchFromByte(soundChoice);
        }
    }""",
    "keep King Crimson barrage OGG at normal playback speed"
)

mod_sounds = root / "common/src/main/java/net/hydra/jojomod/sound/ModSounds.java"
update_source_once(
    mod_sounds,
    "    public static SoundEvent KING_CRIMSON_BARRAGE_HIT_EVENT = SoundEvent.createVariableRangeEvent(KING_CRIMSON_BARRAGE_HIT_ID);",
    """    public static SoundEvent KING_CRIMSON_BARRAGE_HIT_EVENT = SoundEvent.createVariableRangeEvent(KING_CRIMSON_BARRAGE_HIT_ID);
    public static final String KING_CRIMSON_BARRAGE = "king_crimson_barrage";
    public static final ResourceLocation KING_CRIMSON_BARRAGE_ID = new ResourceLocation(Roundabout.MOD_ID+":"+KING_CRIMSON_BARRAGE);
    public static SoundEvent KING_CRIMSON_BARRAGE_EVENT = SoundEvent.createVariableRangeEvent(KING_CRIMSON_BARRAGE_ID);""",
    "register dedicated King Crimson barrage audio event"
)

fabric_sounds = root / "fabric/src/main/java/net/hydra/jojomod/registry/FabricSounds.java"
fabric_source = fabric_sounds.read_text(encoding="utf-8")
if "KING_CRIMSON_BARRAGE_ID" not in fabric_source:
    fabric_lines = fabric_source.splitlines()
    candidates = [i for i, line in enumerate(fabric_lines)
                  if "addSound(" in line and "KING_CRIMSON_" in line]
    if not candidates:
        raise SystemExit("King Crimson barrage audio: no existing King Crimson Fabric sound registration found")
    fabric_lines.insert(candidates[-1] + 1,
        "        addSound(ModSounds.KING_CRIMSON_BARRAGE_ID, ModSounds.KING_CRIMSON_BARRAGE_EVENT);")
    fabric_sounds.write_text("\n".join(fabric_lines) + "\n", encoding="utf-8")

# Add the event definition to sounds.json without changing any existing event.
import json
sounds_json = root / "common/src/main/resources/assets/roundabout/sounds.json"
sound_data = json.loads(sounds_json.read_text(encoding="utf-8"))
sound_data["king_crimson_barrage"] = {"sounds": ["roundabout:king_crimson_barrage"]}
sounds_json.write_text(json.dumps(sound_data, indent=2) + "\n", encoding="utf-8")

print("Applied the PvP cosmic-only base, 3s/11s Time Erase audio cues, and delayed King Crimson barrage audio.")
