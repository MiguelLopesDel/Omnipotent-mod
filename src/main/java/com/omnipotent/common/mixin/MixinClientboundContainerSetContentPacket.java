package com.omnipotent.common.mixin;

import com.omnipotent.util.LargeItemStackIO;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

import java.util.Collection;
import java.util.function.IntFunction;

/**
 * Port of 1.12.2 MixinSPacketWindowItems — supports ItemStack counts > 127 in full
 * container sync packets (sent on open + forced re-sync).
 *
 * Redirects writeCollection/readCollection (the items list) and writeItem/readItem
 * (the carried item) to LargeItemStackIO which uses a boolean flag for counts > 127.
 */
@Mixin(ClientboundContainerSetContentPacket.class)
public abstract class MixinClientboundContainerSetContentPacket {

    // ---- write side ----

    @Redirect(method = "write",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/FriendlyByteBuf;writeCollection(Ljava/util/Collection;Lnet/minecraft/network/FriendlyByteBuf$Writer;)V"))
    private void writeLargeItemCollection(FriendlyByteBuf buf,
            Collection<ItemStack> items,
            FriendlyByteBuf.Writer<ItemStack> ignored) {
        buf.writeVarInt(items.size());
        for (ItemStack item : items) {
            LargeItemStackIO.write(buf, item);
        }
    }

    @Redirect(method = "write",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/FriendlyByteBuf;writeItem(Lnet/minecraft/world/item/ItemStack;)Lnet/minecraft/network/FriendlyByteBuf;"))
    private FriendlyByteBuf writeLargeCarriedItem(FriendlyByteBuf buf, ItemStack stack) {
        LargeItemStackIO.write(buf, stack);
        return buf;
    }

    // ---- read side ----

    @SuppressWarnings("unchecked")
    @Redirect(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/FriendlyByteBuf;readCollection(Ljava/util/function/IntFunction;Lnet/minecraft/network/FriendlyByteBuf$Reader;)Ljava/util/Collection;"))
    private <C extends Collection<ItemStack>> C readLargeItemCollection(FriendlyByteBuf buf,
            IntFunction<C> factory,
            FriendlyByteBuf.Reader<ItemStack> ignored) {
        int size = buf.readVarInt();
        C collection = factory.apply(size);
        for (int i = 0; i < size; i++) {
            collection.add(LargeItemStackIO.read(buf));
        }
        return collection;
    }

    @Redirect(method = "<init>(Lnet/minecraft/network/FriendlyByteBuf;)V",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/network/FriendlyByteBuf;readItem()Lnet/minecraft/world/item/ItemStack;"))
    private ItemStack readLargeCarriedItem(FriendlyByteBuf buf) {
        return LargeItemStackIO.read(buf);
    }
}
