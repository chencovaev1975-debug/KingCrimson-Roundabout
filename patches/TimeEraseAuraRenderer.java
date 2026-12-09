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
 * Draws a continuous, animated magenta flame shell around the local player
 * during King Crimson's Time Erase. This is deliberately mesh-based: there
 * are no rods, beams, orbiting sticks, or detached particle streaks.
 *
 * The shell is built from connected translucent surface quads. Broad irregular
 * flame tongues deform its upper edge and sides every frame, while three
 * softly offset layers create the saturated pink-red glow seen in the reference.
 */
public final class TimeEraseAuraRenderer {
    private static final ResourceLocation WHITE_TEXTURE =
            new ResourceLocation(Roundabout.MOD_ID, "textures/misc/flat_white.png");
    private static final RenderType AURA_RENDER_TYPE =
            RenderType.entityTranslucentEmissive(WHITE_TEXTURE);

    private static final int ANGULAR_SEGMENTS = 80;
    private static final float[] HEIGHT_STEPS = {
            0.015F, 0.16F, 0.34F, 0.54F, 0.74F, 0.90F, 1.0F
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

        Vec3 playerPosition = player.getPosition(partialTick);
        Vec3 cameraPosition = camera.getPosition();
        float age = player.tickCount + partialTick;
        float pulse = 0.94F + 0.06F * (float) Math.sin(age * 0.19F);

        poseStack.pushPose();
        try {
            poseStack.translate(
                    playerPosition.x - cameraPosition.x,
                    playerPosition.y - cameraPosition.y,
                    playerPosition.z - cameraPosition.z
            );

            VertexConsumer flame = buffer.getBuffer(AURA_RENDER_TYPE);
            PoseStack.Pose pose = poseStack.last();

            // Outer haze: wide, soft magenta-red fire behind the brighter shell.
            drawFlameShell(flame, pose, age, 1.19F * pulse, -0.65F,
                    0.19F, 255, 0, 76);

            // Main body: saturated, continuous hot-pink flame, not separate streaks.
            drawFlameShell(flame, pose, age, 1.04F * pulse, 0.0F,
                    0.43F, 255, 7, 112);

            // Inner glow: brighter pink close to the player's silhouette.
            drawFlameShell(flame, pose, age, 0.91F * pulse, 0.78F,
                    0.33F, 255, 58, 174);
        } finally {
            poseStack.popPose();
        }
    }

    private static void drawFlameShell(VertexConsumer consumer, PoseStack.Pose pose,
                                       float age, float radiusScale, float phaseOffset,
                                       float layerAlpha, int red, int green, int blue) {
        float[][] points = new float[4][8];
        float phase = age * 0.115F + phaseOffset;

        for (int segment = 0; segment < ANGULAR_SEGMENTS; segment++) {
            float theta0 = (float) (Math.PI * 2.0D * segment / ANGULAR_SEGMENTS);
            float theta1 = (float) (Math.PI * 2.0D * (segment + 1) / ANGULAR_SEGMENTS);

            for (int band = 0; band < HEIGHT_STEPS.length - 1; band++) {
                float lower = HEIGHT_STEPS[band];
                float upper = HEIGHT_STEPS[band + 1];

                samplePoint(theta0, lower, phase, radiusScale, layerAlpha, points[0]);
                samplePoint(theta0, upper, phase, radiusScale, layerAlpha, points[1]);
                samplePoint(theta1, upper, phase, radiusScale, layerAlpha, points[2]);
                samplePoint(theta1, lower, phase, radiusScale, layerAlpha, points[3]);

                // Two triangles form a broad continuous patch. Adjacent patches
                // share their angular edges, so the aura reads as one flame wall.
                emitVertex(consumer, pose, points[0], red, green, blue);
                emitVertex(consumer, pose, points[1], red, green, blue);
                emitVertex(consumer, pose, points[2], red, green, blue);

                emitVertex(consumer, pose, points[0], red, green, blue);
                emitVertex(consumer, pose, points[2], red, green, blue);
                emitVertex(consumer, pose, points[3], red, green, blue);
            }
        }
    }

    /**
     * Point layout: x, y, z, u, v, alpha, normalX, normalZ.
     * The moving angular waves deliberately form broad tongues rather than thin spikes.
     */
    private static void samplePoint(float angle, float heightFraction, float phase,
                                    float radiusScale, float layerAlpha, float[] out) {
        float broadWave = (float) Math.sin(angle * 6.0F + phase * 0.85F);
        float mediumWave = (float) Math.sin(angle * 11.0F - phase * 1.35F);
        float fineWave = (float) Math.sin(angle * 17.0F + phase * 1.8F);

        float broadTongue = powPositive((float) Math.sin(angle * 7.0F + phase * 1.55F), 2.2F);
        float splitTongue = powPositive((float) Math.sin(angle * 13.0F - phase * 1.9F), 2.8F);

        float top = 2.00F
                + broadTongue * 0.47F
                + splitTongue * 0.24F
                + broadWave * 0.055F
                + fineWave * 0.035F;

        float bodyBulge = (float) Math.sin(Math.PI * heightFraction);
        float sideFlare = powPositive((float) Math.sin(angle * 8.0F + phase * 1.25F), 3.0F) * 0.12F
                + powPositive((float) Math.sin(angle * 15.0F - phase * 1.6F), 3.5F) * 0.055F;

        float baseRadius = 0.62F + bodyBulge * 0.18F
                + broadWave * 0.055F + mediumWave * 0.035F
                + sideFlare;
        float radiusX = baseRadius * radiusScale;
        float radiusZ = (baseRadius * 0.84F
                + (float) Math.sin(angle * 9.0F + phase) * 0.025F) * radiusScale;

        float y = 0.045F + top * heightFraction;
        float alphaShape = 0.30F + 0.70F * (float) Math.pow(Math.max(0.0F, bodyBulge), 0.62F);

        out[0] = (float) Math.cos(angle) * radiusX;
        out[1] = y;
        out[2] = (float) Math.sin(angle) * radiusZ;
        out[3] = angle / (float) (Math.PI * 2.0D);
        out[4] = heightFraction;
        out[5] = Math.max(0.0F, Math.min(1.0F, layerAlpha * alphaShape));
        out[6] = (float) Math.cos(angle);
        out[7] = (float) Math.sin(angle);
    }

    private static float powPositive(float value, float exponent) {
        return (float) Math.pow(Math.max(0.0F, value), exponent);
    }

    private static void emitVertex(VertexConsumer consumer, PoseStack.Pose pose,
                                   float[] point, int red, int green, int blue) {
        int alpha = Math.max(0, Math.min(255, Math.round(point[5] * 255.0F)));
        consumer.vertex(pose.pose(), point[0], point[1], point[2])
                .color(red, green, blue, alpha)
                .uv(point[3], point[4])
                .overlayCoords(OverlayTexture.NO_OVERLAY)
                .uv2(LightTexture.FULL_BRIGHT)
                .normal(pose.normal(), point[6], 0.0F, point[7])
                .endVertex();
    }
}
