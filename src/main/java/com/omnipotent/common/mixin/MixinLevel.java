package com.omnipotent.common.mixin;

import com.omnipotent.util.KaiaContainerRecovery;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Port of 1.12.2 MixinWorld.removeTileEntity @Overwrite Kaia-recovery logic.
 *
 * Level.removeBlockEntity() is the single funnel point for ALL block entity
 * destruction regardless of cause: destroyBlock(), setBlock() replacement,
 * removeBlock() — chunk unload uses a different path and does not pass through here.
 */
@Mixin(Level.class)
public abstract class MixinLevel {

    @Inject(method = "removeBlockEntity", at = @At("HEAD"))
    private void checkKaiaInRemovedContainer(BlockPos pos, CallbackInfo ci) {
        Level level = (Level)(Object)this;
        if (level.isClientSide()) return;
        if (!(level instanceof ServerLevel serverLevel)) return;

        BlockEntity be = level.getBlockEntity(pos);
        if (!(be instanceof Container container)) return;

        KaiaContainerRecovery.handleContainerRemoval(serverLevel, container);
    }
}
