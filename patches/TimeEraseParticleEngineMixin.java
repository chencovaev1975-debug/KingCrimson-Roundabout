package net.hydra.jojomod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.hydra.jojomod.client.TimeEraseFractureEffect;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.core.particles.ParticleOptions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses every particle spawn and the entire existing particle render pass
 * while either V or B Time Erase scene is active. Rain and snow are filtered separately.
 */
@Mixin(ParticleEngine.class)
public abstract class TimeEraseParticleEngineMixin {
    @Inject(
            method = "createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true,
            require = 1
    )
    private void roundabout$hideAllTimeEraseParticleSpawns(
            ParticleOptions options,
            double x, double y, double z,
            double velocityX, double velocityY, double velocityZ,
            CallbackInfoReturnable<Particle> cir) {
        if (TimeEraseFractureEffect.isTimeEraseAuraActive()) {
            cir.setReturnValue(null);
        }
    }

    @Inject(method = "render", at = @At("HEAD"), cancellable = true, require = 1)
    private void roundabout$hideAllTimeEraseParticles(
            PoseStack poseStack,
            MultiBufferSource.BufferSource bufferSource,
            LightTexture lightTexture,
            Camera camera,
            float partialTick,
            CallbackInfo ci) {
        if (TimeEraseFractureEffect.isTimeEraseAuraActive()) {
            ci.cancel();
        }
    }
}
