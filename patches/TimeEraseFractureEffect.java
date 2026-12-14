package net.hydra.jojomod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.core.Direction;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.resources.model.BakedModel;
import net.hydra.jojomod.sound.ModSounds;
import net.hydra.jojomod.entity.stand.StandEntity;
import net.hydra.jojomod.entity.KingCrimsonCloneEntity;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.Sound;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundManager;
import net.minecraft.client.sounds.WeighedSoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.animal.WaterAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.Set;

/**
 * Client-only Time Erase scene controller.
 *
 * V retains the original departing terrain fragments. B keeps the cosmic-only
 * scene with no debris or aura, plus a subdued camera shake synchronized to the
 * instant its world blocks begin disappearing.
 */
public final class TimeEraseFractureEffect {
    private static final int RADIUS = 30;
    private static final int BAND_COUNT = 30;
    private static final int CAPTURE_BANDS_PER_TICK = 2;
    private static final int BAND_RADIUS = RADIUS / BAND_COUNT;
    private static final int MAX_BLOCKS = 9000;
    private static final int OBJECT_CAP_PER_BAND = 180;
    private static final int OBJECT_SCAN_ABOVE = 40;
    private static final int OBJECT_SCAN_BELOW = 12;

    // The first fractures open at exactly 1.60 seconds (32 client ticks),
    // then spread across the captured ground before the rocks erupt at 2.30 seconds.
    private static final int CRACK_START_TICK = 32;
    private static final int CRACK_GROW_TICKS = 14;
    private static final int CRACK_MESHES_PER_TICK = 260;
    private static final int SHATTER_TICK = 46;
    // Brief texture-preserving brightness lift, not a solid-white flash.
    private static final int BLOCK_BRIGHTEN_START_TICK = 35;
    private static final int BLOCK_BRIGHTEN_END_TICK = 37;
    private static final int NORMAL_CHUNK_HIDE_TICK = 37;
    private static final float BLOCK_BRIGHTEN_MULTIPLIER = 1.85F;
    // Massive 3D boulders split into medium rock chunks, then smaller broken pieces.
    // The three generated tiers have a hard combined ceiling of exactly 300 meshes.
    private static final int FRAGMENT_REVEAL_TICK = 35; // 1.75 s
    // Large boulders begin crumbling at exactly 1.90 s and finish by 2.30 s.
    private static final int LARGE_TO_MEDIUM_START_TICK = 38;
    private static final int LARGE_TO_MEDIUM_END_TICK = 46;
    // Medium chunks begin crumbling at exactly 2.30 s; small pieces emerge by 2.60 s.
    private static final int MEDIUM_TO_SMALL_START_TICK = 46;
    private static final int MEDIUM_TO_SMALL_END_TICK = 52;
    // Medium and small chunks remain together, then disappear by exactly 3.30 s.
    private static final int SMALL_FRAGMENT_FADE_START_TICK = 58;
    private static final int FRAGMENT_END_TICK = 66;
    // 60 large -> 150 medium -> 90 small: enough child pieces to read as real breakup.
    // The full cascade remains capped at 300 rendered meshes.
    private static final int MAX_GROUND_FRAGMENT_COUNT = 60;
    private static final int MAX_MEDIUM_FRAGMENT_COUNT = 150;
    private static final int MAX_SMALL_FRAGMENT_COUNT = 90;
    // Wide distribution gives the oversized chunks room to remain visually separate.
    private static final int FRAGMENT_RADIUS = 13;
    // B-only breakup: ten-block ground field, two irregular appearance waves,
    // and a hard 1.80-second visual end. V keeps its original timing and meshes.
    private static final int B_FRAGMENT_RADIUS = 10;
    private static final int B_ROOT_COUNT_MULTIPLIER = 5;
    private static final int B_WAVE_ONE_START_TICK = 13; // surface starts disappearing at 0.65 s
    private static final int B_WAVE_ONE_END_TICK = 23;   // first wave lasts about 0.50 s
    private static final int B_WAVE_TWO_START_TICK = 24;
    private static final int B_WAVE_TWO_END_TICK = 27;   // second wave is shorter
    private static final int B_FRAGMENT_END_TICK = 36;   // 1.80 s
    // Retained for the unused legacy crack helper; B no longer calls that renderer.
    private static final int B_CRACK_GROW_TICKS = 16;
    // Preserve V's original second-track cue; B's new ~2.74 s activation is followed
    // by the same one-second pause before the secondary track.
    private static final int SECOND_SOUND_TICK_V = 70;
    private static final int SECOND_SOUND_TICK_B = 75;
    // V keeps its original fade timing. B's terrain fade completes at 0.80 seconds.
    private static final int WORLD_FADE_START_TICK_V = 23;
    private static final int WORLD_FADE_START_TICK_B = 13;
    private static final float B_CAMERA_SHAKE_STRENGTH = 0.75F;
    private static final long WORLD_FADE_DURATION_NANOS = 150_000_000L;
    private static final int ROCK_LIFETIME_TICKS = 50;
    private static final int ROCK_FADE_TICKS = 10;
    private static final int ROCK_EMERGENCE_TICKS = 7;
    // Dissolve the captured terrain in the same short burst as the rocks launch.
    private static final int GROUND_DISSOLVE_TICKS = 4;
    private static final int ROCK_MAX_SPAWN_DELAY_TICKS = 2;
    private static final int FUTURE_LEAD_TICKS = 25;
    private static final int BIG_ROCK_COUNT = 22;
    private static final int MEDIUM_ROCK_COUNT = 26;
    private static final int SMALL_ROCK_COUNT = 52;

    private static final int[][] NEIGHBORS = {
            {1, 0, 0}, {-1, 0, 0},
            {0, 1, 0}, {0, -1, 0},
            {0, 0, 1}, {0, 0, -1}
    };

    private static final float[][] TRIANGLE_UV = {
            {1.0F, 1.0F}, {15.0F, 1.0F}, {8.0F, 15.0F}
    };
    private static final RenderType ROCK_RENDER_TYPE =
            RenderType.entityCutoutNoCull(TextureAtlas.LOCATION_BLOCKS);
    private static final RenderType FRAGMENT_RENDER_TYPE =
            RenderType.entityTranslucent(TextureAtlas.LOCATION_BLOCKS);
    private static final List<BlockRecord> BLOCKS = new ArrayList<>(MAX_BLOCKS);
    // Only real terrain-surface blocks may seed the upward rock eruption.
    private static final List<BlockRecord> GROUND_ANCHORS = new ArrayList<>(3000);
    // One world-space fracture graph is clipped into the surface columns it crosses.
    // This prevents a tiled crack pattern from being generated independently per block.
    private static final List<WorldCrackSegment> WORLD_CRACK_SEGMENTS = new ArrayList<>(320);
    // Per-column 3D trench meshes retain the existing recessed floors and raised lips.
    private static final List<GroundCrack> GROUND_CRACKS = new ArrayList<>(1200);
    private static final List<Rock> ROCKS =
            new ArrayList<>(BIG_ROCK_COUNT + MEDIUM_ROCK_COUNT + SMALL_ROCK_COUNT);
    private static final List<GroundFragment> GROUND_FRAGMENTS =
            new ArrayList<>(MAX_GROUND_FRAGMENT_COUNT);
    private static final List<FragmentShard> MEDIUM_FRAGMENTS =
            new ArrayList<>(MAX_MEDIUM_FRAGMENT_COUNT);
    private static final List<FragmentShard> SMALL_FRAGMENTS =
            new ArrayList<>(MAX_SMALL_FRAGMENT_COUNT);
    // Each entry is one immutable mesh plus its own abrupt spawn/break schedule.
    private static final List<BFragmentPiece> B_FRAGMENT_PIECES = new ArrayList<>(600);
    // Generated meshes are immutable after creation and reused by seed.
    private static final Map<Long, RockMesh> ROCK_MESH_CACHE = new HashMap<>(128);
    private static final Map<Integer, PredictionSmoother> FUTURE_PREDICTIONS = new HashMap<>(64);
    private static final Map<Integer, Long> FUTURE_PARTICLE_TIMES = new HashMap<>(64);
    private static final Map<Integer, PredictionSmoother> MOB_RENDER_POSITIONS = new HashMap<>(64);
    private static final long FUTURE_PARTICLE_INTERVAL_NANOS = 240_000_000L;
    private static final Set<SoundInstance> DELAYED_BARRAGE_SOUNDS =
            Collections.newSetFromMap(new IdentityHashMap<>());
    // Track only the sound instance emitted at the local player's block position.
    // Releasing this player's input must not stop another player's nearby sound.
    private static final Set<SoundInstance> LOCAL_BARRAGE_SOUNDS =
            Collections.newSetFromMap(new IdentityHashMap<>());
    // A delayed callback can arrive after the player releases the attack input.
    private static final Map<SoundInstance, Long> CANCELLED_BARRAGE_SOUNDS = new IdentityHashMap<>();

    private static boolean previousAbilityActive;
    private static boolean effectActive;
    private static boolean nextActivationFromB;
    private static boolean effectStartedFromB;
    private static long pendingActivationInputExpiresAtNanos;
    private static boolean secondSoundPlayed;
    private static boolean rocksCreated;
    private static boolean groundCracksCreated;
    private static boolean crackNetworkCreated;
    private static boolean worldAudioMuted;
    private static int groundCrackBuildIndex;
    private static int elapsedTicks;
    private static long worldFadeStartNanos;
    private static ClientLevel capturedLevel;
    private static double centerX;
    private static double centerY;
    private static double centerZ;

    private TimeEraseFractureEffect() {}

    /**
     * B arrives as a queued, one-shot key event. Accept it even during an active
     * cut so the server can stop B without accidentally stopping V.
     */
    public static boolean noteAbilityFourInput(boolean vKeyDown, boolean bKeyPressed) {
        if (bKeyPressed) {
            if (!effectActive && !previousAbilityActive) {
                nextActivationFromB = true;
                pendingActivationInputExpiresAtNanos = System.nanoTime() + 5_000_000_000L;
            }
            return true;
        }
        if (effectActive || previousAbilityActive) return false;
        if (vKeyDown) {
            nextActivationFromB = false;
            pendingActivationInputExpiresAtNanos = System.nanoTime() + 5_000_000_000L;
        }
        return false;
    }

    public static void tick(LocalPlayer player, boolean abilityActive) {
        if (player == null) {
            reset();
            return;
        }

        ClientLevel level = (ClientLevel) player.level();
        if (capturedLevel != null && capturedLevel != level) {
            reset();
        }

        if (!effectActive && pendingActivationInputExpiresAtNanos != 0L
                && System.nanoTime() > pendingActivationInputExpiresAtNanos) {
            nextActivationFromB = false;
            pendingActivationInputExpiresAtNanos = 0L;
        }

        // Keep ordinary world audio muted only for the active PvP cut.
        if (!abilityActive) {
            restoreWorldAudio();
        }

        if (abilityActive && !previousAbilityActive) {
            begin(player, level);
        } else if (effectActive) {
            if (!abilityActive || !ClientUtil.renderTimeErase()) {
                // A manual ability release ends the local scene immediately, even while
                // the base skybox is still running its short visual fade-out.
                stopMainTimeEraseSound();
                restoreWorldAudio();
                effectActive = false;
                effectStartedFromB = false;
                nextActivationFromB = false;
                pendingActivationInputExpiresAtNanos = 0L;
                TimeEraseTerrainChunks.reset();
                BLOCKS.clear();
                GROUND_ANCHORS.clear();
                ROCKS.clear();
                GROUND_CRACKS.clear();
                GROUND_FRAGMENTS.clear();
        MEDIUM_FRAGMENTS.clear();
        SMALL_FRAGMENTS.clear();
                B_FRAGMENT_PIECES.clear();
                WORLD_CRACK_SEGMENTS.clear();
                crackNetworkCreated = false;
                groundCracksCreated = false;
                groundCrackBuildIndex = 0;
                FUTURE_PREDICTIONS.clear();
                FUTURE_PARTICLE_TIMES.clear();
                MOB_RENDER_POSITIONS.clear();
            } else {
                elapsedTicks++;
                int fadeStartTick = effectStartedFromB
                        ? WORLD_FADE_START_TICK_B : WORLD_FADE_START_TICK_V;
                if (elapsedTicks >= fadeStartTick && worldFadeStartNanos == 0L) {
                    worldFadeStartNanos = System.nanoTime();
                }

                int secondSoundTick = effectStartedFromB
                        ? SECOND_SOUND_TICK_B : SECOND_SOUND_TICK_V;
                if (!secondSoundPlayed && elapsedTicks >= secondSoundTick) {
                    Minecraft.getInstance().getSoundManager().play(
                            SimpleSoundInstance.forUI(ModSounds.TIME_ERASE_PVP_MAIN_EVENT, 1.0F));
                    secondSoundPlayed = true;
                }
            }
        }

        previousAbilityActive = abilityActive;
    }

    private static void begin(LocalPlayer player, ClientLevel level) {
        BLOCKS.clear();
        GROUND_ANCHORS.clear();
        ROCKS.clear();
        GROUND_CRACKS.clear();
        GROUND_FRAGMENTS.clear();
        MEDIUM_FRAGMENTS.clear();
        SMALL_FRAGMENTS.clear();
        B_FRAGMENT_PIECES.clear();
        WORLD_CRACK_SEGMENTS.clear();
        crackNetworkCreated = false;
        groundCrackBuildIndex = 0;
        capturedLevel = level;
        effectStartedFromB = nextActivationFromB
                && pendingActivationInputExpiresAtNanos >= System.nanoTime();
        nextActivationFromB = false;
        pendingActivationInputExpiresAtNanos = 0L;

        centerX = player.getX();
        centerY = player.getY();
        centerZ = player.getZ();

        // V retains its original terrain-island rendering exactly as before.
        // B builds an independent set of grounded stone fragments and surface cracks.
        if (effectStartedFromB) {
            TimeEraseTerrainChunks.reset();
            createBFragmentBreakup(level, player);
        } else {
            TimeEraseTerrainChunks.capture(level, player);
        }

        elapsedTicks = 0;
        worldFadeStartNanos = 0L;
        effectActive = true;
        // PvP base: no debris is generated or rendered; only the cosmic scene remains.
        secondSoundPlayed = false;
        rocksCreated = false;
        groundCracksCreated = false;
        groundCrackBuildIndex = 0;
        FUTURE_PREDICTIONS.clear();
        FUTURE_PARTICLE_TIMES.clear();
        MOB_RENDER_POSITIONS.clear();
        muteWorldAudio();
        // V keeps the original activation recording. B uses a separate event and asset.
        Minecraft.getInstance().getSoundManager().play(
                SimpleSoundInstance.forUI(
                        effectStartedFromB
                                ? ModSounds.TIME_ERASE_B_ACTIVATION_EVENT
                                : ModSounds.TIME_ERASE_FULL_EVENT,
                        1.0F));
    }

    private static void stopMainTimeEraseSound() {
        Minecraft.getInstance().getSoundManager().stop(
                ModSounds.TIME_ERASE_FULL_ID, SoundSource.MASTER);
        Minecraft.getInstance().getSoundManager().stop(
                ModSounds.TIME_ERASE_B_ACTIVATION_ID, SoundSource.MASTER);
        Minecraft.getInstance().getSoundManager().stop(
                ModSounds.TIME_ERASE_PVP_MAIN_ID, SoundSource.MASTER);
    }

    public static void reset() {
        stopMainTimeEraseSound();
        restoreWorldAudio();
        TimeEraseTerrainChunks.reset();
        BLOCKS.clear();
        GROUND_ANCHORS.clear();
        ROCKS.clear();
        GROUND_CRACKS.clear();
        GROUND_FRAGMENTS.clear();
        MEDIUM_FRAGMENTS.clear();
        SMALL_FRAGMENTS.clear();
        B_FRAGMENT_PIECES.clear();
        WORLD_CRACK_SEGMENTS.clear();
        crackNetworkCreated = false;
        groundCrackBuildIndex = 0;
        capturedLevel = null;
        previousAbilityActive = false;
        effectActive = false;
        nextActivationFromB = false;
        effectStartedFromB = false;
        pendingActivationInputExpiresAtNanos = 0L;
        secondSoundPlayed = false;
        DELAYED_BARRAGE_SOUNDS.clear();
        rocksCreated = false;
        groundCracksCreated = false;
        groundCrackBuildIndex = 0;
        elapsedTicks = 0;
        worldFadeStartNanos = 0L;
        FUTURE_PREDICTIONS.clear();
        FUTURE_PARTICLE_TIMES.clear();
        MOB_RENDER_POSITIONS.clear();
    }

    /**
     * Mutes every world audio category locally while preserving the user's
     * configured slider values. Only live SoundManager category gains change.
     * Allowed King Crimson sounds are re-routed through MASTER by the mixin,
     * with their original category volume folded into the sound instance itself.
     */
    private static void muteWorldAudio() {
        if (worldAudioMuted) return;
        Minecraft minecraft = Minecraft.getInstance();
        SoundManager soundManager = minecraft.getSoundManager();
        for (SoundSource source : SoundSource.values()) {
            if (source != SoundSource.MASTER) {
                soundManager.updateSourceVolume(source, 0.0F);
            }
        }
        worldAudioMuted = true;
    }

    /** Restores category gains from the player's current audio settings. */
    private static void restoreWorldAudio() {
        if (!worldAudioMuted) return;
        Minecraft minecraft = Minecraft.getInstance();
        SoundManager soundManager = minecraft.getSoundManager();
        worldAudioMuted = false;
        for (SoundSource source : SoundSource.values()) {
            if (source != SoundSource.MASTER) {
                soundManager.updateSourceVolume(
                        source, minecraft.options.getSoundSourceVolume(source));
            }
        }
    }

    /**
     * Smoothly darken chunk geometry toward the black cosmic void before it
     * disappears. The frame partial tick keeps the fade smooth above 20 FPS.
     */
    /** Briefly brighten rendered block textures without turning the whole surface white. */
    /** No brightening flash: terrain dims only during the short final transition. */
    public static float getWorldBlockFadeBrightness() {
        // Once Time Erase ends, never carry its final zero brightness into normal terrain rendering.
        if (!effectActive || worldFadeStartNanos == 0L) return 1.0F;
        double raw = (System.nanoTime() - worldFadeStartNanos)
                / (double) WORLD_FADE_DURATION_NANOS;
        float progress = (float) Math.max(0.0D, Math.min(1.0D, raw));
        float eased = progress * progress * (3.0F - 2.0F * progress);
        return 1.0F - eased;
    }

    private static boolean isWorldFadeComplete() {
        return worldFadeStartNanos != 0L
                && System.nanoTime() - worldFadeStartNanos >= WORLD_FADE_DURATION_NANOS;
    }

    /** Hide world clutter after the selected V/B terrain fade has finished. */
    /** Smooth camera rumble, synchronized to the start of the selected world fade. */
    public static Vec3 getCameraShakeOffset(float partialTick) {
        float envelope = getCameraShakeEnvelope(partialTick);
        if (envelope <= 0.0F) return Vec3.ZERO;

        // V keeps its original one-second shake at full strength. B starts when
        // its blocks begin fading and uses 75% of V's strength.
        double time = Math.max(0.0D,
                elapsedTicks + partialTick - getCameraShakeStartTick()) / 20.0D;
        float strength = getCameraShakeStrength();
        double x = Math.sin(time * 31.0D + 0.35D) * 0.0144D * envelope * strength;
        double y = Math.sin(time * 43.0D + 1.10D) * 0.020D * envelope * strength;
        double z = Math.sin(time * 27.0D + 2.05D) * 0.0112D * envelope * strength;
        return new Vec3(x, y, z);
    }

    public static float getCameraShakeYaw(float partialTick) {
        if (!effectActive) return 0.0F;
        double time = Math.max(0.0D,
                elapsedTicks + partialTick - getCameraShakeStartTick()) / 20.0D;
        return (float) (Math.sin(time * 30.0D + 0.60D)
                * 0.36D * getCameraShakeEnvelope(partialTick) * getCameraShakeStrength());
    }

    public static float getCameraShakePitch(float partialTick) {
        if (!effectActive) return 0.0F;
        double time = Math.max(0.0D,
                elapsedTicks + partialTick - getCameraShakeStartTick()) / 20.0D;
        return (float) (Math.sin(time * 37.0D + 1.70D)
                * 0.28D * getCameraShakeEnvelope(partialTick) * getCameraShakeStrength());
    }

    private static float getCameraShakeStartTick() {
        return effectStartedFromB ? WORLD_FADE_START_TICK_B : WORLD_FADE_START_TICK_V;
    }

