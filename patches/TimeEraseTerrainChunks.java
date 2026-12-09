package net.hydra.jojomod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Random;
import java.util.Set;

/**
 * Builds and animates eighteen client-side pieces of the existing terrain.
 *
 * Only blocks belonging to each captured terrain patch are rendered while the
 * normal world is hidden. No world block, entity, collision shape or server
 * state is changed. The older rock/debris cascades are deliberately not called.
 */
public final class TimeEraseTerrainChunks {
    private static final float SHOW_START_TICK = 25.0F;       // 1.25 s
    private static final float DEPARTURE_START_TICK = 26.0F; // 1.30 s
    private static final float DEPARTURE_END_TICK = 68.0F;   // 3.40 s
    private static final float DISSOLVE_START_TICK = 50.0F;  // 2.50 s
    private static final float DISSOLVE_END_TICK = 68.0F;    // 3.40 s

    private static final int GROUND_DEPTH = 3;
    private static final int MAX_BLOCKS_PER_CHUNK = 600;
    private static final int MAX_TREES_PER_CHUNK = 2;
    private static final int TREE_CAPTURE_RADIUS = 7;
    private static final int TREE_CAPTURE_HEIGHT = 40;

    /*
     * Coordinates are (forward, player's-right). The exact right-hand position
     * is intentionally left empty; the remaining pieces occupy irregular front,
     * back and diagonal positions rather than a circular ring.
     */
    private static final float[][] OFFSETS = {
            {10.5F, -5.8F},
            {14.0F, -10.5F},
            {6.0F, -0.5F},
            {0.5F, -10.5F},
            {-6.0F, -4.5F},
            {-13.0F, -10.0F},
            {-12.0F, -1.4F},
            {-6.0F, 6.5F},
            {11.0F, 6.0F},
            {17.0F, -2.0F},
            {-17.0F, 7.5F},
            {3.5F, 13.0F},
            {19.0F, -7.0F},
            {21.0F, 3.5F},
            {-20.0F, -6.5F},
            {-3.0F, 15.0F},
            {8.5F, -15.0F},
            {-20.0F, 11.0F}
    };

    private static final List<TerrainChunk> CHUNKS = new ArrayList<>(OFFSETS.length);

    private TimeEraseTerrainChunks() {}

    public static void capture(ClientLevel level, LocalPlayer player) {
        CHUNKS.clear();
        if (level == null || player == null) return;

        double yaw = Math.toRadians(player.getYRot());
        double forwardX = -Math.sin(yaw);
        double forwardZ = Math.cos(yaw);
        double rightX = Math.cos(yaw);
        double rightZ = Math.sin(yaw);

        // ClientLevel has no world-seed accessor in 1.20.1; use a stable local seed.
        long playerSeed = (((long) Math.floor(player.getX())) * 0x9E3779B97F4A7C15L)
                ^ (((long) Math.floor(player.getZ())) * 0xC2B2AE3D27D4EB4FL)
                ^ player.getUUID().getMostSignificantBits()
                ^ player.getUUID().getLeastSignificantBits();

        for (int i = 0; i < OFFSETS.length; i++) {
            float forward = OFFSETS[i][0];
            float side = OFFSETS[i][1];
            int requestedX = (int) Math.floor(player.getX()
                    + forwardX * forward + rightX * side);
            int requestedZ = (int) Math.floor(player.getZ()
                    + forwardZ * forward + rightZ * side);

            long seed = mixSeed(playerSeed ^ (0x4B435F5445525241L + i * 0x9E3779B97F4A7C15L));
            TerrainChunk chunk = captureOne(level, player, requestedX, requestedZ, seed,
                    forwardX, forwardZ, rightX, rightZ);
            if (chunk != null && !chunk.blocks.isEmpty()) CHUNKS.add(chunk);
        }
    }

