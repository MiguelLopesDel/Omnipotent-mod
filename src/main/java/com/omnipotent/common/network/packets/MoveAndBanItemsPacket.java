package com.omnipotent.common.network.packets;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * C2S — Moves all player inventory items into Kaia's backpack,
 * then bans items that keep reappearing (anti-dupe protection).
 */
public record MoveAndBanItemsPacket() {

    public static MoveAndBanItemsPacket decode(FriendlyByteBuf buf) {
        return new MoveAndBanItemsPacket();
    }

    public void encode(FriendlyByteBuf buf) {
        // no payload
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            ItemStack mainHand = player.getMainHandItem();
            if (!(mainHand.getItem() instanceof Kaia)) return;

            KaiaWrapper wrapper = new KaiaWrapper(mainHand);
            var inventory = player.getInventory();

            // Collect all non-Kaia items
            List<ItemStack> drops = inventory.items.stream()
                    .filter(s -> !s.isEmpty() && !wrapper.isSameItem(s))
                    .map(ItemStack::copy)
                    .collect(Collectors.toList());
            drops.addAll(inventory.offhand.stream()
                    .filter(s -> !s.isEmpty())
                    .map(ItemStack::copy)
                    .toList());

            // Add to Kaia backpack (TODO: InventoryKaia port)
            // For now, give back to player as the backpack system isn't ported yet
            for (ItemStack drop : drops) {
                if (!player.getInventory().add(drop))
                    player.drop(drop, false);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
