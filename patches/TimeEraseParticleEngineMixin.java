package net.hydra.jojomod.mixin;

import net.hydra.jojomod.client.TimeEraseFractureEffect;
import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Suppresses only water-related particles while Time Erase is active.
 * Rain and snow weather rendering are filtered separately in ZLevelRenderer.
 */
@Mixin(ParticleEngine.class)
public abstract class TimeEraseParticleEngineMixin {
    @Inject(
            method = "createParticle(Lnet/minecraft/core/particles/ParticleOptions;DDDDDD)Lnet/minecraft/client/particle/Particle;",
            at = @At("HEAD"),
            cancellable = true,
            require = 1
    )
    private void roundabout$hideTimeEraseWaterParticles(
            ParticleOptions options,
            double x, double y, double z,
            double velocityX, double velocityY, double velocityZ,
            CallbackInfoReturnable<Particle> cir) {
        if (!TimeEraseFractureEffect.isTimeEraseAuraActive() || options == null) {
            return;
        }

        if (options.getType() == ParticleTypes.SPLASH
                || options.getType() == ParticleTypes.BUBBLE
                || options.getType() == ParticleTypes.FALLING_WATER
                || options.getType() == ParticleTypes.DRIPPING_DRIPSTONE_WATER) {
            cir.setReturnValue(null);
        }
    }
}