    private static TerrainChunk captureOne(ClientLevel level, LocalPlayer player,
                                           int requestedX, int requestedZ, long seed,
                                           double forwardX, double forwardZ,
                                           double rightX, double rightZ) {
        int[] anchor = findNearbyGround(level, player, requestedX, requestedZ,
                forwardX, forwardZ, rightX, rightZ);
        if (anchor == null) return null;

        int originX = anchor[0];
        int originY = anchor[1];
        int originZ = anchor[2];

        Random random = new Random(seed);
        float radiusX = 2.45F + random.nextFloat() * 0.34F;
        float radiusZ = 2.15F + random.nextFloat() * 0.34F;
        LinkedHashMap<Long, ChunkBlock> blocks = new LinkedHashMap<>();
        List<TreeRoot> roots = new ArrayList<>(4);

        int scanX = (int) Math.ceil(radiusX + 0.5F);
        int scanZ = (int) Math.ceil(radiusZ + 0.5F);
        BlockPos.MutableBlockPos mutable = new BlockPos.MutableBlockPos();

        // Capture the naturally uneven upper terrain and three real block layers beneath it.
        for (int dx = -scanX; dx <= scanX; dx++) {
            for (int dz = -scanZ; dz <= scanZ; dz++) {
                int x = originX + dx;
                int z = originZ + dz;
                float nx = dx / radiusX;
                float nz = dz / radiusZ;
                float normalized = nx * nx + nz * nz;
                float edgeNoise = 0.82F + hashUnit(seed ^ (x * 73428767L) ^ (z * 912931L)) * 0.30F;
                if (normalized > edgeNoise) continue;

                int surfaceY = findTerrainSurfaceY(level, x, z);
                if (surfaceY == Integer.MIN_VALUE) continue;

                for (int y = Math.max(level.getMinBuildHeight(), surfaceY - GROUND_DEPTH + 1);
                     y <= surfaceY; y++) {
                    mutable.set(x, y, z);
                    BlockState state = level.getBlockState(mutable);
                    addBlock(level, blocks, x, y, z, state);
                }

                // A tree belongs to this terrain chunk only when its first trunk
                // block grows directly from the captured surface. This avoids
                // treating raised branches as additional independent trees.
                mutable.set(x, surfaceY + 1, z);
                BlockState firstTreeBlock = level.getBlockState(mutable);
                if (firstTreeBlock.is(BlockTags.LOGS)) {
                    roots.add(new TreeRoot(x, surfaceY + 1, z));
                }
            }
        }

        // Bring each selected tree's trunk and canopy along as one part of the same fragment.
        roots.sort((a, b) -> {
            int adx = a.x - originX;
            int adz = a.z - originZ;
            int bdx = b.x - originX;
            int bdz = b.z - originZ;
            return Integer.compare(adx * adx + adz * adz, bdx * bdx + bdz * bdz);
        });

        Set<Long> capturedRoots = new HashSet<>();
        int treeCount = 0;
        for (TreeRoot root : roots) {
            long rootKey = BlockPos.asLong(root.x, root.y, root.z);
            if (!capturedRoots.add(rootKey)) continue;
            if (treeCount >= MAX_TREES_PER_CHUNK || blocks.size() >= MAX_BLOCKS_PER_CHUNK) break;
            treeCount++;

            for (int dx = -TREE_CAPTURE_RADIUS; dx <= TREE_CAPTURE_RADIUS; dx++) {
                for (int dz = -TREE_CAPTURE_RADIUS; dz <= TREE_CAPTURE_RADIUS; dz++) {
                    if (dx * dx + dz * dz > TREE_CAPTURE_RADIUS * TREE_CAPTURE_RADIUS) continue;
                    int x = root.x + dx;
                    int z = root.z + dz;
                    for (int y = root.y; y <= Math.min(root.y + TREE_CAPTURE_HEIGHT,
                            level.getMaxBuildHeight() - 1); y++) {
                        mutable.set(x, y, z);
                        BlockState state = level.getBlockState(mutable);
                        if (state.is(BlockTags.LOGS) || state.is(BlockTags.LEAVES)) {
                            addBlock(level, blocks, x, y, z, state);
                            if (blocks.size() >= MAX_BLOCKS_PER_CHUNK) break;
                        }
                    }
                    if (blocks.size() >= MAX_BLOCKS_PER_CHUNK) break;
                }
                if (blocks.size() >= MAX_BLOCKS_PER_CHUNK) break;
            }
        }

        if (blocks.size() < 8) return null;

        List<ChunkBlock> captured = new ArrayList<>(blocks.values());
        double dx = originX + 0.5D - player.getX();
        double dz = originZ + 0.5D - player.getZ();
        double distance = Math.sqrt(dx * dx + dz * dz);
        if (distance < 0.001D) return null;

        float yawTurn = (random.nextFloat() - 0.5F) * 8.0F;
        float pitchTurn = (random.nextFloat() - 0.5F) * 2.2F;
        float rollTurn = (random.nextFloat() - 0.5F) * 2.2F;
        float travel = 8.5F + random.nextFloat() * 2.5F;
        float verticalDrift = (random.nextFloat() - 0.5F) * 0.34F;
        float startYaw = (random.nextFloat() - 0.5F) * 12.0F;

        return new TerrainChunk(originX, originY, originZ,
                (float) (dx / distance), (float) (dz / distance),
                travel, verticalDrift, startYaw, yawTurn, pitchTurn, rollTurn,
                seed, captured);
    }

