package net.hydra.jojomod.mixin;

import com.mojang.blaze3d.vertex.PoseStack;
import net.hydra.jojomod.client.TimeEraseFractureEffect;
import net.minecraft.client.Camera;
import net.minecraft.client.particle.ParticleEngine;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ParticleEngine.class)
public abstract class TimeEraseParticleEngineMixin {
    @Inject(method = "render(Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource$BufferSource;Lnet/minecraft/client/renderer/LightTexture;Lnet/minecraft/client/Camera;F)V",
            at = @At("HEAD"), cancellable = true, require = 1)
    private void roundabout$hideTimeEraseParticles(PoseStack poseStack,
                                                    MultiBufferSource.BufferSource buffer,
                                                    LightTexture lightTexture,
                                                    Camera camera, float partialTick, CallbackInfo ci) {
        if (TimeEraseFractureEffect.shouldHideWorldObjects()) ci.cancel();
    }
}
