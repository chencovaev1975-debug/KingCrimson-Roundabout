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
 * A soft, continuous magenta flame aura for King Crimson during Time Erase.
 * Only the half of the shell facing away from the camera is drawn, leaving
 * the player's visible silhouette clear. The aura is omitted in first person.
 */
public final class TimeEraseAuraRenderer {
    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation(Roundabout.MOD_ID, "textures/misc/flat_white.png");
    private static final RenderType AURA_RENDER_TYPE =
            RenderType.entityTranslucentEmissive(WHITE_TEXTURE);

    private static final int ANGULAR_SEGMENTS = 88;
    private static final float[] HEIGHT_STEPS = {
            0.0F, 0.10F, 0.21F, 0.33F, 0.46F, 0.59F, 0.71F, 0.82F, 0.92F, 1.0F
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

        // Never put the local player's aura over the first-person view.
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
        float phase = age * 0.105F;
        float pulse = 0.98F + 0.02F * (float) Math.sin(age * 0.14F);

        poseStack.pushPose();
        try {
            poseStack.translate(
                    playerPosition.x - cameraPosition.x,
                    playerPosition.y - cameraPosition.y,
                    playerPosition.z - cameraPosition.z
            );

            VertexConsumer flame = buffer.getBuffer(AURA_RENDER_TYPE);
            PoseStack.Pose pose = poseStack.last();

            // Dim outer haze provides a soft edge without forming an opaque wall.
            drawFlameShell(flame, pose, phase - 0.38F, pulse * 1.10F,
                    0.13F, cameraX, cameraZ,
                    170, 0, 62, 255, 18, 110);

            // Main fire is brighter, but deliberately translucent and behind the player.
            drawFlameShell(flame, pose, phase, pulse,
                    0.23F, cameraX, cameraZ,
                    220, 0, 80, 255, 42, 158);
        } finally {
            poseStack.popPose();
        }
    }

    private static void drawFlameShell(VertexConsumer consumer, PoseStack.Pose pose,
                                       float phase, float pulse, float layerAlpha,
                                       double cameraX, double cameraZ,
                                       int baseR, int baseG, int baseB,
                                       int tipR, int tipG, int tipB) {
        float[][] points = new float[4][11];

        for (int segment = 0; segment < ANGULAR_SEGMENTS; segment++) {
            float theta0 = (float) (Math.PI * 2.0D * segment / ANGULAR_SEGMENTS);
            float theta1 = (float) (Math.PI * 2.0D * (segment + 1) / ANGULAR_SEGMENTS);

            // Suppress the camera-facing half of the aura; the player's body stays unobstructed.
            float midAngle = (theta0 + theta1) * 0.5F;
            double towardCamera = Math.cos(midAngle) * cameraX + Math.sin(midAngle) * cameraZ;
            if (towardCamera > 0.12D) continue;

            for (int band = 0; band < HEIGHT_STEPS.length - 1; band++) {
                float lower = HEIGHT_STEPS[band];
                float upper = HEIGHT_STEPS[band + 1];

                samplePoint(theta0, lower, phase, pulse, layerAlpha,
                        baseR, baseG, baseB, tipR, tipG, tipB, points[0]);
                samplePoint(theta0, upper, phase, pulse, layerAlpha,
                        baseR, baseG, baseB, tipR, tipG, tipB, points[1]);
                samplePoint(theta1, upper, phase, pulse, layerAlpha,
                        baseR, baseG, baseB, tipR, tipG, tipB, points[2]);
                samplePoint(theta1, lower, phase, pulse, layerAlpha,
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
     * Five broad tongues make the upper contour rise and curl as connected flame,
     * rather than creating dozens of narrow vertical spikes.
     */
    private static void samplePoint(float angle, float heightFraction, float phase,
                                    float pulse, float layerAlpha,
                                    int baseR, int baseG, int baseB,
                                    int tipR, int tipG, int tipB, float[] out) {
        float h = heightFraction;
        float broad = 0.5F + 0.5F * (float) Math.sin(angle * 5.0F + phase * 0.78F);
        float broadSecondary = 0.5F + 0.5F * (float) Math.sin(angle * 3.0F - phase * 0.52F + 1.1F);
        float tongue = powPositive(broad, 1.35F);
        float upperEdge = 2.02F + tongue * 0.52F
                + powPositive(broadSecondary, 2.0F) * 0.13F
                + (float) Math.sin(angle * 2.0F + phase * 0.4F) * 0.035F;

        // Height-dependent angular drift gives broad tongues a gentle flame curl.
        float curl = (float) Math.sin(h * 2.8F + phase * 0.65F)
                * (float) Math.sin(angle * 5.0F + phase) * 0.105F;
        float flowingAngle = angle + curl;

        float body = (float) Math.sin(Math.PI * h);
        float radialWave = (float) Math.sin(angle * 3.0F + phase * 0.55F + h);
        float flameBand = powPositive(
                0.5F + 0.5F * (float) Math.sin(angle * 5.0F + phase + h * 1.15F), 1.5F);

        float upperFade = smoothStep(0.20F, 0.78F, h);
        float radius = 0.68F + body * 0.15F
                + radialWave * 0.025F
                + flameBand * upperFade * 0.075F;
        float radiusX = radius * pulse;
        float radiusZ = radius * 0.84F * pulse;

        float y = 0.035F + upperEdge * h;
        float edgeFade = 1.0F - smoothStep(0.91F, 1.0F, h) * 0.60F;
        float baseFade = smoothStep(0.0F, 0.13F, h);
        float alpha = layerAlpha * edgeFade * baseFade
                * (0.50F + flameBand * 0.50F);

        float colourBlend = smoothStep(0.15F, 0.98F, h);
        out[0] = (float) Math.cos(flowingAngle) * radiusX;
        out[1] = y;
        out[2] = (float) Math.sin(flowingAngle) * radiusZ;
        out[3] = angle / (float) (Math.PI * 2.0D);
        out[4] = h;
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

    private static float powPositive(float value, float exponent) {
        return (float) Math.pow(Math.max(0.0F, value), exponent);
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