    private static int[] findNearbyGround(ClientLevel level, LocalPlayer player,
                                          int requestedX, int requestedZ,
                                          double forwardX, double forwardZ,
                                          double rightX, double rightZ) {
        int bestX = 0, bestY = Integer.MIN_VALUE, bestZ = 0;
        int bestDistance = Integer.MAX_VALUE;

        for (int radius = 0; radius <= 4; radius++) {
            for (int dx = -radius; dx <= radius; dx++) {
                for (int dz = -radius; dz <= radius; dz++) {
                    if (radius > 0 && Math.max(Math.abs(dx), Math.abs(dz)) != radius) continue;
                    int x = requestedX + dx;
                    int z = requestedZ + dz;

                    // Leave the direct-right sector empty, but retain the front-right
                    // and back-right diagonal fragments so the pieces still surround the player.
                    double px = x + 0.5D - player.getX();
                    double pz = z + 0.5D - player.getZ();
                    double forwardDistance = px * forwardX + pz * forwardZ;
                    double lateral = px * rightX + pz * rightZ;
                    if (Math.abs(forwardDistance) < 2.5D && lateral > 0.0D) continue;

                    int surfaceY = findTerrainSurfaceY(level, x, z);
                    if (surfaceY == Integer.MIN_VALUE) continue;
                    int distance = dx * dx + dz * dz;
                    if (distance < bestDistance) {
                        bestDistance = distance;
                        bestX = x;
                        bestY = surfaceY;
                        bestZ = z;
                    }
                }
            }
            if (bestY != Integer.MIN_VALUE) break;
        }

        return bestY == Integer.MIN_VALUE ? null : new int[]{bestX, bestY, bestZ};
    }

    private static int findTerrainSurfaceY(ClientLevel level, int x, int z) {
        int topY = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        for (int y = topY; y >= level.getMinBuildHeight(); y--) {
            BlockPos pos = new BlockPos(x, y, z);
            BlockState state = level.getBlockState(pos);
            if (state.isAir()
                    || !state.getFluidState().isEmpty()
                    || state.getRenderShape() != RenderShape.MODEL
                    || state.is(BlockTags.LEAVES)
                    || state.is(BlockTags.LOGS)
                    || !state.isSolidRender(level, pos)) {
                continue;
            }
            return y;
        }
        return Integer.MIN_VALUE;
    }

    private static void addBlock(ClientLevel level, LinkedHashMap<Long, ChunkBlock> target,
                                 int x, int y, int z, BlockState state) {
        if (target.size() >= MAX_BLOCKS_PER_CHUNK
                || state.isAir()
                || !state.getFluidState().isEmpty()
                || state.getRenderShape() != RenderShape.MODEL) {
            return;
        }
        long key = BlockPos.asLong(x, y, z);
        if (target.containsKey(key)) return;
        int light = LevelRenderer.getLightColor(level, new BlockPos(x, y, z));
        target.put(key, new ChunkBlock(x, y, z, state, light));
    }

    public static void render(PoseStack poseStack, MultiBufferSource.BufferSource buffer,
                              Camera camera, float currentTick) {
        if (CHUNKS.isEmpty() || currentTick < SHOW_START_TICK) return;

        Minecraft minecraft = Minecraft.getInstance();
        BlockRenderDispatcher dispatcher = minecraft.getBlockRenderer();
        Vec3 cameraPosition = camera.getPosition();

        float detach = smoothstep((currentTick - 25.0F) / 2.0F);
        float departure = smoothstep((currentTick - DEPARTURE_START_TICK)
                / (DEPARTURE_END_TICK - DEPARTURE_START_TICK));
        float fade = smoothstep((currentTick - DISSOLVE_START_TICK)
                / (DISSOLVE_END_TICK - DISSOLVE_START_TICK));
        float alpha = 1.0F - fade;

        // During the final phase every fragment uses one shared opacity value.
        // This replaces the old per-block hash removal that made chunks crumble
        // into scattered individual blocks.
        MultiBufferSource renderSource = alpha < 0.999F
                ? renderType -> new AlphaVertexConsumer(
                        buffer.getBuffer(RenderType.translucent()), alpha)
                : buffer;

        for (TerrainChunk chunk : CHUNKS) {
            double moveX = chunk.directionX * chunk.travel * departure;
            double moveZ = chunk.directionZ * chunk.travel * departure;
            double moveY = 0.015D + detach * 0.14D
                    + Math.sin(departure * Math.PI) * 0.12D
                    + chunk.verticalDrift * departure;

            poseStack.pushPose();
            try {
                poseStack.translate(
                        chunk.originX + moveX - cameraPosition.x,
                        chunk.originY + moveY - cameraPosition.y,
                        chunk.originZ + moveZ - cameraPosition.z
                );
                // Rotate around the terrain chunk's ground-level centre, keeping
                // its tree trunks and leaves attached to the same moving mesh.
                poseStack.translate(0.5D, 0.0D, 0.5D);
                poseStack.mulPose(Axis.YP.rotationDegrees(
                        chunk.startYaw + chunk.yawTurn * departure));
                poseStack.mulPose(Axis.XP.rotationDegrees(chunk.pitchTurn * departure));
                poseStack.mulPose(Axis.ZP.rotationDegrees(chunk.rollTurn * departure));
                poseStack.translate(-0.5D, 0.0D, -0.5D);

                for (ChunkBlock block : chunk.blocks) {
                    poseStack.pushPose();
                    try {
                        poseStack.translate(
                                block.x - chunk.originX,
                                block.y - chunk.originY,
                                block.z - chunk.originZ
                        );
                        dispatcher.renderSingleBlock(
                                block.state, poseStack, renderSource,
                                block.packedLight, OverlayTexture.NO_OVERLAY
                        );
                    } finally {
                        poseStack.popPose();
                    }
                }
            } finally {
                poseStack.popPose();
            }
        }

        // Flush the normal block model layers generated by the captured terrain meshes.
        buffer.endBatch();
    }

