package net.hydra.jojomod.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.hydra.jojomod.Roundabout;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.phys.Vec3;

/**
 * Dense, soft-edged magenta fire close to King Crimson's silhouette.
 *
 * The effect is a continuous billowing mantle with a turbulent alpha texture.
 * It deliberately avoids pointed flame cones, triangular ribbons and distant
 * rings. It is rendered before entity models, so the player remains in front
 * of the fire instead of having the effect painted across the camera view.
 */
public final class TimeEraseAuraRenderer {
    private static final ResourceLocation FLAME_TEXTURE =
            new ResourceLocation(Roundabout.MOD_ID, "textures/misc/time_erase_flame.png");
    private static final RenderType AURA_RENDER_TYPE =
            RenderType.entityTranslucentEmissive(FLAME_TEXTURE);

    private static final int ANGULAR_SEGMENTS = 112;
    private static final float[] HEIGHT_STEPS = {
            0.0F, 0.055F, 0.11F, 0.17F, 0.23F, 0.29F,
            0.36F, 0.43F, 0.50F, 0.57F, 0.64F, 0.71F,
            0.78F, 0.84F, 0.90F, 0.95F, 1.0F
    };

    private TimeEraseAuraRenderer() {}

    public static void render(PoseStack poseStack, MultiBufferSource.BufferSource buffer,
                              Camera camera, float partialTick) {
        if (!TimeEraseFractureEffect.isTimeEraseAuraActive()) return;

        Minecraft minecraft = Minecraft.getInstance();
        LocalPlayer player = minecraft.player;
        if (player == null || player.isRemoved() || player.isInvisible() || player.isSpectator()) {
            return;
        }

        // First person stays completely clear. In third person, the aura is
        // drawn in the world pass before entity models, so the player occludes it.
        if (minecraft.options.getCameraType().isFirstPerson()) {
            return;
        }

        Vec3 playerPosition = player.getPosition(partialTick);
        Vec3 cameraPosition = camera.getPosition();
        double cameraX = cameraPosition.x - playerPosition.x;
        double cameraZ = cameraPosition.z - playerPosition.z;
        double cameraLength = Math.sqrt(cameraX * cameraX + cameraZ * cameraZ);
        if (cameraLength < 0.001D) return;
        cameraX /= cameraLength;
        cameraZ /= cameraLength;

        float age = player.tickCount + partialTick;
        float phase = age * 0.13F;
        float pulse = 0.985F + 0.015F * (float) Math.sin(age * 0.11F);

        poseStack.pushPose();
        try {
            poseStack.translate(
                    playerPosition.x - cameraPosition.x,
                    playerPosition.y - cameraPosition.y,
                    playerPosition.z - cameraPosition.z
            );

            VertexConsumer flame = buffer.getBuffer(AURA_RENDER_TYPE);
            PoseStack.Pose pose = poseStack.last();

            // Outer soft haze hugs the outline instead of making a far-away ring.
            drawFlameMantle(flame, pose, phase - 0.42F, pulse,
                    1.15F, 0.34F, cameraX, cameraZ,
                    226, 0, 64, 255, 40, 128);

            // Dense central body produces the bright pink-red fire seen in the reference.
            drawFlameMantle(flame, pose, phase, pulse,
                    1.00F, 0.57F, cameraX, cameraZ,
                    255, 18, 82, 255, 84, 166);

            // Small inner glow makes the fire feel luminous without covering the model.
            drawFlameMantle(flame, pose, phase + 0.63F, pulse,
                    0.88F, 0.14F, cameraX, cameraZ,
                    255, 42, 116, 255, 118, 190);
        } finally {
            poseStack.popPose();
        }
    }

    private static void drawFlameMantle(VertexConsumer consumer, PoseStack.Pose pose,
                                        float phase, float pulse, float radiusScale,
                                        float layerAlpha, double cameraX, double cameraZ,
                                        int baseR, int baseG, int baseB,
                                        int tipR, int tipG, int tipB) {
        float[][] points = new float[4][11];

        for (int segment = 0; segment < ANGULAR_SEGMENTS; segment++) {
            float theta0 = (float) (Math.PI * 2.0D * segment / ANGULAR_SEGMENTS);
            float theta1 = (float) (Math.PI * 2.0D * (segment + 1) / ANGULAR_SEGMENTS);
            float midAngle = (theta0 + theta1) * 0.5F;
            double towardCamera = Math.cos(midAngle) * cameraX + Math.sin(midAngle) * cameraZ;
            // Keep only the far side: flames stay behind the player instead of washing over them.
            if (towardCamera > 0.12D) continue;

            for (int band = 0; band < HEIGHT_STEPS.length - 1; band++) {
                float lower = HEIGHT_STEPS[band];
                float upper = HEIGHT_STEPS[band + 1];

                samplePoint(theta0, lower, phase, pulse, radiusScale, layerAlpha,
                        baseR, baseG, baseB, tipR, tipG, tipB, points[0]);
                samplePoint(theta0, upper, phase, pulse, radiusScale, layerAlpha,
                        baseR, baseG, baseB, tipR, tipG, tipB, points[1]);
                samplePoint(theta1, upper, phase, pulse, radiusScale, layerAlpha,
                        baseR, baseG, baseB, tipR, tipG, tipB, points[2]);
                samplePoint(theta1, lower, phase, pulse, radiusScale, layerAlpha,
                        baseR, baseG, baseB, tipR, tipG, tipB, points[3]);

                emitVertex(consumer, pose, points[0]);
                emitVertex(consumer, pose, points[1]);
                emitVertex(consumer, pose, points[2]);
                emitVertex(consumer, pose, points[0]);
                emitVertex(consumer, pose, points[2]);
                emitVertex(consumer, pose, points[3]);
            }
        }
    }

