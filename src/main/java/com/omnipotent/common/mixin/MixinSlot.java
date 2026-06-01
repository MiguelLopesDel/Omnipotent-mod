package com.omnipotent.common.mixin;

import com.omnipotent.common.backpack.InventoryKaia;
import com.omnipotent.common.capability.ModCapabilities;
import com.omnipotent.common.capability.kaiacap.IKaiaBrand;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

/**
 * When a Kaia is placed in a container slot that is NOT the player's own inventory
 * or the Kaia's backpack inventory, register ("brand") it on the owner's IKaiaBrand
 * capability so the item can be recovered if the container is later destroyed.
 * Faithful port of 1.12.2 MixinSlot.putStack.
 */
@Mixin(Slot.class)
public abstract class MixinSlot {

    @Shadow @Final public Container container;

    @Inject(method = "set", at = @At("HEAD"))
    private void trackKaiaBrand(ItemStack stack, CallbackInfo ci) {
        if (!(stack.getItem() instanceof Kaia)) return;
        // Only track on the server, and not when the Kaia is in the player's own inventory
        // or in the Kaia backpack itself
        if (container instanceof Inventory || container instanceof InventoryKaia) return;

        KaiaWrapper wrapper = new KaiaWrapper(stack);
        wrapper.getOwner().ifPresent(ownerPlayer -> {
            if (!(ownerPlayer.level() instanceof ServerLevel)) return;
            ownerPlayer.getCapability(ModCapabilities.KAIA_BRAND).ifPresent(cap ->
                    cap.brandKaias(List.of(stack)));
        });
    }
}
