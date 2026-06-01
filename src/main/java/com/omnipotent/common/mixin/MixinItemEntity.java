package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class MixinItemEntity {

    // Kaia item entities created as "fake items" (e.g. /give overflow) must be discarded
    // rather than left as a pickup-able entity on the ground.
    @Inject(method = "makeFakeItem", at = @At("HEAD"))
    private void discardFakeKaia(CallbackInfo ci) {
        ItemEntity self = (ItemEntity)(Object)this;
        if (self.getItem().getItem() instanceof Kaia)
            self.discard();
    }
}
