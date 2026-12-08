package net.hydra.jojomod.mixin;

import net.hydra.jojomod.client.TimeEraseFractureEffect;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.util.RandomSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Hides vanilla beds and blocks with stored items while the Time Erase scene
 * is active. The custom rock fragments are rendered in a separate final pass.
 */
@Mixin(BlockRenderDispatcher.class)
public abstract class TimeEraseBlockRenderDispatcher {

    @Inject(method = "renderBatched", at = @At("HEAD"), cancellable = true)
    private void roundabout$hideTimeEraseContainerBlocks(
            BlockState state,
            BlockPos pos,
            BlockAndTintGetter level,
            PoseStack poseStack,
            VertexConsumer consumer,
            boolean checkSides,
            RandomSource random,
            CallbackInfoReturnable<Boolean> cir) {
        if (!TimeEraseFractureEffect.shouldHideWorldObjects()) {
            return;
        }

        Block block = state.getBlock();
        if (block instanceof BedBlock
                || block instanceof HopperBlock
                || block instanceof BrewingStandBlock
                || block instanceof BarrelBlock
                || block instanceof ShulkerBoxBlock
                || block instanceof AbstractFurnaceBlock
                || block instanceof DispenserBlock
                || block instanceof LecternBlock
                || block instanceof BeehiveBlock
                || block instanceof JukeboxBlock
                || block instanceof ChiseledBookShelfBlock
                || block instanceof DecoratedPotBlock
                || block instanceof ChestBlock
                || block instanceof EnderChestBlock) {
            cir.setReturnValue(false);
        }
    }
}