    public static void reset() {
        CHUNKS.clear();
    }

    private static float smoothstep(float value) {
        float t = Math.max(0.0F, Math.min(1.0F, value));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float hashUnit(long value) {
        long hash = mixSeed(value);
        return (hash & 0x7fffffffL) / (float) Integer.MAX_VALUE;
    }

    private static long mixSeed(long value) {
        value ^= value >>> 30;
        value *= 0xBF58476D1CE4E5B9L;
        value ^= value >>> 27;
        value *= 0x94D049BB133111EBL;
        value ^= value >>> 31;
        return value;
    }

    private static final class AlphaVertexConsumer implements VertexConsumer {
        private final VertexConsumer delegate;
        private final float alpha;

        AlphaVertexConsumer(VertexConsumer delegate, float alpha) {
            this.delegate = delegate;
            this.alpha = Math.max(0.0F, Math.min(1.0F, alpha));
        }

        private int scaleAlpha(int value) {
            return Math.max(0, Math.min(255, Math.round(value * alpha)));
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            delegate.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int red, int green, int blue, int sourceAlpha) {
            delegate.color(red, green, blue, scaleAlpha(sourceAlpha));
            return this;
        }

        @Override
        public VertexConsumer uv(float u, float v) {
            delegate.uv(u, v);
            return this;
        }

        @Override
        public VertexConsumer overlayCoords(int u, int v) {
            delegate.overlayCoords(u, v);
            return this;
        }

        @Override
        public VertexConsumer uv2(int u, int v) {
            delegate.uv2(u, v);
            return this;
        }

        @Override
        public VertexConsumer normal(float x, float y, float z) {
            delegate.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            delegate.endVertex();
        }

        @Override
        public void defaultColor(int red, int green, int blue, int sourceAlpha) {
            delegate.defaultColor(red, green, blue, scaleAlpha(sourceAlpha));
        }

        @Override
        public void unsetDefaultColor() {
            delegate.unsetDefaultColor();
        }
    }

    private static final class TreeRoot {
        final int x, y, z;
        TreeRoot(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    private static final class ChunkBlock {
        final int x, y, z;
        final BlockState state;
        final int packedLight;
        ChunkBlock(int x, int y, int z, BlockState state, int packedLight) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.state = state;
            this.packedLight = packedLight;
        }
    }

    private static final class TerrainChunk {
        final int originX, originY, originZ;
        final float directionX, directionZ;
        final float travel, verticalDrift;
        final float startYaw, yawTurn, pitchTurn, rollTurn;
        final long seed;
        final List<ChunkBlock> blocks;

        TerrainChunk(int originX, int originY, int originZ,
                     float directionX, float directionZ,
                     float travel, float verticalDrift,
                     float startYaw, float yawTurn, float pitchTurn, float rollTurn,
                     long seed, List<ChunkBlock> blocks) {
            this.originX = originX;
            this.originY = originY;
            this.originZ = originZ;
            this.directionX = directionX;
            this.directionZ = directionZ;
            this.travel = travel;
            this.verticalDrift = verticalDrift;
            this.startYaw = startYaw;
            this.yawTurn = yawTurn;
            this.pitchTurn = pitchTurn;
            this.rollTurn = rollTurn;
            this.seed = seed;
            this.blocks = blocks;
        }
    }
}