    private static float getCameraShakeStrength() {
        return effectStartedFromB ? B_CAMERA_SHAKE_STRENGTH : 1.0F;
    }

    private static float getCameraShakeEnvelope(float partialTick) {
        if (!effectActive) return 0.0F;

        // Start on the exact tick the world fade begins. Keep V's original 20-tick
        // envelope and give B the same timing with a slightly lower amplitude.
        float age = elapsedTicks + partialTick - getCameraShakeStartTick();
        if (age < 0.0F || age >= 20.0F) return 0.0F;

        float fadeIn = smoothstep01(age / 2.0F);
        float fadeOut = 1.0F - smoothstep01((age - 16.0F) / 4.0F);
        return fadeIn * fadeOut;
    }

    private static float smoothstep01(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        return t * t * (3.0F - 2.0F * t);
    }

    public static boolean isTimeEraseAuraActive() {
        return effectActive;
    }

    public static boolean shouldHideWorldObjects() {
        return effectActive && isWorldFadeComplete();
    }

    /** Beds and chest blocks are intentionally excluded from both captured terrain passes. */
    public static boolean shouldExcludeCapturedBlock(BlockState state) {
        if (state == null) return true;
        net.minecraft.world.level.block.Block block = state.getBlock();
        return block instanceof net.minecraft.world.level.block.BedBlock
                || block instanceof net.minecraft.world.level.block.ChestBlock
                || block == Blocks.ENDER_CHEST;
    }

    /** Hide bed and chest block-entity models from the first frame of Time Erase. */
    public static boolean shouldHideTimeEraseBlockEntity(
            net.minecraft.world.level.block.entity.BlockEntity blockEntity) {
        return effectActive && blockEntity != null
                && shouldExcludeCapturedBlock(blockEntity.getBlockState());
    }

    /**
     * Remove fish and cave-dwelling mobs from the local Time Erase scene.
     * Fish are hidden everywhere; other mobs are hidden only when their
     * vertical center is clearly below the local world-surface height.
     */
    public static boolean shouldHideTimeEraseEntity(net.minecraft.world.entity.Entity entity) {
        if (entity == null) return false;

        LocalPlayer viewer = Minecraft.getInstance().player;

        // Hide a player who is currently in Time Erase from every other client.
        // This runs before EntityRenderDispatcher, removing the body, armor,
        // held items, name tag and shadow in one pass.
        if (entity instanceof Player player
                && player != viewer
                && net.hydra.jojomod.event.index.PowerTypes.isErasingTime(player)) {
            return true;
        }

        // Hide any clone left by an earlier activation, plus the owner's Stand,
        // so no duplicate body or unattached Stand remains visible to observers.
        if (entity instanceof KingCrimsonCloneEntity clone
                && clone.getPlayer() != null
                && net.hydra.jojomod.event.index.PowerTypes.isErasingTime(clone.getPlayer())) {
            return true;
        }
        if (entity instanceof StandEntity stand
                && stand.getUser() instanceof Player owner
                && owner != viewer
                && net.hydra.jojomod.event.index.PowerTypes.isErasingTime(owner)) {
            return true;
        }

        if (!effectActive) return false;
        if (entity instanceof net.minecraft.world.entity.projectile.AbstractArrow) return true;
        if (!(entity instanceof net.minecraft.world.entity.Mob)) return false;

        // Apply the 30-block mob view limit from the beginning of the cut.
        if (viewer != null && entity.distanceToSqr(viewer) > 900.0D) return true;

        if (!shouldHideWorldObjects()) return false;
        if (entity instanceof AbstractFish) return true;

        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) return false;

        BlockPos position = entity.blockPosition();
        int surfaceY = level.getHeight(
                Heightmap.Types.WORLD_SURFACE, position.getX(), position.getZ());
        if (surfaceY <= level.getMinBuildHeight()) return false;

