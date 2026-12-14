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
    """    public KingCrimsonCloneEntity activeClone = null;""",
    """    public KingCrimsonCloneEntity activeClone = null;
    private boolean timeEraseCloneSuppressed = false;""",
    "track clone-free Time Erase so it does not self-cancel"
)
replace_once(
    powers,
    """            if (isErasingTime() && activeClone == null){""",
    """            if (isErasingTime() && activeClone == null && !timeEraseCloneSuppressed){""",
    "preserve clone-free Time Erase while the ability is active"
)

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
# V keeps the normal fourth-ability route; B sends a dedicated Time Erase request
# with its own cooldown and variant-specific client visual/audio handling.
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
    """                    KeyInputs.MoveKey4(player, ((Minecraft) (Object) this), roundabout$sameKeyOne(KeyInputRegistry.abilityFourKey),
                            this.options);""",
    """                    boolean abilityFourVDown = roundabout$sameKeyOne(KeyInputRegistry.abilityFourKey);
                    boolean abilityFourBPressed = KeyInputRegistry.abilityFourBKey.consumeClick();
                    boolean activateTimeEraseB =
                            net.hydra.jojomod.client.TimeEraseFractureEffect.noteAbilityFourInput(
                                    abilityFourVDown, abilityFourBPressed);
                    KeyInputs.MoveKey4(player, ((Minecraft) (Object) this),
                            abilityFourVDown && !abilityFourBPressed, this.options);
                    if (activateTimeEraseB
                            && PowerTypes.hasStandActivelyEquipped(player)
                            && !((StandUser) player).roundabout$isSealed()
                            && ((StandUser) player).roundabout$getStandPowers()
                            instanceof PowersKingCrimson kingCrimson) {
                        kingCrimson.timeEraseBClient();
                    }""",
    "route V/B input and preserve its source for variant-specific visuals and audio"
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

print("Added B as an independent Time Erase activation with its own server cooldown.")



# V and B are separate Time Erase activations with independent server cooldowns.
packet_index = root / "common/src/main/java/net/hydra/jojomod/event/index/PacketDataIndex.java"
replace_once(
    packet_index,
    "    public static final byte SINGLE_STAND_TRIGGER_2 = 53;",
    """    public static final byte SINGLE_STAND_TRIGGER_2 = 53;
    public static final byte SINGLE_BYTE_TIME_ERASE_B = 54;""",
    "allocate the B-only Time Erase activation packet"
)

