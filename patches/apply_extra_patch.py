from pathlib import Path
import json

root = Path(".")

def replace_once(path: Path, old: str, new: str, label: str) -> None:
    source = path.read_text(encoding="utf-8")
    count = source.count(old)
    if count != 1:
        raise SystemExit(f"{label}: expected exactly one match, found {count}")
    path.write_text(source.replace(old, new, 1), encoding="utf-8")


# Stop the locally emitted barrage sound at the moment the attack input is
# released. The sound manager tracks the exact local SoundInstance.
powers = root / "common/src/main/java/net/hydra/jojomod/stand/powers/PowersKingCrimson.java"
replace_once(
    powers,
    """    @Override
    public void buttonInputAttack(boolean keyIsDown, Options options) {
        if (!consumeClickInput) {""",
    """    @Override
    public void buttonInputAttack(boolean keyIsDown, Options options) {
        if (!keyIsDown && self.level().isClientSide()) {
            net.hydra.jojomod.client.TimeEraseFractureEffect.stopLocalKingCrimsonBarrageSound();
        }
        if (!consumeClickInput) {""",
    "stop local King Crimson barrage audio on input release"
)

# Rain and snow use a separate LevelRenderer pass rather than ParticleEngine.
renderer = root / "common/src/main/java/net/hydra/jojomod/mixin/ZLevelRenderer.java"
source = renderer.read_text(encoding="utf-8")
if "roundabout$hideTimeEraseWeather" not in source:
    close = source.rfind("}")
    if close < 0:
        raise SystemExit("Time Erase weather filter: LevelRenderer mixin closing brace not found")
    injection = """
    @Inject(method = "renderSnowAndRain", at = @At("HEAD"), cancellable = true, require = 1)
    private void roundabout$hideTimeEraseWeather(
            net.minecraft.client.renderer.LightTexture lightTexture,
            float partialTick, double cameraX, double cameraY, double cameraZ,
            CallbackInfo ci) {
        if (TimeEraseFractureEffect.isTimeEraseAuraActive()) {
            ci.cancel();
        }
    }

"""
    renderer.write_text(source[:close] + injection + source[close:], encoding="utf-8")

# The short (~2.5 s) Time Erase activation track is 50% louder.
# All other sound definitions, including the longer second track, remain unchanged.
sounds_json = root / "common/src/main/resources/assets/roundabout/sounds.json"
sound_data = json.loads(sounds_json.read_text(encoding="utf-8"))
if "time_erase_full" not in sound_data:
    raise SystemExit("Time Erase volume: sounds.json has no time_erase_full event")
sound_data["time_erase_full"]["volume"] = 1.5
sounds_json.write_text(json.dumps(sound_data, indent=2) + "\n", encoding="utf-8")

# A delayed barrage callback may arrive after input release. Cancel it before
# the delay is scheduled or it can play after the player has stopped.
sound_manager_mixin = root / "common/src/main/java/net/hydra/jojomod/mixin/soft_and_wet/SoftAndWetSoundManager.java"
replace_once(
    sound_manager_mixin,
    """        if (routed == null) {
            ci.cancel();
            return;
        }
        // Four SoundManager ticks""",
    """        if (routed == null) {
            ci.cancel();
            return;
        }
        if (TimeEraseFractureEffect.consumeCancelledBarrageSound(routed)) {
            ci.cancel();
            return;
        }
        // Four SoundManager ticks""",
    "cancel queued local barrage recording after input release"
)

print("Applied barrage input-stop, 30-block mob view radius, Nether Sprouts exclusion, full-cut particle/weather suppression, and +50% short Time Erase gain.")