    /**
     * Point layout: x, y, z, u, v, alpha, normalX, normalZ, red, green, blue.
     * Low-frequency billows gently deform the mantle; the generated turbulent
     * alpha texture provides the irregular, fuzzy fire edge (not polygon peaks).
     */
    private static void samplePoint(float angle, float heightFraction, float phase,
                                    float pulse, float radiusScale, float layerAlpha,
                                    int baseR, int baseG, int baseB,
                                    int tipR, int tipG, int tipB, float[] out) {
        float h = heightFraction;

        float broadWave = (float) Math.sin(angle * 2.8F + phase * 0.48F);
        float mediumWave = (float) Math.sin(angle * 5.2F - phase * 0.72F + h * 1.7F);
        float softWave = (float) Math.sin(angle * 8.4F + phase * 0.91F - h * 2.3F);

        // A rounded, uneven top edge: no long pointed peaks or triangle-shaped flames.
        float top = 2.12F
                + broadWave * 0.105F
                + mediumWave * 0.045F
                + softWave * 0.018F;

        // Small height-dependent curls make the whole fire flow rather than rotate as a ring.
        float curl = (float) Math.sin(h * 3.2F + phase * 0.65F + angle * 3.1F) * 0.038F
                + (float) Math.sin(h * 6.1F - phase * 0.52F + angle * 6.7F) * 0.012F;
        float flowingAngle = angle + curl;

        // Keep the fire close to the body: about half a block radius, with soft billows.
        float verticalBulge = (float) Math.sin(Math.PI * h);
        float radialBillow = (float) Math.sin(angle * 3.4F + phase * 0.58F + h * 1.2F);
        float flameFlow = (float) Math.sin(angle * 5.7F + phase * 0.92F - h * 2.0F);
        float radius = 0.365F
                + verticalBulge * 0.035F
                + radialBillow * 0.016F
                + flameFlow * 0.008F;

        float radiusX = radius * radiusScale * pulse;
        float radiusZ = radius * 0.86F * radiusScale * pulse;
        float y = 0.025F + top * h;

        float bottomFade = smoothStep(0.0F, 0.075F, h);
        float topFade = 1.0F - smoothStep(0.91F, 1.0F, h) * 0.52F;
        float alpha = layerAlpha * bottomFade * topFade
                * (0.90F - 0.16F * h);

        float colourBlend = smoothStep(0.16F, 0.98F, h);
        float textureU = angle / (float) (Math.PI * 2.0D) + phase * 0.018F;
        textureU -= (float) Math.floor(textureU);
        float textureV = clamp01(h * 1.04F - phase * 0.003F);

        out[0] = (float) Math.cos(flowingAngle) * radiusX;
        out[1] = y;
        out[2] = (float) Math.sin(flowingAngle) * radiusZ;
        out[3] = textureU;
        out[4] = textureV;
        out[5] = clamp01(alpha);
        out[6] = (float) Math.cos(flowingAngle);
        out[7] = (float) Math.sin(flowingAngle);
        out[8] = baseR + (tipR - baseR) * colourBlend;
        out[9] = baseG + (tipG - baseG) * colourBlend;
        out[10] = baseB + (tipB - baseB) * colourBlend;
    }

    private static float smoothStep(float edge0, float edge1, float value) {
        float t = clamp01((value - edge0) / (edge1 - edge0));
        return t * t * (3.0F - 2.0F * t);
    }

    private static float clamp01(float value) {
        return Math.max(0.0F, Math.min(1.0F, value));
    }

    private static void emitVertex(VertexConsumer consumer, PoseStack.Pose pose, float[] point) {
        int alpha = Math.max(0, Math.min(255, Math.round(point[5] * 255.0F)));
        int red = Math.max(0, Math.min(255, Math.round(point[8])));
        int green = Math.max(0, Math.min(255, Math.round(point[9])));
        int blue = Math.max(0, Math.min(255, Math.round(point[10])));

        consumer.vertex(pose.pose(), point[0], point[1], point[2])
                .color(red, green, blue, alpha)
                .uv(point[3], point[4])
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), point[6], 0.0F, point[7])
                .endVertex();
    }
}
