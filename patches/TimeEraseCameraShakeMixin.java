package net.hydra.jojomod.mixin;

import net.hydra.jojomod.client.TimeEraseFractureEffect;
import net.minecraft.client.Camera;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Applies a short, restrained camera shake to the whole client scene during Time Erase. */
@Mixin(Camera.class)
public abstract class TimeEraseCameraShakeMixin {
    @Shadow
    protected abstract void setPosition(double x, double y, double z);

    @Shadow
    protected abstract void setRotation(float yaw, float pitch);

    @Shadow
    public abstract Vec3 getPosition();

    @Shadow
    public abstract float getYRot();

    @Shadow
    public abstract float getXRot();

    @Inject(method = "setup", at = @At("TAIL"), require = 1)
    private void roundabout$applyTimeEraseShake(BlockGetter level, Entity focusedEntity,
                                                 boolean detached, boolean mirrored,
                                                 float partialTick, CallbackInfo ci) {
        Vec3 offset = TimeEraseFractureEffect.getCameraShakeOffset(partialTick);
        if (offset.lengthSqr() <= 1.0E-8D) return;

        Vec3 position = getPosition();
        setPosition(position.x + offset.x, position.y + offset.y, position.z + offset.z);
        setRotation(
                getYRot() + TimeEraseFractureEffect.getCameraShakeYaw(partialTick),
                getXRot() + TimeEraseFractureEffect.getCameraShakePitch(partialTick)
        );
    }
}
