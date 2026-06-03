package com.omnipotent.util;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

/**
 * Large-stack-count ItemStack serialization — port of 1.12.2 MixinSPacketSetSlot /
 * MixinSPacketWindowItems custom writeItemStack/readItemStack.
 *
 * Vanilla FriendlyByteBuf.writeItem() uses writeByte() for count (max 127).
 * This uses a boolean flag: if count > 127, writes an int instead of a byte.
 * Both sides must use this serialization (mod required on client and server).
 *
 * Wire format (differs from vanilla only in the count field):
 *   boolean present
 *   if present:
 *     varInt itemId
 *     boolean large (count > 127)
 *     if large: int count  else: byte count
 *     nbt (nullable)
 */
public final class LargeItemStackIO {

    private LargeItemStackIO() {}

    public static void write(FriendlyByteBuf buf, ItemStack stack) {
        if (stack.isEmpty()) {
            buf.writeBoolean(false);
            return;
        }
        buf.writeBoolean(true);
        buf.writeId(BuiltInRegistries.ITEM, stack.getItem());
        int count = stack.getCount();
        boolean large = count > 127;
        buf.writeBoolean(large);
        if (large) buf.writeInt(count);
        else       buf.writeByte(count);
        Item item = stack.getItem();
        CompoundTag tag = (item.isDamageable(stack) || item.shouldOverrideMultiplayerNbt())
                ? stack.getShareTag() : null;
        buf.writeNbt(tag);
    }

    public static ItemStack read(FriendlyByteBuf buf) {
        if (!buf.readBoolean()) return ItemStack.EMPTY;
        Item item = buf.readById(BuiltInRegistries.ITEM);
        int count = buf.readBoolean() ? buf.readInt() : buf.readByte();
        ItemStack stack = new ItemStack(item, count);
        stack.readShareTag(buf.readNbt());
        return stack;
    }
}
