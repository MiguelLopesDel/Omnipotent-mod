package com.omnipotent.common.mixin;

import com.omnipotent.util.LargeItemStackIO;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Port of 1.12.2 MixinSPacketSetSlot — supports ItemStack counts > 127 in slot sync packets.
 * Vanilla uses writeByte(count) which truncates to -128..127.
 * We redirect the two writeItem/readItem call sites to our large-count serialization.
 */
@Mixin(ClientboundContainerSetSlotPacket.class)
public abstract class MixinClientboundContainerSetSlotPacket {

    @Redirect(method = "write",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/FriendlyByteBuf;writeItem(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/network/FriendlyByteBuf;"))
    private FriendlyByteBuf writeLargeItem(FriendlyByteBuf buf, ItemStack stack) {
        LargeItemStackIO.write(buf, stack);
        return buf;
    }

    @Redirect(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/FriendlyByteBuf;readItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack readLargeItem(FriendlyByteBuf buf) {
        return LargeItemStackIO.read(buf);
    }
}