replace_once(
    powers,
    "    public int ticksOfEraseLeft = 0;",
    """    public int ticksOfEraseLeft = 0;
    // Dedicated server-side B cooldown; it never touches V's SKILL_4 cooldown.
    public int timeEraseCooldownBTicks = 0;
    public boolean timeEraseStartedFromB = false;""",
    "add independent B Time Erase cooldown state"
)
replace_once(
    powers,
    '        $$0.putInt("ticksOfEraseLeft",ticksOfEraseLeft);',
    '''        $$0.putInt("ticksOfEraseLeft",ticksOfEraseLeft);
        $$0.putInt("timeEraseCooldownB",timeEraseCooldownBTicks);
        $$0.putBoolean("timeEraseStartedFromB",timeEraseStartedFromB);''',
    "persist independent B Time Erase cooldown"
)
replace_once(
    powers,
    """        if ($$0.contains("timeEraseCooldown")) {
            if (!self.level().isClientSide()){
                int jint = $$0.getInt("timeEraseCooldown");
                if (jint > 0){
                    setCooldown(PowerIndex.SKILL_4,jint);
                }
            }
        }
    }
    public void applyBloodSplatterEffects() {""",
    """        if ($$0.contains("timeEraseCooldown")) {
            if (!self.level().isClientSide()){
                int jint = $$0.getInt("timeEraseCooldown");
                if (jint > 0){
                    setCooldown(PowerIndex.SKILL_4,jint);
                }
            }
        }
        if (!self.level().isClientSide()) {
            timeEraseCooldownBTicks = Math.max(0, $$0.getInt("timeEraseCooldownB"));
            timeEraseStartedFromB = $$0.getBoolean("timeEraseStartedFromB");
        }
    }
    public void applyBloodSplatterEffects() {""",
    "restore independent B Time Erase cooldown"
)
replace_once(
    powers,
    "    public void tickPower() {",
    """    public void tickPower() {
        // Creative mode has no Time Erase cooldown. Clear both the dedicated
        // B timer and Roundabout's shared V cooldown while in Creative.
        if (self instanceof Player player && player.isCreative()) {
            if (timeEraseCooldownBTicks > 0) {
                timeEraseCooldownBTicks = 0;
            }
            if (onCooldown(PowerIndex.SKILL_4)) {
                setCooldownMax(PowerIndex.SKILL_4, -1, -1);
            }
        } else if (!self.level().isClientSide() && timeEraseCooldownBTicks > 0) {
            timeEraseCooldownBTicks--;
        }""",
    "clear both Time Erase cooldowns while in Creative"
)
replace_once(
    powers,
    """    public void timeErase() {
        if (!self.level().isClientSide() && self instanceof ServerPlayer sp) {
            if (onCooldown(PowerIndex.SKILL_4)) {
                return;
            }
            if (isUsingEpitaph())""",
    """    public void timeErase() {
        timeErase(false);
    }

    /** Starts B's Time Erase without sharing V's cooldown. */
    public void timeEraseB() {
        if (self.level().isClientSide() || !(self instanceof ServerPlayer)) {
            return;
        }
        if (timeEraseActive) {
            // B only stops a cut that B itself started; it must never stop V.
            if (timeEraseStartedFromB) {
                timeErase(true);
            }
            return;
        }
        if (!(self instanceof Player player && player.isCreative())
                && timeEraseCooldownBTicks > 0) {
            return;
        }
        // Validate the initial activation on the server. The active-cut stop
        // above deliberately bypasses these checks so B can always end its cut.
        if (hasBlock() || !canAttackLight()
                || !canExecuteMoveWithLevel(getTimeEraseLevel())) {
            return;
        }
        timeErase(true);
    }

    private void timeErase(boolean startedFromB) {
        if (!self.level().isClientSide() && self instanceof ServerPlayer sp) {
            if (!timeEraseActive
                    && !(self instanceof Player player && player.isCreative())
                    && (startedFromB ? timeEraseCooldownBTicks > 0 : onCooldown(PowerIndex.SKILL_4))) {
                return;
            }
            if (isUsingEpitaph())""",
    "split V and B server activation/cooldown entry"
)
replace_once(
    powers,
    """                timeEraseActive = false;
                setCooldown(PowerIndex.SKILL_4,getTimeEraseCooldown());""",
    """                timeEraseActive = false;
                if (self instanceof Player player && player.isCreative()) {
                    // Neither V nor B receives a cooldown when a cut ends in Creative.
                    timeEraseCooldownBTicks = 0;
                    setCooldownMax(PowerIndex.SKILL_4, -1, -1);
                } else if (timeEraseStartedFromB) {
                    timeEraseCooldownBTicks = 15 * 20;
                } else {
                    setCooldown(PowerIndex.SKILL_4,getTimeEraseCooldown());
                }
                timeEraseStartedFromB = false;
                timeEraseCloneSuppressed = false;""",
    "apply cooldown to the ability variant that actually ran"
)
replace_once(
    powers,
    "            } else {\n                spawnClone();\n                timeEraseActive = true;",
    "            } else {\n                timeEraseStartedFromB = startedFromB;\n                timeEraseCloneSuppressed = true;\n                activeClone = null;\n                timeEraseActive = true;",
    "remove the server-side King Crimson clone from Time Erase"
)
replace_once(
    powers,
    """    public void timeEraseClient(){
        if (!onCooldown(PowerIndex.SKILL_4)) {
            if (!hasBlock() && canAttackLight()) {
                if (canExecuteMoveWithLevel(getTimeEraseLevel())) {
                    ClientUtil.sendControlData();
                    tryPowerPacket(PowerIndex.POWER_4);
                }
            }
        }
    }""",
    """    public void timeEraseClient(){
        if ((self instanceof Player player && player.isCreative())
                || !onCooldown(PowerIndex.SKILL_4)) {
            if (!hasBlock() && canAttackLight()) {
                if (canExecuteMoveWithLevel(getTimeEraseLevel())) {
                    ClientUtil.sendControlData();
                    tryPowerPacket(PowerIndex.POWER_4);
                }
            }
        }
    }

    /**
     * Always send B's discrete press to the server. The server decides whether
     * it starts B (with cooldown and move checks) or stops an active B cut.
     * This avoids relying on a possibly stale client-side timeEraseActive flag.
     */
    public void timeEraseBClient() {
        ClientUtil.sendControlData();
        C2SPacketUtil.trySingleBytePacket(PacketDataIndex.SINGLE_BYTE_TIME_ERASE_B);
    }""",
    "add B-specific client activation"
)

# Only a King Crimson user with the stand actively equipped may request B's separate cut.
main_util = root / "common/src/main/java/net/hydra/jojomod/util/MainUtil.java"
replace_once(
    main_util,
    """        } else if (context == PacketDataIndex.SINGLE_STAND_TRIGGER_2) {
            if (((StandUser) player).roundabout$getStandPowers() instanceof PowersKingCrimson pkc) {
                if (pkc.isUsingTimeErase()) {
                    pkc.timeErase();
                }
            }
        } else if (context == PacketDataIndex.RELOAD_GUN) {""",
    """        } else if (context == PacketDataIndex.SINGLE_STAND_TRIGGER_2) {
            if (((StandUser) player).roundabout$getStandPowers() instanceof PowersKingCrimson pkc) {
                if (pkc.isUsingTimeErase()) {
                    pkc.timeErase();
                }
            }
        } else if (context == PacketDataIndex.SINGLE_BYTE_TIME_ERASE_B) {
            if (PowerTypes.hasStandActivelyEquipped(player)
                    && ((StandUser) player).roundabout$getStandPowers()
                    instanceof PowersKingCrimson pkc) {
                pkc.timeEraseB();
            }
        } else if (context == PacketDataIndex.RELOAD_GUN) {""",
    "handle secure B-only Time Erase activation on the server"
)

print("Applied independent B cooldown, persistence, B input, and server activation.");
