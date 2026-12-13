package net.hydra.jojomod.mixin;

import net.hydra.jojomod.client.TimeEraseFractureEffect;
import net.minecraft.client.Camera;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.joml.Quaternionf;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Restores the local V-cut camera rumble. B deliberately returns zero shake
 * from the effect controller, so its cosmic-only presentation stays stable.
 */
@Mixin(Camera.class)
public abstract class TimeEraseCameraMixin {
    @Shadow
    @Final
    private Quaternionf rotation;

    @Shadow
    protected abstract void setPosition(Vec3 position);

    @Inject(method = "setup", at = @At("TAIL"))
    private void roundabout$timeEraseCameraShake(
            BlockGetter level,
            Entity entity,
            boolean detached,
            boolean mirrored,
            float partialTick,
            CallbackInfo ci) {
        if (entity == null || entity != Minecraft.getInstance().player) {
            return;
        }

        Vec3 offset = TimeEraseFractureEffect.getCameraShakeOffset(partialTick);
        if (offset.x != 0.0D || offset.y != 0.0D || offset.z != 0.0D) {
            Camera camera = (Camera) (Object) this;
            this.setPosition(camera.getPosition().add(offset));
        }

        float yaw = TimeEraseFractureEffect.getCameraShakeYaw(partialTick);
        float pitch = TimeEraseFractureEffect.getCameraShakePitch(partialTick);
        if (yaw != 0.0F) {
            this.rotation.rotateY((float) Math.toRadians(yaw));
        }
        if (pitch != 0.0F) {
            this.rotation.rotateX((float) Math.toRadians(pitch));
        }
    }
}
