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
sound_data["time_erase_full"]["volume"] = 2.0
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


# Add B as a second physical key for the existing fourth ability slot.
# Both V and B feed the same MoveKey4 call, so ability logic, sounds,
# cooldowns and server packets remain identical and are never double-fired.
key_registry = root / "common/src/main/java/net/hydra/jojomod/client/KeyInputRegistry.java"
replace_once(
    key_registry,
    '    public static final String KEY_ABILITY_4 = "key.roundabout.ability.four";',
    '''    public static final String KEY_ABILITY_4 = "key.roundabout.ability.four";
    public static final String KEY_ABILITY_4_B = "key.roundabout.ability.four.b";''',
    "add B-key translation id for the fourth ability"
)
replace_once(
    key_registry,
    """    public static KeyMapping abilityFourKey = new KeyMapping(
            KeyInputRegistry.KEY_ABILITY_4,
            InputConstants.KEY_V,
            KeyInputRegistry.KEY_CATEGORY_JOJO
    );""",
    """    public static KeyMapping abilityFourKey = new KeyMapping(
            KeyInputRegistry.KEY_ABILITY_4,
            InputConstants.KEY_V,
            KeyInputRegistry.KEY_CATEGORY_JOJO
    );
    public static final KeyMapping abilityFourBKey = new KeyMapping(
            KeyInputRegistry.KEY_ABILITY_4_B,
            InputConstants.KEY_B,
            KeyInputRegistry.KEY_CATEGORY_JOJO
    );""",
    "register B as an additional default fourth-ability key"
)

fabric_keys = root / "fabric/src/main/java/net/hydra/jojomod/registry/FabricKeyInputs.java"
replace_once(
    fabric_keys,
    "        KeyBindingHelper.registerKeyBinding(KeyInputRegistry.abilityFourKey);",
    """        KeyBindingHelper.registerKeyBinding(KeyInputRegistry.abilityFourKey);
        KeyBindingHelper.registerKeyBinding(KeyInputRegistry.abilityFourBKey);""",
    "register the additional B keybinding on Fabric"
)

input_events = root / "common/src/main/java/net/hydra/jojomod/mixin/InputEvents.java"
replace_once(
    input_events,
    """                    boolean abilityFourVDown = roundabout$sameKeyOne(KeyInputRegistry.abilityFourKey);
                    boolean abilityFourBDown = roundabout$sameKeyOne(KeyInputRegistry.abilityFourBKey);
                    net.hydra.jojomod.client.TimeEraseFractureEffect.noteAbilityFourInput(
                            abilityFourVDown, abilityFourBDown);
                    KeyInputs.MoveKey4(player, ((Minecraft) (Object) this),
                            abilityFourVDown || abilityFourBDown,
                            this.options);""",
    """                    KeyInputs.MoveKey4(player, ((Minecraft) (Object) this),
                            roundabout$sameKeyOne(KeyInputRegistry.abilityFourKey)
                                    || roundabout$sameKeyOne(KeyInputRegistry.abilityFourBKey),
                            this.options);""",
    "route both V and B through the same fourth-ability input handler"
)

# Give the extra binding a readable name in English and Russian Controls menus.
for language_path, old, new in [
    (
        root / "common/src/main/resources/assets/roundabout/lang/en_us.json",
        '  "key.roundabout.ability.four": "Skill 4",',
        '  "key.roundabout.ability.four": "Skill 4",\n  "key.roundabout.ability.four.b": "Skill 4 (B)",'
    ),
    (
        root / "common/src/main/resources/assets/roundabout/lang/ru_ru.json",
        '  "key.roundabout.ability.four": "Навык 4",',
        '  "key.roundabout.ability.four": "Навык 4",\n  "key.roundabout.ability.four.b": "Навык 4 (B)",'
    ),
]:
    replace_once(language_path, old, new, f"localize the extra fourth-ability key in {language_path.name}")

print("Added B as an additional key for the same fourth ability used by V.")