        double entityCenterY = entity.getY() + entity.getBbHeight() * 0.5D;
        return entityCenterY < surfaceY - 2.5D;
    }

    public static boolean shouldHideWorldBlocks() {
        return effectActive && isWorldFadeComplete();
    }

    public static boolean isWorldBlockFadeActive() {
        return effectActive && worldFadeStartNanos != 0L && !isWorldFadeComplete();
    }

    public static boolean isWorldAudioMuted() {
        return worldAudioMuted;
    }

    public static boolean isKingCrimsonBarrageSound(SoundInstance sound) {
        return sound != null && sound.getLocation().equals(ModSounds.KING_CRIMSON_BARRAGE_ID);
    }

    public static void markBarrageSoundDelayed(SoundInstance sound) {
        if (isKingCrimsonBarrageSound(sound)) {
            pruneCancelledBarrageSounds();
            DELAYED_BARRAGE_SOUNDS.add(sound);
            LocalPlayer player = Minecraft.getInstance().player;
            if (player != null) {
                BlockPos soundPos = BlockPos.containing(sound.getX(), sound.getY(), sound.getZ());
                if (soundPos.equals(player.blockPosition())) {
                    LOCAL_BARRAGE_SOUNDS.add(sound);
                }
            }
        }
    }

    public static boolean consumeBarrageSoundDelay(SoundInstance sound) {
        return DELAYED_BARRAGE_SOUNDS.remove(sound);
    }

    /** Stops only the barrage recording emitted by this client's player input. */
    public static void stopLocalKingCrimsonBarrageSound() {
        if (LOCAL_BARRAGE_SOUNDS.isEmpty()) return;

        long expiry = System.nanoTime() + 1_000_000_000L;
        SoundManager soundManager = Minecraft.getInstance().getSoundManager();
        for (SoundInstance sound : new ArrayList<>(LOCAL_BARRAGE_SOUNDS)) {
            if (DELAYED_BARRAGE_SOUNDS.remove(sound)) {
                CANCELLED_BARRAGE_SOUNDS.put(sound, expiry);
            }
            soundManager.stop(sound);
        }
        LOCAL_BARRAGE_SOUNDS.clear();
    }

    public static boolean consumeCancelledBarrageSound(SoundInstance sound) {
        if (sound == null) return false;
        pruneCancelledBarrageSounds();
        return CANCELLED_BARRAGE_SOUNDS.remove(sound) != null;
    }

    private static void pruneCancelledBarrageSounds() {
        long now = System.nanoTime();
        CANCELLED_BARRAGE_SOUNDS.entrySet().removeIf(entry -> entry.getValue() < now);
    }

    /**
     * The allowlist is intentionally narrow: only activation, end, Diavolo's
     * theme and King Crimson's own nearby punch/barrage sounds remain audible.
     */
    public static boolean isAllowedTimeEraseSound(SoundInstance sound) {
        if (sound == null) return false;
        ResourceLocation id = sound.getLocation();

        if (id.equals(ModSounds.TIME_ERASE_FULL_ID)
                || id.equals(ModSounds.TIME_ERASE_B_ACTIVATION_ID)
                || id.equals(ModSounds.TIME_ERASE_PVP_MAIN_ID)
                || id.equals(ModSounds.TIME_ERASE_END_ID)) {
            return true;
        }

        String namespace = id.getNamespace();
        String path = id.getPath();
        boolean kingCrimsonCombat =
                "roundabout".equals(namespace)
                        && (path.equals("king_crimson_barrage")
                        || path.equals("king_crimson_punch")
                        || path.startsWith("king_crimson_punch_")
                        || path.equals("punch_sfx1")
                        || path.equals("punch_sfx2")
                        || path.equals("punch_sfx3")
                        || path.equals("punch_sfx4")
                        || path.startsWith("stand_barrage_"));
        boolean vanillaPlayerAttack =
                "minecraft".equals(namespace)
                        && path.startsWith("entity.player.attack.");
        if (!kingCrimsonCombat && !vanillaPlayerAttack) return false;

        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null) return false;
        double dx = sound.getX() - player.getX();
        double dy = sound.getY() - (player.getY() + player.getBbHeight() * 0.5D);
        double dz = sound.getZ() - player.getZ();
        // Roundabout emits the owner's stand attacks at, or just in front of,
        // the owner. Keep this tight so a nearby opponent's hits stay muted.
        return dx * dx + dy * dy + dz * dz <= 6.0D * 6.0D;
    }

    /**
     * null suppresses an event. Allowed events retain their 3D position and
     * original category slider level while bypassing the temporarily muted
     * category through the still-active MASTER output.
     */
    public static SoundInstance routeTimeEraseSound(SoundInstance sound) {
        if (sound == null) return null;
        // The stock activation packet is replaced by our explicit MASTER-channel playback.
        // This prevents the PLAYERS category mute from swallowing the beginning of the track.
        if (worldAudioMuted && sound.getLocation().equals(ModSounds.TIME_ERASE_FULL_ID)
                && sound.getSource() != SoundSource.MASTER) {
            return null;
        }
        if (!worldAudioMuted && !ClientUtil.isUsingTimeErase) return sound;
        if (!isAllowedTimeEraseSound(sound)) return null;
        if (sound.getSource() == SoundSource.MASTER) return sound;

        Minecraft minecraft = Minecraft.getInstance();
        float originalCategoryVolume =
                minecraft.options.getSoundSourceVolume(sound.getSource());
        return new TimeEraseMasterSoundInstance(sound, originalCategoryVolume);
    }

    private static final class TimeEraseMasterSoundInstance implements SoundInstance {
        private final SoundInstance original;
        private final float originalCategoryVolume;

        private TimeEraseMasterSoundInstance(SoundInstance original, float originalCategoryVolume) {
            this.original = original;
            this.originalCategoryVolume = originalCategoryVolume;
        }

        @Override
        public ResourceLocation getLocation() {
            return original.getLocation();
        }

        @Override
        public WeighedSoundEvents resolve(SoundManager soundManager) {
            return original.resolve(soundManager);
        }

        @Override
        public Sound getSound() {
            return original.getSound();
        }

        @Override
        public SoundSource getSource() {
            return SoundSource.MASTER;
        }

        @Override
        public boolean isLooping() {
            return original.isLooping();
        }

        @Override
        public boolean isRelative() {
            return original.isRelative();
        }

        @Override
        public int getDelay() {
            return original.getDelay();
        }

        @Override
        public float getVolume() {
            return original.getVolume() * originalCategoryVolume;
        }

        @Override
        public float getPitch() {
            return original.getPitch();
        }

        @Override
        public double getX() {
            return original.getX();
        }

        @Override
        public double getY() {
            return original.getY();
        }

        @Override
        public double getZ() {
            return original.getZ();
        }

        @Override
        public Attenuation getAttenuation() {
            return original.getAttenuation();
        }

        @Override
        public boolean canStartSilent() {
            return original.canStartSilent();
        }

        @Override
        public boolean canPlaySound() {
            return original.canPlaySound();
        }
    }

    /**
     * Capture exposed block models in one one-block-wide radial ring. The scan
     * extends above the ground to include trees and structures, and a few blocks
     * below the surface to preserve exposed cliff faces. Buried underground mass
     * is intentionally excluded.
     */
    private static void captureBand(ClientLevel level, int cx, int cy, int cz, int bandIndex) {
        if (bandIndex < 0 || bandIndex >= BAND_COUNT || BLOCKS.size() >= MAX_BLOCKS) return;

        int outerRadius = Math.min(RADIUS, (bandIndex + 1) * BAND_RADIUS);
        int innerRadius = bandIndex * BAND_RADIUS;
        int outerSquared = outerRadius * outerRadius;
        int innerSquared = innerRadius * innerRadius;
        int objectCapacity = OBJECT_CAP_PER_BAND;

        // Ground columns are stored separately. Surface blocks can no longer
        // consume the quota reserved for trees and other visible objects.
        List<BlockSnapshot> surfaceSnapshots = new ArrayList<>();
        List<BlockSnapshot> treeSnapshots = new ArrayList<>(objectCapacity);
        List<BlockSnapshot> objectSnapshots = new ArrayList<>(objectCapacity);
        BlockPos.MutableBlockPos scanPos = new BlockPos.MutableBlockPos();

        for (int x = cx - outerRadius; x <= cx + outerRadius; x++) {
            int dx = x - cx;
            for (int z = cz - outerRadius; z <= cz + outerRadius; z++) {
                int dz = z - cz;
                int distanceSquared = dx * dx + dz * dz;
                if (distanceSquared > outerSquared
                        || (bandIndex > 0 && distanceSquared <= innerSquared)) {
                    continue;
                }

                int surfaceY = findTerrainSurfaceY(level, x, z);
                if (surfaceY == Integer.MIN_VALUE) continue;

                scanPos.set(x, surfaceY, z);
                BlockState surfaceState = level.getBlockState(scanPos);
                if (!surfaceState.isAir()
                        && surfaceState.getFluidState().isEmpty()
                        && surfaceState.getRenderShape() != RenderShape.INVISIBLE
                        && !shouldExcludeCapturedBlock(surfaceState)) {
                    surfaceSnapshots.add(new BlockSnapshot(x, surfaceY, z, surfaceState));
                }

                int minY = Math.max(level.getMinBuildHeight(), surfaceY - OBJECT_SCAN_BELOW);
                int maxY = Math.min(level.getMaxBuildHeight() - 1, surfaceY + OBJECT_SCAN_ABOVE);

                for (int y = maxY; y >= minY; y--) {
                    if (y == surfaceY) continue;
                    scanPos.set(x, y, z);
                    BlockState state = level.getBlockState(scanPos);
                    if (state.isAir()
                            || !state.getFluidState().isEmpty()
                            || state.getRenderShape() == RenderShape.INVISIBLE
                            || shouldExcludeCapturedBlock(state)) {
                        continue;
                    }

                    // Keep complete tree structures, including leaves enclosed
                    // by other leaves. Other blocks must have an exposed face.
                    boolean treePart = state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES);
                    if (treePart) {
                        if (treeSnapshots.size() < objectCapacity) {
                            treeSnapshots.add(new BlockSnapshot(x, y, z, state));
                        }
                    } else if (hasExposedFace(level, x, y, z)
                            && objectSnapshots.size() < objectCapacity) {
                        objectSnapshots.add(new BlockSnapshot(x, y, z, state));
                    }
                }
            }
        }

        for (BlockSnapshot snapshot : surfaceSnapshots) {
            if (BLOCKS.size() >= MAX_BLOCKS) return;
            BlockRecord groundAnchor = new BlockRecord(level, snapshot);
            BLOCKS.add(groundAnchor);
            GROUND_ANCHORS.add(groundAnchor);
        }

        // Trees are prioritized over incidental exposed blocks. We no longer
        // use random reservoir sampling, which previously removed many leaves
        // and log segments from the same tree.
        int remaining = Math.min(objectCapacity, MAX_BLOCKS - BLOCKS.size());
        int added = 0;
        for (BlockSnapshot snapshot : treeSnapshots) {
            if (added >= remaining) break;
            BLOCKS.add(new BlockRecord(level, snapshot));
            added++;
        }
        for (BlockSnapshot snapshot : objectSnapshots) {
            if (added >= remaining) break;
            BLOCKS.add(new BlockRecord(level, snapshot));
            added++;
        }
    }

    private static int findTerrainSurfaceY(ClientLevel level, int x, int z) {
        int topY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        for (int y = topY; y >= level.getMinBuildHeight(); y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()
                    || !state.getFluidState().isEmpty()
                    || state.getRenderShape() == RenderShape.INVISIBLE
                    || state.is(BlockTags.LEAVES)
                    || state.is(BlockTags.LOGS)
                    || !state.isSolidRender(level, pos)) {
                continue;
            }
            return y;
        }
        return Integer.MIN_VALUE;
    }

    private static boolean hasExposedFace(ClientLevel level, int x, int y, int z) {
        BlockPos.MutableBlockPos neighborPos = new BlockPos.MutableBlockPos();
        for (int[] offset : NEIGHBORS) {
            neighborPos.set(x + offset[0], y + offset[1], z + offset[2]);
            BlockState neighbor = level.getBlockState(neighborPos);
            if (neighbor.isAir() || !neighbor.isSolidRender(level, neighborPos)) {
                return true;
            }
        }
        return false;
    }

    /** V retains terrain islands; B renders a separate, grounded, rapidly crumbling rock field. */
    public static void render(PoseStack poseStack, MultiBufferSource.BufferSource buffer,
                              Camera camera, float partialTick) {
        if (!effectActive) return;
        if (effectStartedFromB) {
            renderBFragmentBreakup(poseStack, buffer, camera, partialTick);
            return;
        }
        TimeEraseTerrainChunks.render(poseStack, buffer, camera, elapsedTicks + partialTick);
    }

    private static float clamp01(float value) { return Math.max(0.0F, Math.min(1.0F, value)); }

    /**
     * Generate the bounded large/medium/small stone-fragment set across a 13-block radius.
     * The total number of visible debris meshes never exceeds 300.
     */

    /**
     * B snapshots exposed top-surface blocks within ten blocks of the player.
     * Only low-poly stone debris is rendered on the ground; the surface is not cracked.
     * Fragments remain grounded and never launch upward, hover, or move into the camera.
     */
    private static void createBFragmentBreakup(ClientLevel level, LocalPlayer player) {
        B_FRAGMENT_PIECES.clear();
        BLOCKS.clear();
        GROUND_ANCHORS.clear();
        GROUND_CRACKS.clear();
        WORLD_CRACK_SEGMENTS.clear();
        if (level == null || player == null) return;

        long seed = (((long) Math.floor(centerX)) * 0x9E3779B97F4A7C15L)
                ^ (((long) Math.floor(centerZ)) * 0xC2B2AE3D27D4EB4FL)
                ^ 0x4246524143545552L;
        Random random = new Random(seed);
        List<BlockSnapshot> candidates = new ArrayList<>(B_FRAGMENT_RADIUS * B_FRAGMENT_RADIUS * 4);
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();
        int centerBlockX = (int) Math.floor(centerX);
        int centerBlockZ = (int) Math.floor(centerZ);

        for (int x = centerBlockX - B_FRAGMENT_RADIUS;
             x <= centerBlockX + B_FRAGMENT_RADIUS; x++) {
            for (int z = centerBlockZ - B_FRAGMENT_RADIUS;
                 z <= centerBlockZ + B_FRAGMENT_RADIUS; z++) {
                int dx = x - centerBlockX;
                int dz = z - centerBlockZ;
                if (dx * dx + dz * dz > B_FRAGMENT_RADIUS * B_FRAGMENT_RADIUS) continue;

                int surfaceY = findTerrainSurfaceY(level, x, z);
                if (surfaceY == Integer.MIN_VALUE) continue;
                mutable.set(x, surfaceY, z);
                BlockState state = level.getBlockState(mutable);
                if (state.isAir()
                        || !state.getFluidState().isEmpty()
                        || state.getRenderShape() == RenderShape.INVISIBLE
                        || state.is(BlockTags.LEAVES)
                        || state.is(BlockTags.LOGS)
                        || !state.isSolidRender(level, mutable)) {
                    continue;
                }

                BlockSnapshot snapshot = new BlockSnapshot(x, surfaceY, z, state);
                candidates.add(snapshot);
                BlockRecord anchor = new BlockRecord(level, snapshot);
                BLOCKS.add(anchor);
                GROUND_ANCHORS.add(anchor);
            }
        }

        if (candidates.isEmpty()) return;

        // B is a debris-only effect: no crack network or trench geometry is generated.
        crackNetworkCreated = false;
        groundCracksCreated = false;
        groundCrackBuildIndex = 0;

        // Five times as many roots as the previous B pass; smaller footprints
        // let the full field stay dense without forcing fragments to overlap.
        List<BFragmentPlacement> occupied = new ArrayList<>(24);
        addBFragmentRoots(level, candidates, occupied, random,
                0, 4 * B_ROOT_COUNT_MULTIPLIER, B_WAVE_ONE_START_TICK, B_WAVE_ONE_END_TICK, true);
        addBFragmentRoots(level, candidates, occupied, random,
                0, 2 * B_ROOT_COUNT_MULTIPLIER, B_WAVE_TWO_START_TICK, B_WAVE_TWO_END_TICK, false);
        addBFragmentRoots(level, candidates, occupied, random,
                1, 5 * B_ROOT_COUNT_MULTIPLIER, B_WAVE_ONE_START_TICK, B_WAVE_ONE_END_TICK, false);
        addBFragmentRoots(level, candidates, occupied, random,
                1, 3 * B_ROOT_COUNT_MULTIPLIER, B_WAVE_TWO_START_TICK, B_WAVE_TWO_END_TICK, false);
        addBFragmentRoots(level, candidates, occupied, random,
                2, 6 * B_ROOT_COUNT_MULTIPLIER, B_WAVE_ONE_START_TICK, B_WAVE_ONE_END_TICK, false);
        addBFragmentRoots(level, candidates, occupied, random,
                2, 4 * B_ROOT_COUNT_MULTIPLIER, B_WAVE_TWO_START_TICK, B_WAVE_TWO_END_TICK, false);
    }

    /**
     * Pick a chaotic but non-overlapping set of root chunks. One low-profile
     * giant may be placed directly beneath the player; its top stays below eye level.
     */
    private static void addBFragmentRoots(ClientLevel level,
                                          List<BlockSnapshot> candidates,
                                          List<BFragmentPlacement> occupied,
                                          Random random, int stage, int count,
                                          int waveStart, int waveEnd,
                                          boolean reserveUnderfoot) {
        if (count <= 0 || candidates.isEmpty()) return;
        List<BlockSnapshot> order = new ArrayList<>(candidates);
        int added = 0;

        if (reserveUnderfoot && stage == 0) {
            BlockSnapshot nearest = null;
            double nearestDistanceSquared = 2.25D;
            for (BlockSnapshot candidate : order) {
                double dx = candidate.x + 0.5D - centerX;
                double dz = candidate.z + 0.5D - centerZ;
                double distanceSquared = dx * dx + dz * dz;
                if (distanceSquared < nearestDistanceSquared) {
                    nearestDistanceSquared = distanceSquared;
                    nearest = candidate;
                }
            }
            if (nearest != null && tryAddBFragmentRoot(level, nearest, occupied, random,
                    stage, getBWaveSpawnTick(random, waveStart, waveEnd, 0, count), true)) {
                order.remove(nearest);
                added++;
            }
        }

        Collections.shuffle(order, random);
        for (BlockSnapshot candidate : order) {
            if (added >= count) break;
            int spawnTick = getBWaveSpawnTick(random, waveStart, waveEnd, added, count);
            if (tryAddBFragmentRoot(level, candidate, occupied, random,
                    stage, spawnTick, false)) {
                added++;
            }
        }
    }

    private static boolean tryAddBFragmentRoot(ClientLevel level, BlockSnapshot source,
                                                List<BFragmentPlacement> occupied,
                                                Random random, int stage,
                                                int spawnTick, boolean underfoot) {
        // Jitter centers within each source column so five times as many pieces
        // can occupy the same radius without forming a rigid block grid.
        float worldX = underfoot ? source.x + 0.5F
                : source.x + 0.18F + random.nextFloat() * 0.64F;
        float worldZ = underfoot ? source.z + 0.5F
                : source.z + 0.18F + random.nextFloat() * 0.64F;
        int meshClass = stage == 0 ? (underfoot ? 3 : 0) : stage == 1 ? 1 : 2;
        float scale = stage == 0
                ? (1.42F + random.nextFloat() * 0.22F) * (underfoot ? 1.0F : 0.55F)
                : stage == 1
                ? (0.92F + random.nextFloat() * 0.18F) * 0.60F
                : (0.55F + random.nextFloat() * 0.15F) * 0.58F;
        RockMesh mesh = createRockMesh(new Random(random.nextLong()), meshClass);
        GroundFragment fragment = createBGroundFragment(level, random, worldX, worldZ,
                source.y + 1.0F, mesh, scale, Blocks.STONE.defaultBlockState());
        float radius = getFragmentFootprintRadius(mesh, scale);

        double dx = worldX - centerX;
        double dz = worldZ - centerZ;
        if (Math.sqrt(dx * dx + dz * dz) + radius > B_FRAGMENT_RADIUS - 0.12D) {
            return false;
        }

        for (BFragmentPlacement previous : occupied) {
            double px = worldX - previous.x;
            double pz = worldZ - previous.z;
            double minimumSeparation = radius + previous.radius + 0.16D;
            if (px * px + pz * pz < minimumSeparation * minimumSeparation) {
                return false;
            }
        }

        occupied.add(new BFragmentPlacement(worldX, worldZ, radius));
        addBFragmentCascade(fragment, radius, stage, spawnTick, true, random);
        return true;
    }

    private static int getBWaveSpawnTick(Random random, int start, int end,
                                         int index, int count) {
        if (count <= 1 || index >= count - 1) return end;
        int span = Math.max(1, end - start + 1);
        float fraction = (index + random.nextFloat() * 0.55F) / (float) count;
        return start + Math.min(span - 1, (int) (fraction * span));
    }

    /**
     * Every visible parent is replaced abruptly by children, never alpha-faded.
     * The children are confined to the parent's footprint and are spaced from
     * one another, so a crumble never turns into a single overlapping pile.
     */
    private static void addBFragmentCascade(GroundFragment parent, float parentRadius,
                                            int stage, int spawnTick, boolean root,
                                            Random random) {
        int lifetime = root ? 3 : getBFragmentChildLifetime(stage);
        B_FRAGMENT_PIECES.add(new BFragmentPiece(parent, spawnTick, lifetime));
        if (stage >= 4) return;

        int childStage = stage + 1;
        int childCount = stage == 0 ? 3 : 2;
        float childRadius = parentRadius * (stage == 0 ? 0.34F : 0.39F);
        float childOffset = parentRadius * (stage == 0 ? 0.48F : 0.50F);
        float baseAngle = random.nextFloat() * (float) (Math.PI * 2.0D);
        int childMeshClass = childStage == 1 ? 1 : 2;
        float parentGroundTop = parent.y
                + getLowestRotatedMeshY(parent.mesh, parent.pitch, parent.roll) * parent.scale
                - 0.015F;

        for (int i = 0; i < childCount; i++) {
            RockMesh mesh = createRockMesh(new Random(random.nextLong()), childMeshClass);
            float unitRadius = Math.max(0.001F, getFragmentFootprintRadius(mesh, 1.0F));
            float scale = childRadius / unitRadius;
            float angle = baseAngle
                    + (float) (Math.PI * 2.0D * i / childCount)
                    + (random.nextFloat() - 0.5F) * 0.10F;
            float x = parent.x + (float) Math.cos(angle) * childOffset;
            float z = parent.z + (float) Math.sin(angle) * childOffset;
            GroundFragment child = createBGroundFragment(capturedLevel, random, x, z,
                    parentGroundTop, mesh, scale, parent.material);
            float actualRadius = getFragmentFootprintRadius(mesh, scale);

            // The chosen ratios fit every child inside the parent. This guard
            // also protects unusual generated profiles from protruding.
            if (childOffset + actualRadius > parentRadius * 0.94F) {
                float allowedRadius = Math.max(0.025F, parentRadius * 0.94F - childOffset);
                scale *= allowedRadius / Math.max(0.001F, actualRadius);
                child = createBGroundFragment(capturedLevel, random, x, z,
                        parentGroundTop, mesh, scale, parent.material);
                actualRadius = getFragmentFootprintRadius(mesh, scale);
            }

            addBFragmentCascade(child, actualRadius, childStage,
                    spawnTick + lifetime, false, random);
        }
    }

    private static int getBFragmentChildLifetime(int stage) {
        return switch (stage) {
            case 1, 2 -> 2; // each child crumbles again after 0.10 s
            case 3, 4 -> 1; // crumbs and final dust break/disappear after 0.05 s
            default -> 1;
        };
    }

    private static GroundFragment createBGroundFragment(ClientLevel level, Random random,
                                                         float x, float z, float fallbackGroundTop,
                                                         RockMesh mesh, float scale,
                                                         BlockState material) {
        int surfaceY = level == null ? Integer.MIN_VALUE
                : findTerrainSurfaceY(level, (int) Math.floor(x), (int) Math.floor(z));
        float groundTop = surfaceY == Integer.MIN_VALUE
                ? fallbackGroundTop : surfaceY + 1.0F;
        float yaw = random.nextFloat() * 360.0F;
        // A tiny tilt catches the light on chipped sides without lifting the rock.
        float pitch = randomSignedFragmentTilt(random) * 0.025F;
        float roll = randomSignedFragmentTilt(random) * 0.025F;
        float y = groundTop + 0.015F
                - getLowestRotatedMeshY(mesh, pitch, roll) * scale;
        return new GroundFragment(x, y, z, scale, yaw, pitch, roll,
                random.nextFloat() * (float) (Math.PI * 2.0D),
                0.0F, 1.0F, material, mesh);
    }

    private static float getFragmentFootprintRadius(RockMesh mesh, float scale) {
        float radius = 0.0F;
        for (float[] vertex : mesh.vertices) {
            float horizontal = (float) Math.sqrt(
                    vertex[0] * vertex[0] + vertex[2] * vertex[2]);
            radius = Math.max(radius, horizontal);
        }
        return radius * scale;
    }

    private static void renderBFragmentBreakup(PoseStack poseStack,
                                               MultiBufferSource.BufferSource buffer,
                                               Camera camera, float partialTick) {
        float currentTick = elapsedTicks + partialTick;
        if (currentTick >= B_FRAGMENT_END_TICK || B_FRAGMENT_PIECES.isEmpty()) return;

        View view = new View(camera);
        // B deliberately renders only grounded stone fragments. There is no crack pass.
        List<GroundFragment> visible = new ArrayList<>(512);
        for (BFragmentPiece piece : B_FRAGMENT_PIECES) {
            if (currentTick >= piece.spawnTick
                    && currentTick < piece.spawnTick + piece.lifetimeTicks) {
                visible.add(piece.fragment);
            }
        }
        if (!visible.isEmpty()) {
            renderGroundFragments(visible, poseStack, buffer, view, currentTick, 1.0F, 1.0F);
        }
    }

    private static void createGroundFragments(ClientLevel level, LocalPlayer player) {
        GROUND_FRAGMENTS.clear();
        MEDIUM_FRAGMENTS.clear();
        SMALL_FRAGMENTS.clear();
        if (level == null || player == null) return;

        long seed = ((long) Math.floor(centerX) * 0x9E3779B97F4A7C15L)
                ^ ((long) Math.floor(centerZ) * 0xC2B2AE3D27D4EB4FL)
                ^ 0x4B435F3344465247L;
        Random random = new Random(seed);

        // Selected exposed top-surface columns seed individual large 3D boulders.
        // The cascade is deterministic and never modifies world blocks.
        createSurfaceBlockFragments(level, random);
        createFragmentCascade(level, random);
    }

    /**
     * Sample exposed ground columns in every direction around the player, then
     * distribute up to 60 massive, chunky 3D rocks across the scene.
     */
    private static void createSurfaceBlockFragments(ClientLevel level, Random random) {
        int centerBlockX = (int) Math.floor(centerX);
        int centerBlockZ = (int) Math.floor(centerZ);
        int radiusSquared = FRAGMENT_RADIUS * FRAGMENT_RADIUS;
        BlockPos.MutableBlockPos blockPos = new BlockPos.MutableBlockPos();
        List<BlockSnapshot> candidates = new ArrayList<>(FRAGMENT_RADIUS * FRAGMENT_RADIUS * 3);

        for (int x = centerBlockX - FRAGMENT_RADIUS; x <= centerBlockX + FRAGMENT_RADIUS; x++) {
            int dx = x - centerBlockX;
            for (int z = centerBlockZ - FRAGMENT_RADIUS; z <= centerBlockZ + FRAGMENT_RADIUS; z++) {
                int dz = z - centerBlockZ;
                int distanceSquared = dx * dx + dz * dz;
                // Include every direction and the ground directly beneath the player.
                if (distanceSquared > radiusSquared) continue;

                int surfaceY = findTerrainSurfaceY(level, x, z);
                if (surfaceY == Integer.MIN_VALUE) continue;

                blockPos.set(x, surfaceY, z);
                BlockState state = level.getBlockState(blockPos);
                if (state.isAir()
                        || !state.getFluidState().isEmpty()
                        || state.getRenderShape() == RenderShape.INVISIBLE
                        || state.is(BlockTags.LEAVES)
                        || state.is(BlockTags.LOGS)
                        || !state.isSolidRender(level, blockPos)) {
                    continue;
                }

                BlockPos abovePos = blockPos.above();
                BlockState above = level.getBlockState(abovePos);
                if (!above.isAir() && above.isSolidRender(level, abovePos)) continue;

                candidates.add(new BlockSnapshot(x, surfaceY, z, Blocks.STONE.defaultBlockState()));
            }
        }

        java.util.Collections.shuffle(candidates, random);
        List<BlockSnapshot> selected = new ArrayList<>(MAX_GROUND_FRAGMENT_COUNT);

        // Reserve a small field of LARGE, broad, low-profile boulders around the player's feet.
        // Sorting by distance guarantees the column under the player is selected
        // first whenever it is a valid exposed surface block.
        List<BlockSnapshot> innerCandidates = new ArrayList<>();
        for (BlockSnapshot candidate : candidates) {
            int dx = candidate.x - centerBlockX;
            int dz = candidate.z - centerBlockZ;
            if (dx * dx + dz * dz <= 9) innerCandidates.add(candidate);
        }
        innerCandidates.sort((a, b) -> {
            int adx = a.x - centerBlockX;
            int adz = a.z - centerBlockZ;
            int bdx = b.x - centerBlockX;
            int bdz = b.z - centerBlockZ;
            return Integer.compare(adx * adx + adz * adz, bdx * bdx + bdz * bdz);
        });
        for (BlockSnapshot candidate : innerCandidates) {
            // A central boulder and a few separate surrounding masses, not a carpet
            // of overlapping pebbles.
            if (selected.size() >= 5) break;
            boolean tooClose = false;
            for (BlockSnapshot previous : selected) {
                double dx = candidate.x - previous.x;
                double dz = candidate.z - previous.z;
                if (dx * dx + dz * dz < 7.0D) {
                    tooClose = true;
                    break;
                }
            }
            if (!tooClose) selected.add(candidate);
        }

        double[] spacingPasses = {2.85D, 2.45D, 2.05D, 1.72D};
        for (double spacing : spacingPasses) {
            double spacingSquared = spacing * spacing;
            for (BlockSnapshot candidate : candidates) {
                if (selected.size() >= MAX_GROUND_FRAGMENT_COUNT) break;
                boolean tooClose = false;
                for (BlockSnapshot previous : selected) {
                    double dx = candidate.x - previous.x;
                    double dz = candidate.z - previous.z;
                    if (dx * dx + dz * dz < spacingSquared) {
                        tooClose = true;
                        break;
                    }
                }
                if (!tooClose) selected.add(candidate);
            }
            if (selected.size() >= MAX_GROUND_FRAGMENT_COUNT) break;
        }

        for (BlockSnapshot source : selected) {
            float worldX = source.x + 0.5F + (random.nextFloat() - 0.5F) * 0.30F;
            float worldZ = source.z + 0.5F + (random.nextFloat() - 0.5F) * 0.30F;
            int dx = source.x - (int) Math.floor(centerX);
            int dz = source.z - (int) Math.floor(centerZ);
            boolean underfoot = dx * dx + dz * dz <= 9;

            // Under the player, use full-size, wide 3D boulders with a squat profile.
            // They are thick enough to read as rocks, but their height stays below the view.
            float scale = underfoot
                    ? 1.65F + random.nextFloat() * 0.22F
                    : 1.65F + random.nextFloat() * 0.55F;
            RockMesh mesh = createRockMesh(new Random(random.nextLong()), underfoot ? 3 : 0);

            // Compute the floor contact after the actual small pitch/roll is known.
            float yaw = random.nextFloat() * 360.0F;
            float pitch = randomSignedFragmentTilt(random) * (underfoot ? 0.003F : 0.012F);
            float roll = randomSignedFragmentTilt(random) * (underfoot ? 0.003F : 0.012F);
            float worldY = source.y + 1.06F
                    - getLowestRotatedMeshY(mesh, pitch, roll) * scale;

            GROUND_FRAGMENTS.add(new GroundFragment(
                    worldX, worldY, worldZ,
                    scale, yaw, pitch, roll,
                    random.nextFloat() * (float) (Math.PI * 2.0D),
                    0.0F,
                    1.12F, source.state, mesh));
        }
    }

    /**
     * Each large boulder creates about two or three distinct medium chunks.
     * Most medium chunks then break into smaller angular fragments:
     * all three tiers together are capped at 300 meshes.
     */
    private static void createFragmentCascade(ClientLevel level, Random random) {
        MEDIUM_FRAGMENTS.clear();
        SMALL_FRAGMENTS.clear();

        int largeCount = GROUND_FRAGMENTS.size();
        int mediumCount = Math.min(MAX_MEDIUM_FRAGMENT_COUNT, largeCount * 3);
        for (int i = 0; i < mediumCount; i++) {
            int parentIndex = Math.min(largeCount - 1,
                    (int) ((long) i * largeCount / mediumCount));
            GroundFragment parent = GROUND_FRAGMENTS.get(parentIndex);
            float angle = random.nextFloat() * (float) (Math.PI * 2.0D)
                    + ((i & 1) == 0 ? 0.0F : (float) Math.PI);
            float startR = parent.scale * (0.012F + random.nextFloat() * 0.025F);
            float endR = parent.scale * (0.46F + random.nextFloat() * 0.18F);
            float sx = parent.x + (float) Math.cos(angle) * startR;
            float sz = parent.z + (float) Math.sin(angle) * startR;
            float ex = parent.x + (float) Math.cos(angle) * endR;
            float ez = parent.z + (float) Math.sin(angle) * endR;
            float scale = parent.scale * (0.42F + random.nextFloat() * 0.10F);
            RockMesh mesh = createRockMesh(new Random(random.nextLong()), 1);
            boolean underfoot = squaredHorizontalDistance(parent.x, parent.z, centerX, centerZ) <= 9.0D;
            float lift = underfoot ? 0.0F : 0.035F + random.nextFloat() * 0.085F;
            float tilt = underfoot ? 0.24F : 0.60F;
            float yaw = random.nextFloat() * 360.0F;
            float pitch = randomSignedFragmentTilt(random) * tilt;
            float roll = randomSignedFragmentTilt(random) * tilt;
            float parentGroundY = parent.y
                    + getLowestRotatedMeshY(parent.mesh, parent.pitch, parent.roll) * parent.scale
                    - 0.06F;
            float sy = getGroundedFragmentCenterY(level, sx, sz, mesh, scale, pitch, roll, parentGroundY);
            float ey = getGroundedFragmentCenterY(level, ex, ez, mesh, scale, pitch, roll, parentGroundY);
            MEDIUM_FRAGMENTS.add(new FragmentShard(sx, sy, sz, ex, ey, ez, scale,
                    yaw, pitch, roll, lift, parent.material, mesh));
        }

        int smallCount = Math.min(MAX_SMALL_FRAGMENT_COUNT, MEDIUM_FRAGMENTS.size() * 3 / 5);
        for (int i = 0; i < smallCount; i++) {
            int parentIndex = Math.min(MEDIUM_FRAGMENTS.size() - 1,
                    (int) ((long) i * MEDIUM_FRAGMENTS.size() / smallCount));
            FragmentShard parent = MEDIUM_FRAGMENTS.get(parentIndex);
            float angle = random.nextFloat() * (float) (Math.PI * 2.0D);
            float startR = parent.scale * (0.015F + random.nextFloat() * 0.025F);
            float endR = parent.scale * (0.70F + random.nextFloat() * 0.25F);
            float sx = parent.endX + (float) Math.cos(angle) * startR;
            float sz = parent.endZ + (float) Math.sin(angle) * startR;
            float ex = parent.endX + (float) Math.cos(angle) * endR;
            float ez = parent.endZ + (float) Math.sin(angle) * endR;
            float scale = parent.scale * (0.30F + random.nextFloat() * 0.10F);
            RockMesh mesh = createRockMesh(new Random(random.nextLong()), 2);
            boolean underfoot = squaredHorizontalDistance(parent.endX, parent.endZ, centerX, centerZ) <= 9.0D;
            float lift = underfoot ? 0.0F : 0.012F + random.nextFloat() * 0.045F;
            float tilt = underfoot ? 0.34F : 0.90F;
            float yaw = random.nextFloat() * 360.0F;
            float pitch = randomSignedFragmentTilt(random) * tilt;
            float roll = randomSignedFragmentTilt(random) * tilt;
            float parentGroundY = parent.endY
                    + getLowestRotatedMeshY(parent.mesh, parent.pitch, parent.roll) * parent.scale
                    - 0.06F;
            float sy = getGroundedFragmentCenterY(level, sx, sz, mesh, scale, pitch, roll, parentGroundY);
            float ey = getGroundedFragmentCenterY(level, ex, ez, mesh, scale, pitch, roll, parentGroundY);
            SMALL_FRAGMENTS.add(new FragmentShard(sx, sy, sz, ex, ey, ez, scale,
                    yaw, pitch, roll, lift, parent.material, mesh));
        }
    }

    private static float getLowestMeshY(RockMesh mesh) {
        float lowest = Float.POSITIVE_INFINITY;
        for (float[] vertex : mesh.vertices) lowest = Math.min(lowest, vertex[1]);
        return lowest;
    }

    private static float getHighestMeshY(RockMesh mesh) {
        float highest = Float.NEGATIVE_INFINITY;
        for (float[] vertex : mesh.vertices) highest = Math.max(highest, vertex[1]);
        return highest;
    }

    private static float getLowestRotatedMeshY(RockMesh mesh, float pitchDegrees, float rollDegrees) {
        double pitch = Math.toRadians(pitchDegrees);
        double roll = Math.toRadians(rollDegrees);
        double cosPitch = Math.cos(pitch);
        double sinPitch = Math.sin(pitch);
        double cosRoll = Math.cos(roll);
        double sinRoll = Math.sin(roll);
        float lowest = Float.POSITIVE_INFINITY;
        for (float[] vertex : mesh.vertices) {
            double afterRollY = vertex[0] * sinRoll + vertex[1] * cosRoll;
            double rotatedY = afterRollY * cosPitch - vertex[2] * sinPitch;
            lowest = Math.min(lowest, (float) rotatedY);
        }
        return lowest;
    }

    private static float getGroundedFragmentCenterY(ClientLevel level, float x, float z,
                                                     RockMesh mesh, float scale,
                                                     float pitch, float roll,
                                                     float fallbackGroundY) {
        int surfaceY = findTerrainSurfaceY(level, (int) Math.floor(x), (int) Math.floor(z));
        float groundTopY = surfaceY == Integer.MIN_VALUE ? fallbackGroundY : surfaceY + 1.0F;
        return groundTopY + 0.06F
                - getLowestRotatedMeshY(mesh, pitch, roll) * scale;
    }

    private static double squaredHorizontalDistance(double x1, double z1, double x2, double z2) {
        double dx = x1 - x2;
        double dz = z1 - z2;
        return dx * dx + dz * dz;
    }

    private static float randomSignedFragmentTilt(Random random) {
        float magnitude = random.nextFloat() < 0.76F
                ? 9.0F + random.nextFloat() * 18.0F
                : 27.0F + random.nextFloat() * 12.0F;
        return random.nextBoolean() ? magnitude : -magnitude;
    }

    /** Use the real solid block at each anchor for the fragment's atlas material. */
    private static BlockState sampleFragmentMaterial(ClientLevel level, int x, int groundY, int z) {
        for (int y = groundY - 1; y >= Math.max(level.getMinBuildHeight(), groundY - 5); y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()
                    || !state.getFluidState().isEmpty()
                    || state.getRenderShape() == RenderShape.INVISIBLE
                    || state.is(BlockTags.LEAVES)
                    || state.is(BlockTags.LOGS)
                    || !state.isSolidRender(level, pos)) {
                continue;
            }
            return state;
        }
        return Blocks.STONE.defaultBlockState();
    }

    private static void renderGroundFragments(PoseStack poseStack, MultiBufferSource.BufferSource buffer,
                                              View camera, float time, float alpha) {
        renderGroundFragments(GROUND_FRAGMENTS, poseStack, buffer, camera, time, alpha, 1.0F);
    }

    private static void renderGroundFragments(List<GroundFragment> fragments, PoseStack poseStack,
                                              MultiBufferSource.BufferSource buffer,
                                              View camera, float time, float alpha,
                                              float scaleMultiplier) {
        Minecraft minecraft = Minecraft.getInstance();
        int alphaByte = (int) (Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);
        if (alphaByte <= 0) return;

        VertexConsumer consumer = buffer.getBuffer(FRAGMENT_RENDER_TYPE);
        float maxDistanceSquared = (FRAGMENT_RADIUS + 3.0F) * (FRAGMENT_RADIUS + 3.0F);
        Map<BlockState, TextureAtlasSprite> spriteCache = new HashMap<>(16);

        for (GroundFragment fragment : fragments) {
            double dx = fragment.x - camera.x;
            double dz = fragment.z - camera.z;
            if (dx * dx + dz * dz > maxDistanceSquared) continue;
            // Keep fragments away from the immediate camera area, but allow
            // them across the entire forward view as well as around the sides.
            if (isInsideCameraClearZone(fragment, camera)) continue;
            if (!isInView(fragment.x, fragment.y, fragment.z, camera)) continue;

            TextureAtlasSprite sprite = spriteCache.get(fragment.material);
            if (sprite == null) {
                sprite = minecraft.getBlockRenderer()
                        .getBlockModelShaper()
                        .getBlockModel(fragment.material)
                        .getParticleIcon();
                if (sprite == null) {
                    sprite = minecraft.getBlockRenderer()
                            .getBlockModelShaper()
                            .getBlockModel(Blocks.STONE.defaultBlockState())
                            .getParticleIcon();
                }
                if (sprite != null) spriteCache.put(fragment.material, sprite);
            }
            if (sprite == null) continue;

            float hover = (float) Math.sin(time * 0.052F + fragment.hoverPhase)
                    * fragment.hoverAmplitude;
            poseStack.pushPose();
            try {
                poseStack.translate(
                        fragment.x - camera.x,
                        fragment.y + hover - camera.y,
                        fragment.z - camera.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(fragment.yaw));
                poseStack.mulPose(Axis.XP.rotationDegrees(fragment.pitch));
                poseStack.mulPose(Axis.ZP.rotationDegrees(fragment.roll));
                float renderedScale = fragment.scale * scaleMultiplier;
                poseStack.scale(renderedScale, renderedScale, renderedScale);

                Matrix4f matrix = poseStack.last().pose();
                org.joml.Matrix3f normalMatrix = poseStack.last().normal();
                float meshCenterX = 0.0F;
                float meshCenterY = 0.0F;
                float meshCenterZ = 0.0F;
                for (float[] vertex : fragment.mesh.vertices) {
                    meshCenterX += vertex[0];
                    meshCenterY += vertex[1];
                    meshCenterZ += vertex[2];
                }
                meshCenterX /= fragment.mesh.vertices.length;
                meshCenterY /= fragment.mesh.vertices.length;
                meshCenterZ /= fragment.mesh.vertices.length;

                for (int faceIndex = 0; faceIndex < fragment.mesh.faces.length; faceIndex++) {
                    int[] face = fragment.mesh.faces[faceIndex];
                    float[] a = fragment.mesh.vertices[face[0]];
                    float[] b = fragment.mesh.vertices[face[1]];
                    float[] c = fragment.mesh.vertices[face[2]];

                    float ux = b[0] - a[0];
                    float uy = b[1] - a[1];
                    float uz = b[2] - a[2];
                    float vx = c[0] - a[0];
                    float vy = c[1] - a[1];
                    float vz = c[2] - a[2];
                    float nx = uy * vz - uz * vy;
                    float ny = uz * vx - ux * vz;
                    float nz = ux * vy - uy * vx;
                    float normalLength = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (normalLength < 1.0E-5F) continue;
                    nx /= normalLength;
                    ny /= normalLength;
                    nz /= normalLength;

                    float faceCenterX = (a[0] + b[0] + c[0]) / 3.0F - meshCenterX;
                    float faceCenterY = (a[1] + b[1] + c[1]) / 3.0F - meshCenterY;
                    float faceCenterZ = (a[2] + b[2] + c[2]) / 3.0F - meshCenterZ;
                    if (nx * faceCenterX + ny * faceCenterY + nz * faceCenterZ < 0.0F) {
                        float[] swap = b;
                        b = c;
                        c = swap;
                        nx = -nx;
                        ny = -ny;
                        nz = -nz;
                    }

                    float diffuse = Math.max(0.0F, nx * -0.38F + ny * 0.84F + nz * 0.38F);
                    float shade = 0.22F + diffuse * 0.78F;
                    float variation = 0.76F
                            + ((face[0] * 17 + face[1] * 11 + face[2] * 7) & 15) * 0.018F;
                    int color = (int) (238.0F * Math.min(1.0F, shade * variation));

                    emitGroundFragmentTriangle(consumer, matrix, normalMatrix, sprite,
                            a, b, c, color, alphaByte, nx, ny, nz);
                }

                for (RockCrack crack : fragment.mesh.cracks) {
                    emitRockCrack(consumer, matrix, normalMatrix, sprite, crack, alphaByte);
                }
            } finally {
                poseStack.popPose();
            }
        }

        // emitRockTriangle writes degenerate quads as required by entityTranslucent.
        buffer.endBatch(FRAGMENT_RENDER_TYPE);
    }

    private static void renderFragmentShards(List<FragmentShard> fragments, PoseStack poseStack,
                                             MultiBufferSource.BufferSource buffer, View camera,
                                             float time, float progress, float alpha,
                                             float scaleMultiplier) {
        // A short, smooth lateral separation reads as fracturing instead of teleporting.
        float eased = 1.0F - (float) Math.pow(1.0F - progress, 3.0D);
        List<GroundFragment> renderList = new ArrayList<>(fragments.size());
        for (FragmentShard shard : fragments) {
            float x = shard.startX + (shard.endX - shard.startX) * eased;
            float y = shard.startY + (shard.endY - shard.startY) * eased
                    + (float) Math.sin(progress * Math.PI) * shard.lift;
            float z = shard.startZ + (shard.endZ - shard.startZ) * eased;
            float spin = eased * (shard.lift == 0.0F ? 5.0F : (shard.scale > 0.65F ? 14.0F : 18.0F));
            renderList.add(new GroundFragment(x, y, z, shard.scale * scaleMultiplier,
                    shard.yaw + spin, shard.pitch + spin * 0.32F, shard.roll - spin * 0.24F,
                    (float) (Math.PI * 2.0D) * (shard.scale + 0.5F), 0.0F,
                    shard.scale * 1.25F, shard.material, shard.mesh));
        }
        renderGroundFragments(renderList, poseStack, buffer, camera, time, alpha, 1.0F);
    }

    /**
     * Stable per-block ordering makes the captured terrain break apart in a
     * spatially distributed dissolve rather than vanishing as one solid slab.
     */
    private static float getDissolveOrder(BlockRecord record) {
        int hash = record.x * 73_428_767 ^ record.y * 912_931 ^ record.z * 438_289;
        hash = (hash ^ (hash >>> 16)) * 0x45d9f3b;
        hash = (hash ^ (hash >>> 16)) * 0x45d9f3b;
        hash ^= hash >>> 16;
        return (hash & 0x7fffffff) / (float) Integer.MAX_VALUE;
    }

    private static void renderCapturedScene(PoseStack poseStack, MultiBufferSource buffer,
                                            View camera, float dissolveProgress) {
        Minecraft minecraft = Minecraft.getInstance();
        BlockRenderDispatcher dispatcher = minecraft.getBlockRenderer();

        for (BlockRecord record : BLOCKS) {
            if (!isInView(record.x + 0.5D, record.y + 0.5D, record.z + 0.5D, camera)) continue;
            if (dissolveProgress > 0.0F && getDissolveOrder(record) <= dissolveProgress) continue;

            poseStack.pushPose();
            try {
                poseStack.translate(
                        record.x - camera.x,
                        record.y - camera.y,
                        record.z - camera.z
                );
                dispatcher.renderSingleBlock(
                        record.state,
                        poseStack,
                        buffer,
                        record.packedLight,
                        OverlayTexture.NO_OVERLAY
                );
            } finally {
                poseStack.popPose();
            }
        }
    }

    /**
     * Creates one irregular, impact-centered fracture graph in world coordinates.
     * Main fractures radiate from the impact point; secondary and tertiary branches
     * split from existing fractures, like cracks propagating through broken ice.
     */
    private static void createWorldCrackNetwork() {
        WORLD_CRACK_SEGMENTS.clear();
        if (GROUND_ANCHORS.isEmpty()) return;

        long seed = ((long) Math.floor(centerX) * 0x9E3779B97F4A7C15L)
                ^ ((long) Math.floor(centerZ) * 0xC2B2AE3D27D4EB4FL)
                ^ 0x4B435F4943454352L;
        Random random = new Random(mixCrackSeed(seed));
        CrackPoint impact = new CrackPoint(
                (float) centerX + (random.nextFloat() - 0.5F) * 0.22F,
                (float) centerZ + (random.nextFloat() - 0.5F) * 0.22F
        );

        int primaryCount = effectStartedFromB ? 7 + random.nextInt(3) : 8 + random.nextInt(2);
        List<List<CrackPoint>> primaryPaths = new ArrayList<>(primaryCount);
        List<Float> primaryWidths = new ArrayList<>(primaryCount);
        List<Float> primaryLips = new ArrayList<>(primaryCount);

        // The first fractures form an uneven radial skeleton, not a block-by-block web.
        float angularOffset = random.nextFloat() * (float) (Math.PI * 2.0D);
        for (int i = 0; i < primaryCount; i++) {
            float angle = angularOffset
                    + (float) (Math.PI * 2.0D * i / primaryCount)
                    + (random.nextFloat() - 0.5F) * 0.24F;
            float length = effectStartedFromB
                    ? 6.5F + random.nextFloat() * 3.0F
                    : 20.0F + random.nextFloat() * 9.0F;
            float halfWidth = 0.052F + random.nextFloat() * 0.022F;
            float lipHeight = 0.034F + random.nextFloat() * 0.024F;
            List<CrackPoint> path = createWorldCrackBranch(
                    impact, angle, length, 0.24F, random);
            if (path.size() < 2) continue;

            primaryPaths.add(path);
            primaryWidths.add(halfWidth);
            primaryLips.add(lipHeight);
            addWorldCrackPath(path, halfWidth, lipHeight, random);
        }

        // Branches split from different points along each main fracture. Their
        // angles, lengths and jaggedness vary, so the result never repeats as tiles.
        for (int pathIndex = 0; pathIndex < primaryPaths.size(); pathIndex++) {
            List<CrackPoint> parent = primaryPaths.get(pathIndex);
            if (parent.size() < 5) continue;

            List<Integer> candidates = new ArrayList<>();
            for (int i = 2; i < parent.size() - 1; i++) {
                CrackPoint point = parent.get(i);
                double dx = point.x - centerX;
                double dz = point.z - centerZ;
                if (Math.sqrt(dx * dx + dz * dz)
                        < (effectStartedFromB ? B_FRAGMENT_RADIUS - 1.6D : RADIUS - 5.0D)) {
                    candidates.add(i);
                }
            }
            for (int i = candidates.size() - 1; i > 0; i--) {
                int swap = random.nextInt(i + 1);
                int value = candidates.get(i);
                candidates.set(i, candidates.get(swap));
                candidates.set(swap, value);
            }

            int branchCount = Math.min(3 + random.nextInt(3), candidates.size());
            for (int branchIndex = 0; branchIndex < branchCount; branchIndex++) {
                int pivotIndex = candidates.get(branchIndex);
                CrackPoint previous = parent.get(pivotIndex - 1);
                CrackPoint pivot = parent.get(pivotIndex);
                float tangent = (float) Math.atan2(
                        pivot.z - previous.z, pivot.x - previous.x);
                float side = random.nextBoolean() ? 1.0F : -1.0F;
                float branchAngle = tangent
                        + side * (0.48F + random.nextFloat() * 0.92F);
                float branchLength = effectStartedFromB
                        ? 2.0F + random.nextFloat() * 3.8F
                        : 4.2F + random.nextFloat() * 7.6F;
                float branchWidth = primaryWidths.get(pathIndex)
                        * (0.62F + random.nextFloat() * 0.18F);
                float branchLip = primaryLips.get(pathIndex)
                        * (0.66F + random.nextFloat() * 0.25F);
                List<CrackPoint> branch = createWorldCrackBranch(
                        pivot, branchAngle, branchLength, 0.46F, random);
                if (branch.size() < 2) continue;
                addWorldCrackPath(branch, branchWidth, branchLip, random);

                // A smaller number of fine forks create natural, uneven fracture edges.
                if (branch.size() >= 4 && random.nextFloat() < 0.34F) {
                    int forkIndex = 1 + random.nextInt(branch.size() - 2);
                    CrackPoint forkPrevious = branch.get(forkIndex - 1);
                    CrackPoint fork = branch.get(forkIndex);
                    float forkTangent = (float) Math.atan2(
                            fork.z - forkPrevious.z, fork.x - forkPrevious.x);
                    float forkSide = random.nextBoolean() ? 1.0F : -1.0F;
                    float forkAngle = forkTangent
                            + forkSide * (0.58F + random.nextFloat() * 0.86F);
                    List<CrackPoint> fineFork = createWorldCrackBranch(
                            fork, forkAngle,
                            effectStartedFromB
                                    ? 1.2F + random.nextFloat() * 2.1F
                                    : 2.4F + random.nextFloat() * 3.8F,
                            0.56F, random);
                    addWorldCrackPath(fineFork,
                            branchWidth * (0.48F + random.nextFloat() * 0.16F),
                            branchLip * (0.66F + random.nextFloat() * 0.18F),
                            random);
                }
            }
        }
    }

    /**
     * Extends one jagged fracture in short, irregular steps. The small direction
     * changes create sharp bends while the overall direction remains coherent.
     */
    private static List<CrackPoint> createWorldCrackBranch(CrackPoint start,
                                                            float initialAngle,
                                                            float maxLength,
                                                            float angularChaos,
                                                            Random random) {
        List<CrackPoint> points = new ArrayList<>(12);
        points.add(start);
        float x = start.x;
        float z = start.z;
        float angle = initialAngle;
        float traveled = 0.0F;

        for (int guard = 0; guard < 40 && traveled < maxLength; guard++) {
            angle += (random.nextFloat() - 0.5F) * angularChaos;
            float step = Math.min(maxLength - traveled,
                    1.05F + random.nextFloat() * 1.35F);
            float lateral = (random.nextFloat() - 0.5F) * 0.34F;
            float nextX = x + (float) Math.cos(angle) * step
                    - (float) Math.sin(angle) * lateral;
            float nextZ = z + (float) Math.sin(angle) * step
                    + (float) Math.cos(angle) * lateral;

            double radialX = nextX - centerX;
            double radialZ = nextZ - centerZ;
            double radialLength = Math.sqrt(radialX * radialX + radialZ * radialZ);
            double maxRadius = (effectStartedFromB ? B_FRAGMENT_RADIUS : RADIUS) - 0.45D;
            if (radialLength > maxRadius) {
                double scale = maxRadius / radialLength;
                nextX = (float) (centerX + radialX * scale);
                nextZ = (float) (centerZ + radialZ * scale);
            }

            float actualX = nextX - x;
            float actualZ = nextZ - z;
            float actualLength = (float) Math.sqrt(
                    actualX * actualX + actualZ * actualZ);
            if (actualLength < 0.18F) break;

            points.add(new CrackPoint(nextX, nextZ));
            traveled += step;
            x = nextX;
            z = nextZ;
            if (radialLength >= maxRadius - 0.02D) break;
        }
        return points;
    }

    private static void addWorldCrackPath(List<CrackPoint> points,
                                          float halfWidth,
                                          float lipHeight,
                                          Random random) {
        for (int i = 0; i < points.size() - 1; i++) {
            CrackPoint start = points.get(i);
            CrackPoint end = points.get(i + 1);
            float dx = end.x - start.x;
            float dz = end.z - start.z;
            if (dx * dx + dz * dz < 0.012F) continue;
            WORLD_CRACK_SEGMENTS.add(new WorldCrackSegment(
                    start.x, start.z, end.x, end.z,
                    halfWidth * (0.84F + random.nextFloat() * 0.32F),
                    lipHeight * (0.78F + random.nextFloat() * 0.40F),
                    random.nextLong()
            ));
        }
    }

    /**
     * Builds only the pieces of the shared fracture graph that cross each captured
     * surface block. Blocks untouched by a fracture remain intact and unmarked.
     */
    private static void buildGroundCracksBatch(int maxBlocks) {
        if (capturedLevel == null || GROUND_ANCHORS.isEmpty()
                || WORLD_CRACK_SEGMENTS.isEmpty()) {
            groundCrackBuildIndex = GROUND_ANCHORS.size();
            return;
        }

        int endIndex = Math.min(GROUND_ANCHORS.size(), groundCrackBuildIndex + maxBlocks);
        BlockRenderDispatcher dispatcher = Minecraft.getInstance().getBlockRenderer();
        for (int recordIndex = groundCrackBuildIndex; recordIndex < endIndex; recordIndex++) {
            BlockRecord record = GROUND_ANCHORS.get(recordIndex);
            long seed = crackBlockSeed(record);
            CrackMeshBuilder builder = new CrackMeshBuilder();

            for (WorldCrackSegment segment : WORLD_CRACK_SEGMENTS) {
                if (Math.max(segment.startX, segment.endX) < record.x
                        || Math.min(segment.startX, segment.endX) > record.x + 1.0F
                        || Math.max(segment.startZ, segment.endZ) < record.z
                        || Math.min(segment.startZ, segment.endZ) > record.z + 1.0F) {
                    continue;
                }

                CrackPath clipped = clipWorldCrackSegment(segment, record);
                if (clipped == null) continue;
                Random segmentRandom = new Random(seed ^ segment.seed);
                addCrackPath(builder, record, clipped, segmentRandom);
            }

            if (builder.quadCount == 0) continue;

            BakedModel model = dispatcher.getBlockModelShaper().getBlockModel(record.state);
            List<BakedQuad> topQuads = model.getQuads(
                    record.state, Direction.UP, RandomSource.create(seed));
            TextureAtlasSprite sprite = topQuads.isEmpty()
                    ? model.getParticleIcon()
                    : topQuads.get(new Random(seed ^ 0xA0761D6478BD642FL)
                            .nextInt(topQuads.size())).getSprite();
            if (sprite == null) continue;
            GROUND_CRACKS.add(builder.build(record, sprite));
        }
        groundCrackBuildIndex = endIndex;
    }

    /** Liang-Barsky clipping keeps each global fracture continuous across block edges. */
    private static CrackPath clipWorldCrackSegment(WorldCrackSegment segment,
                                                    BlockRecord record) {
        double dx = segment.endX - segment.startX;
        double dz = segment.endZ - segment.startZ;
        double[] interval = {0.0D, 1.0D};
        if (!clipCrackBoundary(-dx, segment.startX - record.x, interval)
                || !clipCrackBoundary(dx, record.x + 1.0D - segment.startX, interval)
                || !clipCrackBoundary(-dz, segment.startZ - record.z, interval)
                || !clipCrackBoundary(dz, record.z + 1.0D - segment.startZ, interval)) {
            return null;
        }

        double tStart = interval[0];
        double tEnd = interval[1];
        double segmentLength = Math.sqrt(dx * dx + dz * dz);
        if ((tEnd - tStart) * segmentLength < 0.035D) return null;

        float startX = (float) Math.max(0.0D, Math.min(1.0D,
                segment.startX + dx * tStart - record.x));
        float startZ = (float) Math.max(0.0D, Math.min(1.0D,
                segment.startZ + dz * tStart - record.z));
        float endX = (float) Math.max(0.0D, Math.min(1.0D,
                segment.startX + dx * tEnd - record.x));
        float endZ = (float) Math.max(0.0D, Math.min(1.0D,
                segment.startZ + dz * tEnd - record.z));

        List<CrackPoint> clippedPoints = new ArrayList<>(2);
        clippedPoints.add(new CrackPoint(startX, startZ));
        clippedPoints.add(new CrackPoint(endX, endZ));
        return new CrackPath(clippedPoints, segment.halfWidth, segment.lipHeight);
    }

    private static boolean clipCrackBoundary(double p, double q, double[] interval) {
        if (Math.abs(p) < 1.0E-10D) return q >= 0.0D;
        double ratio = q / p;
        if (p < 0.0D) {
            if (ratio > interval[1]) return false;
            if (ratio > interval[0]) interval[0] = ratio;
        } else {
            if (ratio < interval[0]) return false;
            if (ratio < interval[1]) interval[1] = ratio;
        }
        return true;
    }

    private static long crackBlockSeed(BlockRecord record) {
        long value = ((long) record.x * 0x9E3779B97F4A7C15L)
                ^ ((long) record.y * 0xC2B2AE3D27D4EB4FL)
                ^ ((long) record.z * 0x165667B19E3779F9L)
                ^ 0x4B435F4652414354L;
        return mixCrackSeed(value);
    }

    private static long mixCrackSeed(long value) {
        value = (value ^ (value >>> 30)) * 0xBF58476D1CE4E5B9L;
        value = (value ^ (value >>> 27)) * 0x94D049BB133111EBL;
        return value ^ (value >>> 31);
    }

    /**
     * A port is deterministic for the shared world-space edge, so the endpoint
     * on one block is exactly the endpoint on its neighbor.
     */
    private static void addCrackEdgePorts(List<CrackPoint> ports, BlockRecord record, int edge) {
        int boundaryX;
        int boundaryZ;
        boolean verticalEdge;
        switch (edge) {
            case 0 -> {
                boundaryX = record.x;
                boundaryZ = record.z;
                verticalEdge = true;
            }
            case 1 -> {
                boundaryX = record.x + 1;
                boundaryZ = record.z;
                verticalEdge = true;
            }
            case 2 -> {
                boundaryX = record.x;
                boundaryZ = record.z;
                verticalEdge = false;
            }
            default -> {
                boundaryX = record.x;
                boundaryZ = record.z + 1;
                verticalEdge = false;
            }
        }

        long edgeKey = ((long) boundaryX * 0x9E3779B97F4A7C15L)
                ^ ((long) boundaryZ * 0xC2B2AE3D27D4EB4FL)
                ^ (verticalEdge ? 0x165667B19E3779F9L : 0x85EBCA77C2B2AE63L);
        Random edgeRandom = new Random(mixCrackSeed(edgeKey));
        int count = edgeRandom.nextFloat() < 0.74F ? 1 : 0;
        if (edgeRandom.nextFloat() < 0.10F) count++;
        if (count == 2) {
            float first = 0.16F + edgeRandom.nextFloat() * 0.68F;
            float second = 0.16F + edgeRandom.nextFloat() * 0.68F;
            if (Math.abs(first - second) < 0.18F) {
                second = first < 0.58F ? first + 0.22F : first - 0.22F;
            }
            addCrackPort(ports, edge, Math.min(first, second));
            addCrackPort(ports, edge, Math.max(first, second));
        } else if (count == 1) {
            addCrackPort(ports, edge, 0.16F + edgeRandom.nextFloat() * 0.68F);
        }
    }

    private static void addCrackPort(List<CrackPoint> ports, int edge, float alongEdge) {
        switch (edge) {
            case 0 -> ports.add(new CrackPoint(0.0F, alongEdge));
            case 1 -> ports.add(new CrackPoint(1.0F, alongEdge));
            case 2 -> ports.add(new CrackPoint(alongEdge, 0.0F));
            default -> ports.add(new CrackPoint(alongEdge, 1.0F));
        }
    }

    private static CrackPoint randomBoundaryPoint(Random random) {
        float along = 0.12F + random.nextFloat() * 0.76F;
        return switch (random.nextInt(4)) {
            case 0 -> new CrackPoint(0.0F, along);
            case 1 -> new CrackPoint(1.0F, along);
            case 2 -> new CrackPoint(along, 0.0F);
            default -> new CrackPoint(along, 1.0F);
        };
    }

    private static CrackPath createWavyCrackPath(CrackPoint start, CrackPoint end,
                                                  Random random, float halfWidth,
                                                  float lipHeight) {
        List<CrackPoint> points = new ArrayList<>(6);
        points.add(start);
        float dx = end.x - start.x;
        float dz = end.z - start.z;
        float length = (float) Math.sqrt(dx * dx + dz * dz);
        if (length > 1.0E-4F) {
            float normalX = -dz / length;
            float normalZ = dx / length;
            int bends = 1 + random.nextInt(2);
            for (int i = 1; i <= bends; i++) {
                float t = i / (float) (bends + 1);
                float jitter = (random.nextFloat() - 0.5F) * 0.22F;
                float x = start.x + dx * t + normalX * jitter;
                float z = start.z + dz * t + normalZ * jitter;
                points.add(new CrackPoint(
                        Math.max(0.045F, Math.min(0.955F, x)),
                        Math.max(0.045F, Math.min(0.955F, z))
                ));
            }
        }
        points.add(end);
        return new CrackPath(points, halfWidth, lipHeight);
    }

    private static void addCrackPath(CrackMeshBuilder builder, BlockRecord record,
                                     CrackPath path, Random random) {
        for (int i = 0; i < path.points.size() - 1; i++) {
            CrackPoint start = path.points.get(i);
            CrackPoint end = path.points.get(i + 1);
            float dx = end.x - start.x;
            float dz = end.z - start.z;
            float length = (float) Math.sqrt(dx * dx + dz * dz);
            if (length < 0.025F) continue;

            float normalX = -dz / length;
            float normalZ = dx / length;
            float widthA = path.halfWidth * (0.84F + random.nextFloat() * 0.30F);
            float widthB = path.halfWidth * (0.84F + random.nextFloat() * 0.30F);
            float lipA = path.lipHeight * (0.74F + random.nextFloat() * 0.42F);
            float lipB = path.lipHeight * (0.74F + random.nextFloat() * 0.42F);

            // Shared boundary ports taper to a point, which joins the neighboring
            // block's matching crack without doubled, overlapping trench geometry.
            if (i == 0 && isCrackBoundaryPoint(start)) {
                widthA *= 0.16F;
                lipA *= 0.36F;
            }
            if (i == path.points.size() - 2 && isCrackBoundaryPoint(end)) {
                widthB *= 0.16F;
                lipB *= 0.36F;
            }

            float floorScale = 0.16F + random.nextFloat() * 0.08F;
            float floorA = widthA * floorScale;
            float floorB = widthB * floorScale;
            float floorYA = 1.0025F + random.nextFloat() * 0.0020F;
            float floorYB = 1.0025F + random.nextFloat() * 0.0020F;

            float[] outerLeftA = crackVertex(
                    start.x + normalX * widthA, 1.0F + lipA,
                    start.z + normalZ * widthA);
            float[] outerLeftB = crackVertex(
                    end.x + normalX * widthB, 1.0F + lipB,
                    end.z + normalZ * widthB);
            float[] floorLeftA = crackVertex(
                    start.x + normalX * floorA, floorYA,
                    start.z + normalZ * floorA);
            float[] floorLeftB = crackVertex(
                    end.x + normalX * floorB, floorYB,
                    end.z + normalZ * floorB);
            float[] floorRightA = crackVertex(
                    start.x - normalX * floorA, floorYA,
                    start.z - normalZ * floorA);
            float[] floorRightB = crackVertex(
                    end.x - normalX * floorB, floorYB,
                    end.z - normalZ * floorB);
            float[] outerRightA = crackVertex(
                    start.x - normalX * widthA, 1.0F + lipA,
                    start.z - normalZ * widthA);
            float[] outerRightB = crackVertex(
                    end.x - normalX * widthB, 1.0F + lipB,
                    end.z - normalZ * widthB);

            float revealLeft = crackQuadReveal(record, start, end, random);
            float revealFloor = Math.min(1.0F, revealLeft + random.nextFloat() * 0.025F);
            float revealRight = Math.min(1.0F, revealLeft + random.nextFloat() * 0.025F);
            int bevelColor = 104 + random.nextInt(45);
            int floorColor = 15 + random.nextInt(19);

            // The two sloped bevels and the dark recessed floor are separate 3D
            // quads. Their height difference creates a real trough-shaped mesh.
            builder.addQuad(outerLeftA, outerLeftB, floorLeftB, floorLeftA,
                    bevelColor, revealLeft);
            builder.addQuad(floorLeftA, floorLeftB, floorRightB, floorRightA,
                    floorColor, revealFloor);
            builder.addQuad(floorRightA, floorRightB, outerRightB, outerRightA,
                    bevelColor, revealRight);
        }
    }

    private static boolean isCrackBoundaryPoint(CrackPoint point) {
        return point.x <= 0.001F || point.x >= 0.999F
                || point.z <= 0.001F || point.z >= 0.999F;
    }

    private static float[] crackVertex(float x, float y, float z) {
        return new float[] {x, y, z};
    }

    private static float crackQuadReveal(BlockRecord record, CrackPoint start,
                                         CrackPoint end, Random random) {
        float x = record.x + (start.x + end.x) * 0.5F;
        float z = record.z + (start.z + end.z) * 0.5F;
        double dx = x - centerX;
        double dz = z - centerZ;
        if (effectStartedFromB) {
            return random.nextFloat();
        }
        float radial = (float) (Math.sqrt(dx * dx + dz * dz) / (double) RADIUS);
        float jitter = (random.nextFloat() - 0.5F) * 0.085F;
        return Math.max(0.0F, Math.min(1.0F, radial + jitter));
    }

    private static void renderGroundCracks(PoseStack poseStack,
                                           MultiBufferSource.BufferSource buffer,
                                           View camera, float partialTick,
                                           float dissolveProgress) {
        float crackStartTick = effectStartedFromB ? 0.0F : CRACK_START_TICK;
        float crackDuration = effectStartedFromB ? B_CRACK_GROW_TICKS : CRACK_GROW_TICKS;
        float growth = Math.max(0.0F, Math.min(1.0F,
                (elapsedTicks + partialTick - crackStartTick) / crackDuration));
        if (growth <= 0.0F && elapsedTicks < crackStartTick) return;

        VertexConsumer consumer = buffer.getBuffer(ROCK_RENDER_TYPE);
        for (GroundCrack crack : GROUND_CRACKS) {
            BlockRecord record = crack.record;
            if (!isInView(record.x + 0.5D, record.y + 1.0D, record.z + 0.5D, camera)) continue;
            if (dissolveProgress > 0.0F && getDissolveOrder(record) <= dissolveProgress) continue;

            poseStack.pushPose();
            try {
                poseStack.translate(
                        record.x - camera.x,
                        record.y - camera.y,
                        record.z - camera.z
                );
                Matrix4f matrix = poseStack.last().pose();
                org.joml.Matrix3f normalMatrix = poseStack.last().normal();

                for (int quad = 0; quad < crack.quadCount; quad++) {
                    if (crack.reveal[quad] > growth) continue;
                    emitCrackQuad(consumer, matrix, normalMatrix, crack.sprite,
                            crack.positions, crack.uvs, quad, crack.colors[quad]);
                }
            } finally {
                poseStack.popPose();
            }
        }
        buffer.endBatch(ROCK_RENDER_TYPE);
    }

    private static void emitCrackQuad(VertexConsumer consumer,
                                      Matrix4f matrix,
                                      org.joml.Matrix3f normalMatrix,
                                      TextureAtlasSprite sprite,
                                      float[] positions, float[] uvs,
                                      int quad, int color) {
        int p = quad * 12;
        int t = quad * 8;
        float ax = positions[p], ay = positions[p + 1], az = positions[p + 2];
        float bx = positions[p + 3], by = positions[p + 4], bz = positions[p + 5];
        float cx = positions[p + 6], cy = positions[p + 7], cz = positions[p + 8];

        float ux = bx - ax, uy = by - ay, uz = bz - az;
        float vx = cx - ax, vy = cy - ay, vz = cz - az;
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float length = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (length < 1.0E-5F) return;
        nx /= length;
        ny /= length;
        nz /= length;

        float diffuse = Math.max(0.0F, nx * -0.38F + ny * 0.84F + nz * 0.38F);
        int shaded = Math.max(0, Math.min(255,
                (int) (color * (0.34F + diffuse * 0.66F))));

        emitCrackVertex(consumer, matrix, normalMatrix, sprite,
                ax, ay, az, uvs[t], uvs[t + 1], shaded, nx, ny, nz);
        emitCrackVertex(consumer, matrix, normalMatrix, sprite,
                bx, by, bz, uvs[t + 2], uvs[t + 3], shaded, nx, ny, nz);
        emitCrackVertex(consumer, matrix, normalMatrix, sprite,
                cx, cy, cz, uvs[t + 4], uvs[t + 5], shaded, nx, ny, nz);
        emitCrackVertex(consumer, matrix, normalMatrix, sprite,
                positions[p + 9], positions[p + 10], positions[p + 11],
                uvs[t + 6], uvs[t + 7], shaded, nx, ny, nz);
    }

    private static void emitCrackVertex(VertexConsumer consumer,
                                        Matrix4f matrix,
                                        org.joml.Matrix3f normalMatrix,
                                        TextureAtlasSprite sprite,
                                        float x, float y, float z,
                                        float u, float v, int color,
                                        float nx, float ny, float nz) {
        consumer.vertex(matrix, x, y, z)
                .color(color, color, color, 255)
                .uv(sprite.getU(u), sprite.getV(v))
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(normalMatrix, nx, ny, nz)
                .endVertex();
    }

    /**
     * Twenty-two large wall plates/beams, twenty-six medium masonry chunks and
     * fifty-two small sharp chips. Existing size and motion profiles are unchanged.
     */
    /**
     * Medium debris forms the inner ring (5–7 blocks), large slabs sit
     * farther out (8.5–11.5 blocks), and small chips are sampled near
     * those chosen anchors as secondary fragments.
     */
    private static void createRocks() {
        ROCKS.clear();
        if (GROUND_ANCHORS.isEmpty()) return;

        Random random = new Random(
                (((long) Math.floor(centerX)) << 32)
                        ^ ((long) Math.floor(centerZ))
                        ^ 0x4B43524F434BL
        );
        List<BlockRecord> usedAnchors = new ArrayList<>(
                BIG_ROCK_COUNT + MEDIUM_ROCK_COUNT + SMALL_ROCK_COUNT
        );
        List<BlockRecord> primaryAnchors = new ArrayList<>(BIG_ROCK_COUNT + MEDIUM_ROCK_COUNT);

        // The medium ring is deliberately selected first so it owns the closest
        // ground positions around the player.
        for (int i = 0; i < MEDIUM_ROCK_COUNT; i++) {
            BlockRecord anchor = pickAnchorWithReuse(random, usedAnchors, 1.35D, 5.0D, 7.0D);
            if (anchor == null) break;
            usedAnchors.add(anchor);
            primaryAnchors.add(anchor);
            addRock(anchor, random,
                    1.20F + random.nextFloat() * 0.45F,
                    1.2F + random.nextFloat() * 1.0F,
                    ROCK_EMERGENCE_TICKS,
                    1);
        }

        // The large plates sit just beyond the medium ring.
        for (int i = 0; i < BIG_ROCK_COUNT; i++) {
            BlockRecord anchor = pickAnchorWithReuse(random, usedAnchors, 2.0D, 8.5D, 11.5D);
            if (anchor == null) break;
            usedAnchors.add(anchor);
            primaryAnchors.add(anchor);
            addRock(anchor, random,
                    2.70F + random.nextFloat() * 0.50F,
                    2.5F + random.nextFloat() * 1.5F,
                    ROCK_EMERGENCE_TICKS,
                    0);
        }

        // Fine fragments are not gathered into a separate inner pile. They are
        // picked from ground positions close to medium and large anchor clusters.
        List<BlockRecord> smallAnchors = new ArrayList<>(SMALL_ROCK_COUNT);
        for (int i = 0; i < SMALL_ROCK_COUNT; i++) {
            BlockRecord anchor = pickSecondaryAnchor(random, primaryAnchors, smallAnchors);
            if (anchor == null) break;
            smallAnchors.add(anchor);
            addRock(anchor, random,
                    0.28F + random.nextFloat() * 0.24F,
                    0.25F + random.nextFloat() * 0.75F,
                    ROCK_EMERGENCE_TICKS,
                    2);
        }

        // A restrained burst of real block fragments accompanies the terrain dissolve.
        spawnTerrainDissolveParticles(random);
    }

    /**
     * Use distinct surface blocks first. If a tight ring has fewer ground
     * columns than requested rocks, reuse an eligible column; addRock gives
     * repeated anchors a small in-cell offset so their launch points differ.
     */
    private static BlockRecord pickAnchorWithReuse(Random random, List<BlockRecord> used,
                                                    double minSpacing, double minRadius,
                                                    double maxRadius) {
        BlockRecord anchor = pickAnchor(random, used, minSpacing, minRadius, maxRadius);
        if (anchor != null) return anchor;

        for (int attempt = 0; attempt < Math.max(400, GROUND_ANCHORS.size() * 2); attempt++) {
            BlockRecord candidate = GROUND_ANCHORS.get(random.nextInt(GROUND_ANCHORS.size()));
            if (isSafeVisibleAnchor(candidate, minRadius, maxRadius)) return candidate;
        }
        return null;
    }

    /**
     * Select a secondary chip anchor 0.9–2.8 blocks from a medium or large
     * anchor. Chips are also spaced from one another to avoid a separate heap.
     */
    private static BlockRecord pickSecondaryAnchor(Random random,
                                                   List<BlockRecord> primaryAnchors,
                                                   List<BlockRecord> selectedSmallAnchors) {
        double[] spacingFactors = {1.0D, 0.68D, 0.36D, 0.0D};
        for (double spacingFactor : spacingFactors) {
            double spacingSquared = 0.82D * 0.82D * spacingFactor * spacingFactor;

            for (int attempt = 0; attempt < Math.max(900, GROUND_ANCHORS.size() * 2); attempt++) {
                BlockRecord candidate = GROUND_ANCHORS.get(random.nextInt(GROUND_ANCHORS.size()));
                if (primaryAnchors.contains(candidate) || selectedSmallAnchors.contains(candidate)) {
                    continue;
                }

                double nearestPrimarySquared = Double.MAX_VALUE;
                for (BlockRecord primary : primaryAnchors) {
                    double dx = candidate.x - primary.x;
                    double dz = candidate.z - primary.z;
                    nearestPrimarySquared = Math.min(nearestPrimarySquared, dx * dx + dz * dz);
                }
                if (nearestPrimarySquared < 0.9D * 0.9D
                        || nearestPrimarySquared > 2.8D * 2.8D) {
                    continue;
                }

                boolean spaced = true;
                for (BlockRecord previous : selectedSmallAnchors) {
                    double dx = candidate.x - previous.x;
                    double dz = candidate.z - previous.z;
                    if (dx * dx + dz * dz < spacingSquared) {
                        spaced = false;
                        break;
                    }
                }
                if (spaced) return candidate;
            }
        }

        // On narrow terrain, keep the requested number of chips by relaxing only
        // chip-to-chip spacing; the requirement to stay near a primary chunk remains.
        for (int attempt = 0; attempt < Math.max(1200, GROUND_ANCHORS.size() * 3); attempt++) {
            BlockRecord candidate = GROUND_ANCHORS.get(random.nextInt(GROUND_ANCHORS.size()));
            if (primaryAnchors.contains(candidate) || selectedSmallAnchors.contains(candidate)) continue;
            for (BlockRecord primary : primaryAnchors) {
                double dx = candidate.x - primary.x;
                double dz = candidate.z - primary.z;
                double distanceSquared = dx * dx + dz * dz;
                if (distanceSquared >= 0.9D * 0.9D && distanceSquared <= 2.8D * 2.8D) {
                    return candidate;
                }
            }
        }
        return null;
    }

    private static BlockRecord pickAnchor(Random random, List<BlockRecord> used,
                                          double minSpacing, double minRadius, double maxRadius) {
        // Try full spacing first, then relax it gradually to guarantee the
        // requested number of fragments on uneven or sparse terrain.
        double[] spacingFactors = {1.0D, 0.72D, 0.42D, 0.0D};
        for (double spacingFactor : spacingFactors) {
            double minSpacingSquared = minSpacing * minSpacing
                    * spacingFactor * spacingFactor;

            for (int attempt = 0; attempt < Math.max(900, GROUND_ANCHORS.size() * 2); attempt++) {
                BlockRecord candidate = GROUND_ANCHORS.get(random.nextInt(GROUND_ANCHORS.size()));
                if (used.contains(candidate)
                        || !isSafeVisibleAnchor(candidate, minRadius, maxRadius)) continue;

                boolean spaced = true;
                for (BlockRecord chosen : used) {
                    double sx = candidate.x - chosen.x;
                    double sz = candidate.z - chosen.z;
                    if (sx * sx + sz * sz < minSpacingSquared) {
                        spaced = false;
                        break;
                    }
                }
                if (spaced) return candidate;
            }
        }
        return null;
    }

    private static boolean isSafeVisibleAnchor(BlockRecord candidate,
                                               double minRadius, double maxRadius) {
        double dx = candidate.x + 0.5D - centerX;
        double dz = candidate.z + 0.5D - centerZ;
        double distanceSquared = dx * dx + dz * dz;
        // Each tier is distributed through the full 360-degree ring.
        return distanceSquared >= minRadius * minRadius
                && distanceSquared <= maxRadius * maxRadius;
    }

    private static void addRock(BlockRecord anchor, Random random,
                                float scale, float radialTravel, int emergenceTicks,
                                int sizeClass) {
        double dx = anchor.x + 0.5D - centerX;
        double dz = anchor.z + 0.5D - centerZ;
        double length = Math.sqrt(dx * dx + dz * dz);
        float directionX = length > 0.001D ? (float) (dx / length) : 0.0F;
        float directionZ = length > 0.001D ? (float) (dz / length) : 0.0F;

        float tangent = (random.nextFloat() - 0.5F) * 0.22F;
        float driftX = directionX - directionZ * tangent;
        float driftZ = directionZ + directionX * tangent;
        float driftLength = (float) Math.sqrt(driftX * driftX + driftZ * driftZ);
        if (driftLength > 0.001F) {
            driftX /= driftLength;
            driftZ /= driftLength;
        }

        long meshSeed = random.nextLong();
        RockMesh mesh = ROCK_MESH_CACHE.get(meshSeed);
        if (mesh == null) {
            mesh = createRockMesh(new Random(meshSeed), sizeClass);
            if (ROCK_MESH_CACHE.size() >= 128) ROCK_MESH_CACHE.clear();
            ROCK_MESH_CACHE.put(meshSeed, mesh);
        }

        float boundingRadius = 0.0F;
        for (float[] vertex : mesh.vertices) {
            float radius = (float) Math.sqrt(
                    vertex[0] * vertex[0] + vertex[1] * vertex[1] + vertex[2] * vertex[2]
            );
            boundingRadius = Math.max(boundingRadius, radius);
        }

        // The whole mesh begins below the top face. Captured terrain occludes it
        // until the rapid rise carries the fragment completely into open air.
        float buriedExtent = boundingRadius * scale;
        float startY = anchor.y + 1.0F - buriedExtent - 0.12F;
        float emergenceHeight = buriedExtent * 2.0F + 0.24F;

        float launchX = anchor.x + 0.5F + (random.nextFloat() - 0.5F) * 0.34F;
        float launchZ = anchor.z + 0.5F + (random.nextFloat() - 0.5F) * 0.34F;
        ROCKS.add(new Rock(
                launchX, startY, launchZ,
                driftX, driftZ, radialTravel, emergenceHeight,
                scale, random.nextInt(3), emergenceTicks,
                random.nextFloat() * 360.0F,
                (random.nextFloat() - 0.5F) * 18.0F,
                (random.nextBoolean() ? 1.0F : -1.0F) * (0.055F + random.nextFloat() * 0.075F),
                (random.nextBoolean() ? 1.0F : -1.0F) * (0.035F + random.nextFloat() * 0.055F),
                (random.nextFloat() - 0.5F) * 16.0F,
                (random.nextBoolean() ? 1.0F : -1.0F) * (0.025F + random.nextFloat() * 0.045F),
                random.nextFloat() * (float) (Math.PI * 2.0D),
                0.045F + random.nextFloat() * 0.035F,
                mesh
        ));
        spawnRockParticles(anchor, random, scale);
    }

    /**
     * Emit a small, evenly distributed burst of block-colored dust across the
     * captured surface. This makes the fast terrain dissolve readable without
     * flooding the client with thousands of particles.
     */
    private static void spawnTerrainDissolveParticles(Random random) {
        if (capturedLevel == null || GROUND_ANCHORS.isEmpty()) return;

        int available = GROUND_ANCHORS.size();
        int count = Math.min(120, available);
        int start = random.nextInt(available);

        for (int i = 0; i < count; i++) {
            int index = (start + (int) ((long) i * available / count)) % available;
            BlockRecord anchor = GROUND_ANCHORS.get(index);
            double px = anchor.x + 0.12D + random.nextDouble() * 0.76D;
            double py = anchor.y + 0.10D + random.nextDouble() * 0.55D;
            double pz = anchor.z + 0.12D + random.nextDouble() * 0.76D;

            double dx = px - centerX;
            double dz = pz - centerZ;
            double distance = Math.sqrt(dx * dx + dz * dz);
            double outwardSpeed = 0.025D + random.nextDouble() * 0.085D;
            double vx = (distance > 1.0E-4D ? dx / distance * outwardSpeed : 0.0D)
                    + (random.nextDouble() - 0.5D) * 0.045D;
            double vz = (distance > 1.0E-4D ? dz / distance * outwardSpeed : 0.0D)
                    + (random.nextDouble() - 0.5D) * 0.045D;
            double vy = 0.035D + random.nextDouble() * 0.13D;

            capturedLevel.addParticle(
                    new BlockParticleOption(ParticleTypes.BLOCK, anchor.state),
                    px, py, pz, vx, vy, vz
            );
        }
    }

    private static void spawnRockParticles(BlockRecord anchor, Random random, float scale) {
        if (capturedLevel == null) return;

        // A restrained burst of actual block debris at the launch point:
        // 3 particles for giant rocks, 2 for medium, 1 for small fragments.
        int count = scale >= 3.0F ? 3 : (scale >= 1.5F ? 2 : 1);
        BlockParticleOption debris = new BlockParticleOption(ParticleTypes.BLOCK, anchor.state);

        for (int i = 0; i < count; i++) {
            double px = anchor.x + 0.15D + random.nextDouble() * 0.70D;
            double py = anchor.y + 0.08D + random.nextDouble() * 0.30D;
            double pz = anchor.z + 0.15D + random.nextDouble() * 0.70D;
            double vx = (random.nextDouble() - 0.5D) * 0.20D;
            double vy = 0.08D + random.nextDouble() * 0.20D;
            double vz = (random.nextDouble() - 0.5D) * 0.20D;
            capturedLevel.addParticle(debris, px, py, pz, vx, vy, vz);
        }
    }

    /**
     * Every fragment receives a bounded, irregular low-poly mesh. Its ring
     * radii are deliberately kept below one local block unit so scaling a
     * giant rock cannot create screen-wide spikes.
     */
    /**
     * Builds a squat, irregular low-poly boulder. The top and bottom caps sit
     * close to their rings instead of stretching into pointed tips. Horizontal
     * dimensions stay comparable on X/Z; the shape is intentionally wider
     * than it is tall so the fragments read as broken rock, not spikes.
     */
    /**
     * Creates an irregular volumetric stone chunk from a deformed prism.
     * Large profiles keep substantial width, height and depth; medium and small
     * child sizes inherit the same faceted, connected three-ring geometry.
     */
    private static RockMesh createRockMesh(Random random, int sizeClass) {
        float halfX;
        float halfY;
        float halfZ;
        int profile;
        if (sizeClass == 0) {
            int choice = random.nextInt(12);
            profile = choice < 3 ? 0
                    : choice < 5 ? 2
                    : choice < 7 ? 4
                    : choice < 9 ? 5
                    : choice == 9 ? 1 : 3;
        } else {
            profile = random.nextInt(sizeClass == 1 || sizeClass == 3 ? 6 : 5);
        }

        if (sizeClass == 0) {
            // Every large profile has real body depth: broad boulders,
            // thick oblong chunks and a few upright masses, never paper-thin plates.
            if (profile == 0) {
                halfX = 0.92F + random.nextFloat() * 0.30F;
                halfY = 0.58F + random.nextFloat() * 0.26F;
                halfZ = 0.78F + random.nextFloat() * 0.27F;
            } else if (profile == 1) {
                halfX = 0.58F + random.nextFloat() * 0.20F;
                halfY = 0.90F + random.nextFloat() * 0.30F;
                halfZ = 0.72F + random.nextFloat() * 0.26F;
            } else if (profile == 2) {
                halfX = 1.02F + random.nextFloat() * 0.33F;
                halfY = 0.60F + random.nextFloat() * 0.24F;
                halfZ = 0.56F + random.nextFloat() * 0.26F;
            } else if (profile == 3) {
                halfX = 0.76F + random.nextFloat() * 0.30F;
                halfY = 0.72F + random.nextFloat() * 0.30F;
                halfZ = 0.76F + random.nextFloat() * 0.30F;
            } else if (profile == 4) {
                halfX = 0.82F + random.nextFloat() * 0.28F;
                halfY = 0.64F + random.nextFloat() * 0.24F;
                halfZ = 0.60F + random.nextFloat() * 0.25F;
            } else {
                halfX = 1.18F + random.nextFloat() * 0.34F;
                halfY = 0.54F + random.nextFloat() * 0.24F;
                halfZ = 0.58F + random.nextFloat() * 0.25F;
            }
        } else if (sizeClass == 3) {
            // Large underfoot boulders: broad footprint and real 3D thickness,
            // but a low silhouette so they never rise into the first-person view.
            if (profile == 0) {
                halfX = 0.95F + random.nextFloat() * 0.28F;
                halfY = 0.28F + random.nextFloat() * 0.08F;
                halfZ = 0.76F + random.nextFloat() * 0.24F;
            } else if (profile == 1) {
                halfX = 0.72F + random.nextFloat() * 0.22F;
                halfY = 0.30F + random.nextFloat() * 0.08F;
                halfZ = 1.02F + random.nextFloat() * 0.28F;
            } else if (profile == 2) {
                halfX = 1.08F + random.nextFloat() * 0.25F;
                halfY = 0.26F + random.nextFloat() * 0.08F;
                halfZ = 0.58F + random.nextFloat() * 0.20F;
            } else if (profile == 3) {
                halfX = 0.84F + random.nextFloat() * 0.26F;
                halfY = 0.30F + random.nextFloat() * 0.08F;
                halfZ = 0.84F + random.nextFloat() * 0.26F;
            } else if (profile == 4) {
                halfX = 0.88F + random.nextFloat() * 0.28F;
                halfY = 0.28F + random.nextFloat() * 0.08F;
                halfZ = 0.68F + random.nextFloat() * 0.22F;
            } else {
                halfX = 1.12F + random.nextFloat() * 0.28F;
                halfY = 0.25F + random.nextFloat() * 0.07F;
                halfZ = 0.68F + random.nextFloat() * 0.22F;
            }
        } else {
            // Medium and small children keep a compact scale, but retain the
            // same faceted, three-dimensional boulder construction.
            if (profile == 0) {
                halfX = 0.78F + random.nextFloat() * 0.18F;
                halfY = 0.30F + random.nextFloat() * 0.14F;
                halfZ = 0.58F + random.nextFloat() * 0.18F;
            } else if (profile == 1) {
                halfX = 0.30F + random.nextFloat() * 0.16F;
                halfY = 0.78F + random.nextFloat() * 0.18F;
                halfZ = 0.48F + random.nextFloat() * 0.20F;
            } else if (profile == 2) {
                halfX = 0.86F + random.nextFloat() * 0.16F;
                halfY = 0.32F + random.nextFloat() * 0.18F;
                halfZ = 0.30F + random.nextFloat() * 0.16F;
            } else if (profile == 3) {
                halfX = 0.58F + random.nextFloat() * 0.20F;
                halfY = 0.54F + random.nextFloat() * 0.22F;
                halfZ = 0.58F + random.nextFloat() * 0.20F;
            } else if (profile == 4) {
                halfX = 0.70F + random.nextFloat() * 0.18F;
                halfY = 0.46F + random.nextFloat() * 0.18F;
                halfZ = 0.32F + random.nextFloat() * 0.16F;
            } else {
                halfX = 1.02F + random.nextFloat() * 0.16F;
                halfY = 0.24F + random.nextFloat() * 0.10F;
                halfZ = 0.30F + random.nextFloat() * 0.12F;
            }
        }

        // Only a portion of large and medium chunks receive chipped,
        // slightly pointed corners; all remain volumetric fractured rocks.
        boolean sharpenedEdges = sizeClass == 0
                ? random.nextFloat() < 0.42F
                : sizeClass == 1 && random.nextFloat() < 0.32F;
        int sides = 5 + random.nextInt(3);
        float phase = random.nextFloat() * (float) (Math.PI * 2.0D);
        float ringTwist = (random.nextFloat() - 0.5F) * (sharpenedEdges ? 0.15F : 0.10F);
        float leanX = (random.nextFloat() - 0.5F) * halfX * 0.10F;
        float leanZ = (random.nextFloat() - 0.5F) * halfZ * 0.10F;
        float[] edgePeaks = new float[sides];
        for (int side = 0; side < sides; side++) {
            edgePeaks[side] = sharpenedEdges && random.nextFloat() < 0.40F
                    ? 0.10F + random.nextFloat() * 0.12F
                    : sharpenedEdges ? -random.nextFloat() * 0.025F : 0.0F;
        }
        float[][] vertices = new float[sides * 3 + 2][3];

        // Three rings give each fragment a broad central body, chipped upper
        // and lower edges, and connected planes with no pinched/twisted corners.
        for (int ring = 0; ring < 3; ring++) {
            for (int side = 0; side < sides; side++) {
                float angle = phase + (float) (Math.PI * 2.0D * side / sides)
                        + (ring - 1) * ringTwist
                        + (ring == 2 ? edgePeaks[side] * 0.10F : 0.0F);
                float radialNoise = 0.90F + random.nextFloat() * 0.18F;
                float edgeWave = sharpenedEdges ? 0.075F : 0.045F;
                float chippedEdge = 1.0F
                        + (float) Math.sin(side * 2.31F + phase) * edgeWave
                        + edgePeaks[side];
                float radius = radialNoise * chippedEdge;
                float ringX = ring == 0 ? -leanX * 0.25F
                        : ring == 1 ? leanX : leanX * 0.55F;
                float ringZ = ring == 0 ? -leanZ * 0.25F
                        : ring == 1 ? leanZ : leanZ * 0.55F;
                float x = (float) Math.cos(angle) * halfX * radius + ringX;
                float z = (float) Math.sin(angle) * halfZ * radius + ringZ;
                float y;
                if (ring == 0) {
                    y = -halfY * (0.76F + random.nextFloat() * 0.16F);
                } else if (ring == 1) {
                    y = (random.nextFloat() - 0.5F) * halfY * 0.24F;
                } else {
                    y = halfY * (0.72F + random.nextFloat() * 0.20F
                            + edgePeaks[side] * 0.60F);
                }
                vertices[ring * sides + side] = new float[] {x, y, z};
            }
        }

        int lowerCenter = sides * 3;
        int upperCenter = lowerCenter + 1;
        vertices[lowerCenter] = new float[] {
                leanX * 0.25F, -halfY * 0.78F, leanZ * 0.25F
        };
        vertices[upperCenter] = new float[] {
                leanX * 0.55F, halfY * 0.76F, leanZ * 0.55F
        };

        int[][] faces = new int[sides * 6][3];
        int face = 0;
        for (int side = 0; side < sides; side++) {
            int next = (side + 1) % sides;
            int bottomA = side;
            int bottomB = next;
            int middleA = sides + side;
            int middleB = sides + next;
            int topA = sides * 2 + side;
            int topB = sides * 2 + next;

            faces[face++] = new int[] {bottomA, bottomB, middleB};
            faces[face++] = new int[] {bottomA, middleB, middleA};
            faces[face++] = new int[] {middleA, middleB, topB};
            faces[face++] = new int[] {middleA, topB, topA};
            faces[face++] = new int[] {lowerCenter, bottomB, bottomA};
            faces[face++] = new int[] {upperCenter, topA, topB};
        }

        RockDentGeometry damage = createHammerDamage(random, vertices, faces, sizeClass);
        return new RockMesh(damage.vertices, damage.faces, damage.cracks);
    }


    /**
     * A few large and medium stones carry their own branching surface fractures.
     * Each branch is a narrow 3D ribbon laid into one planar facet of the rock.
     */
    /**
     * Selected large/medium chunks receive a real concave hammer strike.
     * The struck triangle is removed and rebuilt as concentric 3D rings, so the
     * crater is part of the rock mesh itself rather than a decal on its surface.
     */
    private static RockDentGeometry createHammerDamage(Random random, float[][] vertices,
                                                         int[][] faces, int sizeClass) {
        float chance = sizeClass == 0 ? 1.0F : sizeClass == 1 ? 0.62F : 0.0F;
        if (random.nextFloat() >= chance || faces.length == 0) {
            return new RockDentGeometry(vertices, faces, new RockCrack[0]);
        }

        int selectedFace = 0;
        float bestArea = -1.0F;
        for (int attempt = 0; attempt < 18; attempt++) {
            int candidate = random.nextInt(faces.length);
            int[] face = faces[candidate];
            float[] a = vertices[face[0]];
            float[] b = vertices[face[1]];
            float[] c = vertices[face[2]];
            float area = rockTriangleAreaSquared(a, b, c);
            if (area > bestArea) {
                bestArea = area;
                selectedFace = candidate;
            }
        }

        int[] struckFace = faces[selectedFace];
        float[] a = vertices[struckFace[0]];
        float[] b = vertices[struckFace[1]];
        float[] c = vertices[struckFace[2]];
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        float normalLength = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
        if (normalLength < 1.0E-5F) {
            return new RockDentGeometry(vertices, faces, new RockCrack[0]);
        }
        nx /= normalLength;
        ny /= normalLength;
        nz /= normalLength;

        float meshX = 0.0F, meshY = 0.0F, meshZ = 0.0F;
        for (float[] vertex : vertices) {
            meshX += vertex[0];
            meshY += vertex[1];
            meshZ += vertex[2];
        }
        meshX /= vertices.length;
        meshY /= vertices.length;
        meshZ /= vertices.length;
        float faceX = (a[0] + b[0] + c[0]) / 3.0F - meshX;
        float faceY = (a[1] + b[1] + c[1]) / 3.0F - meshY;
        float faceZ = (a[2] + b[2] + c[2]) / 3.0F - meshZ;
        if (nx * faceX + ny * faceY + nz * faceZ < 0.0F) {
            nx = -nx;
            ny = -ny;
            nz = -nz;
        }

        List<float[]> damagedVertices = new ArrayList<>(vertices.length + 49);
        damagedVertices.addAll(Arrays.asList(vertices));
        List<int[]> damagedFaces = new ArrayList<>(faces.length + 72);
        for (int faceIndex = 0; faceIndex < faces.length; faceIndex++) {
            if (faceIndex != selectedFace) {
                damagedFaces.add(faces[faceIndex]);
            }
        }

        final int ringSegments = 12;
        int[] perimeter = new int[ringSegments];
        int[] lip = new int[ringSegments];
        int[] bevel = new int[ringSegments];
        int[] basin = new int[ringSegments];

        // Twelve points subdivide the old triangle boundary without changing
        // its silhouette. Their positions remain exactly on the original edges.
        for (int i = 0; i < ringSegments; i++) {
            int edge = i / 4;
            float t = (i % 4) * 0.25F;
            float wa, wb, wc;
            if (edge == 0) {
                wa = 1.0F - t; wb = t; wc = 0.0F;
            } else if (edge == 1) {
                wa = 0.0F; wb = 1.0F - t; wc = t;
            } else {
                wa = t; wb = 0.0F; wc = 1.0F - t;
            }
            perimeter[i] = damagedVertices.size();
            damagedVertices.add(rockBarycentricPoint(a, b, c, wa, wb, wc, nx, ny, nz, 0.0F));
        }

        float craterRadius = 0.198F + random.nextFloat() * 0.018F;
        for (int i = 0; i < ringSegments; i++) {
            float angle = (float) (Math.PI * 2.0D * i / ringSegments);
            float cos = (float) Math.cos(angle);
            float sin = (float) Math.sin(angle);
            float irregular = 0.92F + random.nextFloat() * 0.16F;
            float wa = 1.0F / 3.0F + cos * craterRadius * irregular;
            float wb = 1.0F / 3.0F + sin * craterRadius * irregular;
            float wc = 1.0F - wa - wb;

            // Hammered lip: uneven raised chips around the perimeter.
            float lipLift = 0.004F + random.nextFloat() * 0.012F;
            if (i % 4 == 0) lipLift += 0.008F + random.nextFloat() * 0.010F;
            lip[i] = damagedVertices.size();
            damagedVertices.add(rockBarycentricPoint(a, b, c, wa, wb, wc,
                    nx, ny, nz, lipLift));

            float innerWa = 1.0F / 3.0F + cos * craterRadius * 0.69F;
            float innerWb = 1.0F / 3.0F + sin * craterRadius * 0.69F;
            bevel[i] = damagedVertices.size();
            damagedVertices.add(rockBarycentricPoint(a, b, c, innerWa, innerWb,
                    1.0F - innerWa - innerWb, nx, ny, nz,
                    -0.043F - random.nextFloat() * 0.018F));

            float floorWa = 1.0F / 3.0F + cos * craterRadius * 0.31F;
            float floorWb = 1.0F / 3.0F + sin * craterRadius * 0.31F;
            basin[i] = damagedVertices.size();
            damagedVertices.add(rockBarycentricPoint(a, b, c, floorWa, floorWb,
                    1.0F - floorWa - floorWb, nx, ny, nz,
                    -0.092F - random.nextFloat() * 0.024F));
        }

        int craterCenter = damagedVertices.size();
        damagedVertices.add(rockBarycentricPoint(a, b, c,
                1.0F / 3.0F, 1.0F / 3.0F, 1.0F / 3.0F,
                nx, ny, nz, -0.135F - random.nextFloat() * 0.025F));

        for (int i = 0; i < ringSegments; i++) {
            int next = (i + 1) % ringSegments;

            // Unstruck surface tapering into the raised impact lip.
            damagedFaces.add(new int[] {perimeter[i], perimeter[next], lip[next]});
            damagedFaces.add(new int[] {perimeter[i], lip[next], lip[i]});

            // Chipped rim rolls down into a steep, visibly concave bevel.
            damagedFaces.add(new int[] {lip[i], lip[next], bevel[next]});
            damagedFaces.add(new int[] {lip[i], bevel[next], bevel[i]});

            // The inner basin is deeper and flatter, like stone pushed inward.
            damagedFaces.add(new int[] {bevel[i], bevel[next], basin[next]});
            damagedFaces.add(new int[] {bevel[i], basin[next], basin[i]});
            damagedFaces.add(new int[] {basin[i], basin[next], craterCenter});
        }

        RockCrack[] cracks = createHammerCracks(random, a, b, c, nx, ny, nz, craterRadius);
        return new RockDentGeometry(
                damagedVertices.toArray(new float[0][]),
                damagedFaces.toArray(new int[0][]),
                cracks);
    }

    private static float rockTriangleAreaSquared(float[] a, float[] b, float[] c) {
        float ux = b[0] - a[0], uy = b[1] - a[1], uz = b[2] - a[2];
        float vx = c[0] - a[0], vy = c[1] - a[1], vz = c[2] - a[2];
        float nx = uy * vz - uz * vy;
        float ny = uz * vx - ux * vz;
        float nz = ux * vy - uy * vx;
        return nx * nx + ny * ny + nz * nz;
    }

    private static float[] rockBarycentricPoint(float[] a, float[] b, float[] c,
                                                float wa, float wb, float wc,
                                                float nx, float ny, float nz,
                                                float normalOffset) {
        return new float[] {
                a[0] * wa + b[0] * wb + c[0] * wc + nx * normalOffset,
                a[1] * wa + b[1] * wb + c[1] * wc + ny * normalOffset,
                a[2] * wa + b[2] * wb + c[2] * wc + nz * normalOffset
        };
    }

    /**
     * Fractures radiate from the struck lip and split toward the edges of the
     * same face, tying the dark grooves to the actual 3D dent.
     */
    private static RockCrack[] createHammerCracks(Random random,
                                                   float[] a, float[] b, float[] c,
                                                   float nx, float ny, float nz,
                                                   float craterRadius) {
        List<RockCrack> cracks = new ArrayList<>(22);
        int branches = 3 + random.nextInt(2);
        int firstEdge = random.nextInt(3);
        for (int branch = 0; branch < branches; branch++) {
            float angle = (float) (Math.PI * 2.0D * branch / branches)
                    + (random.nextFloat() - 0.5F) * 0.42F;
            float radius = craterRadius * (0.88F + random.nextFloat() * 0.12F);
            float wa = 1.0F / 3.0F + (float) Math.cos(angle) * radius;
            float wb = 1.0F / 3.0F + (float) Math.sin(angle) * radius;
            float startU = wb;
            float startV = 1.0F - wa - wb;
            addRockCrackBranch(cracks, random, a, b, c, nx, ny, nz,
                    startU, startV, (firstEdge + branch) % 3,
                    0.0048F + random.nextFloat() * 0.0024F);
        }
        return cracks.toArray(new RockCrack[0]);
    }

    // Shared barycentric point helper for the branching grooves cut into each selected rock face.
    private static float[] rockTrianglePoint(float[] a, float[] b, float[] c,
                                             float u, float v, float nx, float ny, float nz) {
        float w = 1.0F - u - v;
        float inset = 0.0035F;
        return new float[] {
                a[0] * w + b[0] * u + c[0] * v + nx * inset,
                a[1] * w + b[1] * u + c[1] * v + ny * inset,
                a[2] * w + b[2] * u + c[2] * v + nz * inset
        };
    }

    private static void addRockCrackBranch(List<RockCrack> output, Random random,
                                           float[] a, float[] b, float[] c,
                                           float nx, float ny, float nz,
                                           float startU, float startV, int edge, float width) {
        float edgeT = 0.12F + random.nextFloat() * 0.76F;
        float endU;
        float endV;
        if (edge == 0) {
            endU = edgeT;
            endV = 0.018F;
        } else if (edge == 1) {
            endU = 0.982F - edgeT;
            endV = edgeT;
        } else {
            endU = 0.018F;
            endV = edgeT;
        }

        int segments = 3 + random.nextInt(3);
        float previousU = startU;
        float previousV = startV;
        for (int segment = 1; segment <= segments; segment++) {
            float t = segment / (float) segments;
            float jitter = segment == segments ? 0.0F
                    : (random.nextFloat() - 0.5F) * 0.065F;
            float u = startU + (endU - startU) * t + jitter;
            float v = startV + (endV - startV) * t - jitter * 0.58F;
            u = Math.max(0.018F, Math.min(0.964F, u));
            v = Math.max(0.018F, Math.min(0.964F, v));
            if (u + v > 0.982F) {
                float scale = 0.982F / (u + v);
                u *= scale;
                v *= scale;
            }

            float[] start = rockTrianglePoint(a, b, c, previousU, previousV, nx, ny, nz);
            float[] end = rockTrianglePoint(a, b, c, u, v, nx, ny, nz);
            output.add(new RockCrack(start, end, nx, ny, nz, width));
            previousU = u;
            previousV = v;
        }
    }



    private static void emitRockCrack(VertexConsumer consumer, Matrix4f matrix,
                                      org.joml.Matrix3f normalMatrix, TextureAtlasSprite sprite,
                                      RockCrack crack, int alpha) {
        float dx = crack.end[0] - crack.start[0];
        float dy = crack.end[1] - crack.start[1];
        float dz = crack.end[2] - crack.start[2];
        float px = dy * crack.nz - dz * crack.ny;
        float py = dz * crack.nx - dx * crack.nz;
        float pz = dx * crack.ny - dy * crack.nx;
        float length = (float) Math.sqrt(px * px + py * py + pz * pz);
        if (length < 1.0E-5F) return;
        px /= length;
        py /= length;
        pz /= length;

        // A wider charcoal bevel and a narrow black core create a shallow groove.
        emitRockCrackRibbon(consumer, matrix, normalMatrix, sprite, crack,
                crack.width * 2.65F, 48, alpha, px, py, pz, 0.0015F);
        emitRockCrackRibbon(consumer, matrix, normalMatrix, sprite, crack,
                crack.width * 0.78F, 12, Math.min(255, alpha + 22),
                px, py, pz, 0.0028F);
    }

    private static void emitRockCrackRibbon(VertexConsumer consumer, Matrix4f matrix,
                                            org.joml.Matrix3f normalMatrix,
                                            TextureAtlasSprite sprite, RockCrack crack,
                                            float width, int color, int alpha,
                                            float px, float py, float pz, float normalOffset) {
        float[] leftStart = new float[] {
                crack.start[0] - px * width + crack.nx * normalOffset,
                crack.start[1] - py * width + crack.ny * normalOffset,
                crack.start[2] - pz * width + crack.nz * normalOffset
        };
        float[] rightStart = new float[] {
                crack.start[0] + px * width + crack.nx * normalOffset,
                crack.start[1] + py * width + crack.ny * normalOffset,
                crack.start[2] + pz * width + crack.nz * normalOffset
        };
        float[] leftEnd = new float[] {
                crack.end[0] - px * width + crack.nx * normalOffset,
                crack.end[1] - py * width + crack.ny * normalOffset,
                crack.end[2] - pz * width + crack.nz * normalOffset
        };
        float[] rightEnd = new float[] {
                crack.end[0] + px * width + crack.nx * normalOffset,
                crack.end[1] + py * width + crack.ny * normalOffset,
                crack.end[2] + pz * width + crack.nz * normalOffset
        };
        emitRockTriangle(consumer, matrix, normalMatrix, sprite,
                leftStart, rightStart, rightEnd, color, alpha, crack.nx, crack.ny, crack.nz);
        emitRockTriangle(consumer, matrix, normalMatrix, sprite,
                leftStart, rightEnd, leftEnd, color, alpha, crack.nx, crack.ny, crack.nz);
    }

    private static void renderRocks(PoseStack poseStack,
                                    MultiBufferSource.BufferSource buffer,
                                    View camera, float partialTick) {
        Minecraft minecraft = Minecraft.getInstance();
        TextureAtlasSprite stoneSprite = minecraft.getBlockRenderer()
                .getBlockModelShaper()
                .getBlockModel(Blocks.STONE.defaultBlockState())
                .getParticleIcon();
        VertexConsumer consumer = buffer.getBuffer(ROCK_RENDER_TYPE);

        for (Rock rock : ROCKS) {
            float age = elapsedTicks + partialTick - SHATTER_TICK - rock.spawnDelay;
            if (age < 0.0F || age >= ROCK_LIFETIME_TICKS) continue;

            float fadeStart = ROCK_LIFETIME_TICKS - ROCK_FADE_TICKS;
            float alpha = age <= fadeStart ? 1.0F
                    : (ROCK_LIFETIME_TICKS - age) / (float) ROCK_FADE_TICKS;
            int alphaByte = (int) (Math.max(0.0F, Math.min(1.0F, alpha)) * 255.0F);

            float emergenceProgress = Math.max(0.0F, Math.min(1.0F,
                    age / (float) Math.max(1, rock.emergenceTicks)));
            float emergenceEase = 1.0F - (float) Math.pow(1.0F - emergenceProgress, 3.0D);
            float driftProgress = Math.max(0.0F, Math.min(1.0F,
                    (age - rock.emergenceTicks)
                            / (float) Math.max(1, ROCK_LIFETIME_TICKS - rock.emergenceTicks)));
            driftProgress = driftProgress * driftProgress * (3.0F - 2.0F * driftProgress);

            double x = rock.x + rock.directionX * rock.radialTravel * driftProgress;
            double y = rock.y + rock.emergenceHeight * emergenceEase
                    + Math.sin(age * 0.11F + rock.hoverPhase) * rock.hoverAmplitude
                    + driftProgress * 0.12F;
            double z = rock.z + rock.directionZ * rock.radialTravel * driftProgress;
            if (!isInView(x, y, z, camera)) continue;

            poseStack.pushPose();
            try {
                poseStack.translate(x - camera.x, y - camera.y, z - camera.z);
                poseStack.mulPose(Axis.YP.rotationDegrees(rock.yaw + age * rock.yawSpeed));
                poseStack.mulPose(Axis.XP.rotationDegrees(rock.pitch + age * rock.pitchSpeed));
                poseStack.mulPose(Axis.ZP.rotationDegrees(rock.roll + age * rock.rollSpeed));
                poseStack.scale(rock.scale, rock.scale, rock.scale);

                Matrix4f matrix = poseStack.last().pose();
                org.joml.Matrix3f normalMatrix = poseStack.last().normal();

                float centerX = 0.0F, centerY = 0.0F, centerZ = 0.0F;
                for (float[] vertex : rock.mesh.vertices) {
                    centerX += vertex[0];
                    centerY += vertex[1];
                    centerZ += vertex[2];
                }
                centerX /= rock.mesh.vertices.length;
                centerY /= rock.mesh.vertices.length;
                centerZ /= rock.mesh.vertices.length;

                for (int[] face : rock.mesh.faces) {
                    float[] a = rock.mesh.vertices[face[0]];
                    float[] b = rock.mesh.vertices[face[1]];
                    float[] c = rock.mesh.vertices[face[2]];

                    float ux = b[0] - a[0];
                    float uy = b[1] - a[1];
                    float uz = b[2] - a[2];
                    float vx = c[0] - a[0];
                    float vy = c[1] - a[1];
                    float vz = c[2] - a[2];

                    float nx = uy * vz - uz * vy;
                    float ny = uz * vx - ux * vz;
                    float nz = ux * vy - uy * vx;
                    float normalLength = (float) Math.sqrt(nx * nx + ny * ny + nz * nz);
                    if (normalLength < 1.0E-5F) continue;
                    nx /= normalLength;
                    ny /= normalLength;
                    nz /= normalLength;

                    float faceCenterX = (a[0] + b[0] + c[0]) / 3.0F - centerX;
                    float faceCenterY = (a[1] + b[1] + c[1]) / 3.0F - centerY;
                    float faceCenterZ = (a[2] + b[2] + c[2]) / 3.0F - centerZ;
                    if (nx * faceCenterX + ny * faceCenterY + nz * faceCenterZ < 0.0F) {
                        float[] swap = b;
                        b = c;
                        c = swap;
                        nx = -nx;
                        ny = -ny;
                        nz = -nz;
                    }

                    float diffuse = Math.max(0.0F, nx * -0.38F + ny * 0.84F + nz * 0.38F);
                    float shade = 0.24F + diffuse * 0.76F;
                    float variation = 0.82F + ((face[0] * 17 + face[1] * 11 + face[2] * 7) & 7) * 0.022F;
                    int color = (int) (235.0F * Math.min(1.0F, shade * variation));

                    // IMPORTANT: entityTranslucent uses QUADS. Sending only three
                    // vertices per face corrupts the quad stream: the next face's
                    // first vertex is consumed as this quad's fourth vertex. That
                    // creates the giant screen-spanning stretched polygons.
                    // Encode each triangle as a degenerate quad (A,B,C,C).
                    emitRockTriangle(consumer, matrix, normalMatrix, stoneSprite,
                            a, b, c, color, alphaByte, nx, ny, nz);
                }

                for (RockCrack crack : rock.mesh.cracks) {
                    emitRockCrack(consumer, matrix, normalMatrix, stoneSprite, crack, alphaByte);
                }
            } finally {
                poseStack.popPose();
            }
        }

        // Flush the complete rock mesh and its surface grooves together.
        buffer.endBatch(ROCK_RENDER_TYPE);
    }

    /** Project each rock face onto its own plane so the texture follows the 3D geometry. */
    private static void emitGroundFragmentTriangle(VertexConsumer consumer,
                                                     Matrix4f matrix,
                                                     org.joml.Matrix3f normalMatrix,
                                                     TextureAtlasSprite sprite,
                                                     float[] a, float[] b, float[] c,
                                                     int color, int alpha,
                                                     float nx, float ny, float nz) {
        float[] uvA = fragmentFaceUv(a, nx, ny, nz);
        float[] uvB = fragmentFaceUv(b, nx, ny, nz);
        float[] uvC = fragmentFaceUv(c, nx, ny, nz);
        emitRockVertex(consumer, matrix, normalMatrix, sprite, a, uvA,
                color, alpha, nx, ny, nz);
        emitRockVertex(consumer, matrix, normalMatrix, sprite, b, uvB,
                color, alpha, nx, ny, nz);
        emitRockVertex(consumer, matrix, normalMatrix, sprite, c, uvC,
                color, alpha, nx, ny, nz);
        emitRockVertex(consumer, matrix, normalMatrix, sprite, c, uvC,
                color, alpha, nx, ny, nz);
    }

    private static float[] fragmentFaceUv(float[] point, float nx, float ny, float nz) {
        float ax = Math.abs(nx);
        float ay = Math.abs(ny);
        float az = Math.abs(nz);
        float u;
        float v;
        if (ay >= ax && ay >= az) {
            u = point[0];
            v = point[2];
        } else if (ax >= az) {
            u = point[2];
            v = point[1];
        } else {
            u = point[0];
            v = point[1];
        }
        return new float[] {
                Math.max(0.0F, Math.min(16.0F, 8.0F + u * 8.0F)),
                Math.max(0.0F, Math.min(16.0F, 8.0F + v * 8.0F))
        };
    }

    private static void emitRockTriangle(VertexConsumer consumer,
                                         Matrix4f matrix,
                                         org.joml.Matrix3f normalMatrix,
                                         TextureAtlasSprite sprite,
                                         float[] a, float[] b, float[] c,
                                         int color, int alpha,
                                         float nx, float ny, float nz) {
        emitRockVertex(consumer, matrix, normalMatrix, sprite, a, TRIANGLE_UV[0],
                color, alpha, nx, ny, nz);
        emitRockVertex(consumer, matrix, normalMatrix, sprite, b, TRIANGLE_UV[1],
                color, alpha, nx, ny, nz);
        emitRockVertex(consumer, matrix, normalMatrix, sprite, c, TRIANGLE_UV[2],
                color, alpha, nx, ny, nz);
        // A duplicate last vertex completes the QUADS primitive without adding
        // a second visible triangle (the fourth vertex makes a degenerate one).
        emitRockVertex(consumer, matrix, normalMatrix, sprite, c, TRIANGLE_UV[2],
                color, alpha, nx, ny, nz);
    }

    private static void emitRockVertex(VertexConsumer consumer,
                                       Matrix4f matrix,
                                       org.joml.Matrix3f normalMatrix,
                                       TextureAtlasSprite sprite,
                                       float[] point, float[] uv,
                                       int color, int alpha,
                                       float nx, float ny, float nz) {
        consumer.vertex(matrix, point[0], point[1], point[2])
                .color(color, color, color, alpha)
                .uv(sprite.getU(uv[0]), sprite.getV(uv[1]))
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(normalMatrix, nx, ny, nz)
                .endVertex();
    }

    /**
     * Predicts a 1.25-second visual future for a living entity. This is strictly
     * client-side rendering: the real entity, its hitbox and server movement
     * remain authoritative and are never teleported or overwritten.
     */
    public static Vec3 getPredictedFuturePosition(LivingEntity target, float partialTick) {
        if (target == null) return null;

        Vec3 rawPrediction = predictForward(target, partialTick, FUTURE_LEAD_TICKS);
        int entityId = target.getId();
        if (rawPrediction == null) {
            FUTURE_PREDICTIONS.remove(entityId);
            FUTURE_PARTICLE_TIMES.remove(entityId);
            return null;
        }

        long now = System.nanoTime();
        PredictionSmoother smoother = FUTURE_PREDICTIONS.get(entityId);
        if (smoother == null) {
            smoother = new PredictionSmoother(rawPrediction, now);
            FUTURE_PREDICTIONS.put(entityId, smoother);
        } else {
            long elapsedNanos = Math.max(0L, now - smoother.lastUpdateNanos);
            double elapsedSeconds = Math.min(0.20D, elapsedNanos / 1_000_000_000.0D);
            // 105 ms time constant removes frame-to-frame snapping without
            // making the hologram feel sluggish when an entity changes direction.
            double blend = 1.0D - Math.exp(-elapsedSeconds / 0.105D);
            if (elapsedNanos > 450_000_000L) {
                smoother.position = rawPrediction;
            } else {
                smoother.position = smoother.position.lerp(rawPrediction, blend);
            }
            smoother.lastUpdateNanos = now;
        }

        spawnFutureResidue(target, smoother.position, target.getPosition(partialTick), now);
        return smoother.position;
    }

    /**
     * Small red/purple motes and a soft smoke wisp leave a short residue around
     * the future image. Emission is throttled per entity to keep particle cost low.
     */
    private static void spawnFutureResidue(LivingEntity target, Vec3 future,
                                           Vec3 current, long now) {
        int entityId = target.getId();
        Long last = FUTURE_PARTICLE_TIMES.get(entityId);
        if (last != null && now - last < FUTURE_PARTICLE_INTERVAL_NANOS) return;
        FUTURE_PARTICLE_TIMES.put(entityId, now);

        if (!(target.level() instanceof ClientLevel clientLevel)) return;
        net.minecraft.util.RandomSource random = target.getRandom();
        double height = target.getBbHeight();
        Vec3 towardCurrent = current.subtract(future);
        double distance = towardCurrent.length();
        Vec3 trailDirection = distance > 1.0E-4D
                ? towardCurrent.scale(1.0D / distance)
                : Vec3.ZERO;

        double hazeX = future.x + (random.nextDouble() - 0.5D) * 0.28D;
        double hazeY = future.y + height * (0.48D + random.nextDouble() * 0.30D);
        double hazeZ = future.z + (random.nextDouble() - 0.5D) * 0.28D;
        clientLevel.addParticle(ParticleTypes.SMOKE,
                hazeX, hazeY, hazeZ,
                (random.nextDouble() - 0.5D) * 0.004D, 0.003D,
                (random.nextDouble() - 0.5D) * 0.004D);

        double trailDistance = Math.min(0.85D, Math.max(0.30D, distance * 0.28D));
        double trailX = future.x + trailDirection.x * trailDistance;
        double trailY = future.y + height * 0.42D;
        double trailZ = future.z + trailDirection.z * trailDistance;
        clientLevel.addParticle(
                new net.minecraft.core.particles.DustParticleOptions(
                        new org.joml.Vector3f(0.72F, 0.005F, 0.025F), 0.72F),
                trailX + (random.nextDouble() - 0.5D) * 0.22D,
                trailY + (random.nextDouble() - 0.5D) * 0.30D,
                trailZ + (random.nextDouble() - 0.5D) * 0.22D,
                trailDirection.x * 0.008D, 0.006D, trailDirection.z * 0.008D);
    }

    /**
     * Adds a small client-only visual lag to mobs during Time Erase.
     * Their real position, hitbox, collisions and server movement are unchanged.
     */
    public static Vec3 getVisualBodyOffset(LivingEntity target, float partialTick) {
        LocalPlayer observer = Minecraft.getInstance().player;
        if (!ClientUtil.isUsingTimeErase || observer == null || target == null
                || target == observer || target instanceof Player
                || target instanceof StandEntity
                || (target instanceof KingCrimsonCloneEntity clone && clone.getPlayer() == observer)
                || target instanceof AbstractFish || target instanceof WaterAnimal
                || !target.isAlive() || target.level() != observer.level()) {
            return null;
        }

        Vec3 current = target.getPosition(partialTick);
        int entityId = target.getId();
        long now = System.nanoTime();
        PredictionSmoother smoother = MOB_RENDER_POSITIONS.get(entityId);
        if (smoother == null) {
            MOB_RENDER_POSITIONS.put(entityId, new PredictionSmoother(current, now));
            return Vec3.ZERO;
        }

        long elapsedNanos = Math.max(0L, now - smoother.lastUpdateNanos);
        double elapsedSeconds = Math.min(0.10D, elapsedNanos / 1_000_000_000.0D);
        if (elapsedNanos > 450_000_000L
                || smoother.position.distanceToSqr(current) > 9.0D) {
            smoother.position = current;
        } else {
            // A 75 ms response time creates a restrained trailing impression,
            // rather than freezing mobs or changing their actual movement.
            double blend = 1.0D - Math.exp(-elapsedSeconds / 0.075D);
            smoother.position = smoother.position.lerp(current, blend);
        }
        smoother.lastUpdateNanos = now;
        return smoother.position.subtract(current);
    }

    private static Vec3 predictForward(LivingEntity target, float partialTick, int leadTicks) {
        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer observer = minecraft.player;
        if (!ClientUtil.isUsingTimeErase || observer == null || target == null
                || target == observer || !target.isAlive()
                || target.level() != observer.level()
                || target instanceof StandEntity
                || (target instanceof KingCrimsonCloneEntity clone && clone.getPlayer() == observer)
                || target instanceof AbstractFish || target instanceof WaterAnimal) {
            return null;
        }

        Vec3 origin = target.getPosition(partialTick);
        Vec3 toTarget = origin.subtract(observer.getEyePosition(partialTick));
        double distanceSquared = toTarget.lengthSqr();
        if (distanceSquared < 0.01D || distanceSquared > 625.0D) return null;

        Vec3 view = observer.getViewVector(partialTick).normalize();
        Vec3 directionToTarget = toTarget.scale(1.0D / Math.sqrt(distanceSquared));
        // A forward cone approximating the player's visible field of view.
        if (view.dot(directionToTarget) < 0.45D) return null;

        Vec3 movement = target.getDeltaMovement();
        Vec3 horizontalMovement = new Vec3(movement.x, 0.0D, movement.z);
        double speed = horizontalMovement.length();
        Vec3 direction;
        if (speed > 0.015D) {
            direction = horizontalMovement.scale(1.0D / speed);
        } else {
            Vec3 gaze = target.getViewVector(partialTick);
            Vec3 horizontalGaze = new Vec3(gaze.x, 0.0D, gaze.z);
            double gazeLength = horizontalGaze.length();
            if (gazeLength < 1.0E-4D) return null;
            direction = horizontalGaze.scale(1.0D / gazeLength);
        }

        double leadDistance = speed > 0.015D
                ? Math.max(0.20D, Math.min(5.5D, speed * leadTicks))
                : 1.10D;
        Vec3 predicted = origin.add(direction.scale(leadDistance));

        if (target.onGround()) {
            int groundY = target.level().getHeight(
                    Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    net.minecraft.util.Mth.floor(predicted.x),
                    net.minecraft.util.Mth.floor(predicted.z)
            );
            if (Math.abs(groundY - origin.y) <= 3.0D) {
                predicted = new Vec3(predicted.x, groundY, predicted.z);
            }
        } else {
            double verticalLead = Math.max(-2.0D, Math.min(2.5D, movement.y * leadTicks));
            predicted = new Vec3(predicted.x, origin.y + verticalLead, predicted.z);
        }

        // Do not place the hologram inside a wall. Back the lead off until the
        // predicted entity box has a clear position, preserving the same path.
        for (int attempt = 0; attempt < 10; attempt++) {
            Vec3 offset = predicted.subtract(origin);
            if (target.level().noCollision(target, target.getBoundingBox().move(offset))) {
                return predicted;
            }
            leadDistance *= 0.78D;
            predicted = origin.add(direction.scale(leadDistance));
            if (target.onGround()) {
                int groundY = target.level().getHeight(
                        Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        net.minecraft.util.Mth.floor(predicted.x),
                        net.minecraft.util.Mth.floor(predicted.z)
                );
                predicted = new Vec3(predicted.x, groundY, predicted.z);
            }
        }
        return origin;
    }

    /**
     * Keep the immediate camera space clear. The exclusion accounts for each
     * mesh's visible radius, not just its center point, while leaving the entire
     * forward view available for debris at a readable distance.
     */
    private static boolean isInsideCameraClearZone(GroundFragment fragment, View view) {
        double distanceSquared = squaredHorizontalDistance(
                fragment.x, fragment.z, view.x, view.z);
        if (distanceSquared > 25.0D) return false;

        // Ground rubble under the player is allowed as long as its upper surface
        // stays safely below eye level. Only near fragments that can cross the
        // camera's sightline are suppressed.
        double topY = fragment.y
                + (getHighestMeshY(fragment.mesh) + 0.20F) * fragment.scale;
        return topY > view.y - 0.35D;
    }

    private static boolean isInView(double x, double y, double z, View view) {
        double dx = x - view.x;
        double dy = y - view.y;
        double dz = z - view.z;
        double lengthSquared = dx * dx + dy * dy + dz * dz;
        if (lengthSquared < 1.0E-5D) return true;
        double inverseLength = 1.0D / Math.sqrt(lengthSquared);
        double dot = (dx * view.lookX + dy * view.lookY + dz * view.lookZ) * inverseLength;
        return dot > -0.65D;
    }

    private static final class BFragmentPiece {
        final GroundFragment fragment;
        final int spawnTick;
        final int lifetimeTicks;

        BFragmentPiece(GroundFragment fragment, int spawnTick, int lifetimeTicks) {
            this.fragment = fragment;
            this.spawnTick = spawnTick;
            this.lifetimeTicks = lifetimeTicks;
        }
    }

    private static final class BFragmentPlacement {
        final float x, z, radius;

        BFragmentPlacement(float x, float z, float radius) {
            this.x = x;
            this.z = z;
            this.radius = radius;
        }
    }

    private static final class FragmentShard {
        final float startX, startY, startZ, endX, endY, endZ;
        final float scale, yaw, pitch, roll, lift;
        final BlockState material;
        final RockMesh mesh;
        FragmentShard(float startX, float startY, float startZ, float endX, float endY, float endZ,
                      float scale, float yaw, float pitch, float roll, float lift,
                      BlockState material, RockMesh mesh) {
            this.startX=startX; this.startY=startY; this.startZ=startZ;
            this.endX=endX; this.endY=endY; this.endZ=endZ;
            this.scale=scale; this.yaw=yaw; this.pitch=pitch; this.roll=roll; this.lift=lift;
            this.material=material; this.mesh=mesh;
        }
    }

    private static final class GroundFragment {
        final float x, y, z;
        final float scale, yaw, pitch, roll;
        final float hoverPhase, hoverAmplitude, footprint;
        final BlockState material;
        final RockMesh mesh;

        GroundFragment(float x, float y, float z,
                       float scale, float yaw, float pitch, float roll,
                       float hoverPhase, float hoverAmplitude, float footprint,
                       BlockState material, RockMesh mesh) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.scale = scale;
            this.yaw = yaw;
            this.pitch = pitch;
            this.roll = roll;
            this.hoverPhase = hoverPhase;
            this.hoverAmplitude = hoverAmplitude;
            this.footprint = footprint;
            this.material = material;
            this.mesh = mesh;
        }
    }

    private static final class View {
        final double x, y, z;
        final double lookX, lookY, lookZ;

        View(Camera camera) {
            Vec3 position = camera.getPosition();
            x = position.x;
            y = position.y;
            z = position.z;

            double yaw = Math.toRadians(camera.getYRot());
            double pitch = Math.toRadians(camera.getXRot());
            double horizontal = Math.cos(pitch);
            lookX = -Math.sin(yaw) * horizontal;
            lookY = -Math.sin(pitch);
            lookZ = Math.cos(yaw) * horizontal;
        }
    }

    private static final class PredictionSmoother {
        Vec3 position;
        long lastUpdateNanos;

        PredictionSmoother(Vec3 position, long lastUpdateNanos) {
            this.position = position;
            this.lastUpdateNanos = lastUpdateNanos;
        }
    }

    private static final class BlockSnapshot {
        final int x, y, z;
        final BlockState state;

        BlockSnapshot(int x, int y, int z, BlockState state) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
        }
    }

    private static final class BlockRecord {
        final int x, y, z;
        final BlockState state;
        final int packedLight;

        BlockRecord(ClientLevel level, BlockSnapshot snapshot) {
            x = snapshot.x;
            y = snapshot.y;
            z = snapshot.z;
            state = snapshot.state;
            packedLight = LevelRenderer.getLightColor(level, new BlockPos(x, y, z));
        }
    }

    private static final class WorldCrackSegment {
        final float startX;
        final float startZ;
        final float endX;
        final float endZ;
        final float halfWidth;
        final float lipHeight;
        final long seed;

        WorldCrackSegment(float startX, float startZ, float endX, float endZ,
                          float halfWidth, float lipHeight, long seed) {
            this.startX = startX;
            this.startZ = startZ;
            this.endX = endX;
            this.endZ = endZ;
            this.halfWidth = halfWidth;
            this.lipHeight = lipHeight;
            this.seed = seed;
        }
    }

    private static final class CrackPoint {
        final float x;
        final float z;

        CrackPoint(float x, float z) {
            this.x = x;
            this.z = z;
        }
    }

    private static final class CrackPath {
        final List<CrackPoint> points;
        final float halfWidth;
        final float lipHeight;

        CrackPath(List<CrackPoint> points, float halfWidth, float lipHeight) {
            this.points = points;
            this.halfWidth = halfWidth;
            this.lipHeight = lipHeight;
        }
    }

    private static final class GroundCrack {
        final BlockRecord record;
        final TextureAtlasSprite sprite;
        final float[] positions;
        final float[] uvs;
        final int[] colors;
        final float[] reveal;
        final int quadCount;

        GroundCrack(BlockRecord record, TextureAtlasSprite sprite,
                    float[] positions, float[] uvs, int[] colors,
                    float[] reveal, int quadCount) {
            this.record = record;
            this.sprite = sprite;
            this.positions = positions;
            this.uvs = uvs;
            this.colors = colors;
            this.reveal = reveal;
            this.quadCount = quadCount;
        }
    }

    /** Primitive-array mesh builder keeps the thousands of cracks lightweight. */
    private static final class CrackMeshBuilder {
        float[] positions = new float[384];
        float[] uvs = new float[256];
        int[] colors = new int[32];
        float[] reveal = new float[32];
        int quadCount;

        void addQuad(float[] a, float[] b, float[] c, float[] d,
                     int color, float revealAt) {
            ensureCapacity();
            int p = quadCount * 12;
            int t = quadCount * 8;
            putPoint(positions, p, a);
            putPoint(positions, p + 3, b);
            putPoint(positions, p + 6, c);
            putPoint(positions, p + 9, d);
            putUv(uvs, t, a);
            putUv(uvs, t + 2, b);
            putUv(uvs, t + 4, c);
            putUv(uvs, t + 6, d);
            colors[quadCount] = color;
            reveal[quadCount] = revealAt;
            quadCount++;
        }

        private static void putPoint(float[] target, int offset, float[] point) {
            target[offset] = point[0];
            target[offset + 1] = point[1];
            target[offset + 2] = point[2];
        }

        private static void putUv(float[] target, int offset, float[] point) {
            target[offset] = Math.max(0.0F, Math.min(1.0F, point[0])) * 16.0F;
            target[offset + 1] = Math.max(0.0F, Math.min(1.0F, point[2])) * 16.0F;
        }

        private void ensureCapacity() {
            if (quadCount * 12 + 12 > positions.length) {
                positions = Arrays.copyOf(positions, positions.length * 2);
                uvs = Arrays.copyOf(uvs, uvs.length * 2);
                colors = Arrays.copyOf(colors, colors.length * 2);
                reveal = Arrays.copyOf(reveal, reveal.length * 2);
            }
        }

        GroundCrack build(BlockRecord record, TextureAtlasSprite sprite) {
            return new GroundCrack(record, sprite,
                    Arrays.copyOf(positions, quadCount * 12),
                    Arrays.copyOf(uvs, quadCount * 8),
                    Arrays.copyOf(colors, quadCount),
                    Arrays.copyOf(reveal, quadCount),
                    quadCount);
        }
    }

    private static final class RockDentGeometry {
        final float[][] vertices;
        final int[][] faces;
        final RockCrack[] cracks;

        RockDentGeometry(float[][] vertices, int[][] faces, RockCrack[] cracks) {
            this.vertices = vertices;
            this.faces = faces;
            this.cracks = cracks;
        }
    }

    private static final class RockCrack {
        final float[] start;
        final float[] end;
        final float nx, ny, nz;
        final float width;

        RockCrack(float[] start, float[] end, float nx, float ny, float nz, float width) {
            this.start = start;
            this.end = end;
            this.nx = nx;
            this.ny = ny;
            this.nz = nz;
            this.width = width;
        }
    }

    private static final class RockMesh {
        final float[][] vertices;
        final int[][] faces;
        final RockCrack[] cracks;

        RockMesh(float[][] vertices, int[][] faces, RockCrack[] cracks) {
            this.vertices = vertices;
            this.faces = faces;
            this.cracks = cracks;
        }
    }

    private static final class Rock {
        final float x, y, z;
        final float directionX, directionZ;
        final float radialTravel, emergenceHeight;
        final float scale;
        final int spawnDelay, emergenceTicks;
        final float yaw, pitch, yawSpeed, pitchSpeed, roll, rollSpeed;
        final float hoverPhase, hoverAmplitude;
        final RockMesh mesh;

        Rock(float x, float y, float z,
             float directionX, float directionZ,
             float radialTravel, float emergenceHeight,
             float scale, int spawnDelay, int emergenceTicks,
             float yaw, float pitch, float yawSpeed, float pitchSpeed,
             float roll, float rollSpeed,
             float hoverPhase, float hoverAmplitude, RockMesh mesh) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.directionX = directionX;
            this.directionZ = directionZ;
            this.radialTravel = radialTravel;
            this.emergenceHeight = emergenceHeight;
            this.scale = scale;
            this.spawnDelay = spawnDelay;
            this.emergenceTicks = emergenceTicks;
            this.yaw = yaw;
            this.pitch = pitch;
            this.yawSpeed = yawSpeed;
            this.pitchSpeed = pitchSpeed;
            this.roll = roll;
            this.rollSpeed = rollSpeed;
            this.hoverPhase = hoverPhase;
            this.hoverAmplitude = hoverAmplitude;
            this.mesh = mesh;
        }
    }
}
