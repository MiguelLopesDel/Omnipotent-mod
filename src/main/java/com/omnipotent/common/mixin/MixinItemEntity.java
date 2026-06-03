package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ItemEntity.class)
public abstract class MixinItemEntity {

    // GiveCommand drops a fake ItemEntity purely for the pickup animation after successfully
    // adding the item to inventory. Without this, onEntityJoinLevel would see a Kaia in the
    // world and interact with it (duplicate bug, original commit 82f33fc).
    @Inject(method = "makeFakeItem", at = @At("HEAD"), cancellable = true)
    private void discardFakeKaia(CallbackInfo ci) {
        ItemEntity self = (ItemEntity)(Object)this;
        if (self.getItem().getItem() instanceof Kaia) {
            self.discard();
            ci.cancel();
        }
    }
}
