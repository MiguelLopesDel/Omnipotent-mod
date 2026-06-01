package com.omnipotent.common.network.packets;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.*;
import java.util.function.Supplier;
import java.util.stream.Collectors;

/**
 * C2S — Moves all player inventory items into Kaia's backpack.
 */
public record MoveAndBanItemsPacket() {

    public static MoveAndBanItemsPacket decode(FriendlyByteBuf buf) { return new MoveAndBanItemsPacket(); }
    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            ItemStack mainHand = player.getMainHandItem();
            if (!(mainHand.getItem() instanceof Kaia)) return;

            KaiaWrapper wrapper = new KaiaWrapper(mainHand);
            var inventory = player.getInventory();

            // Collect all non-Kaia items from inventory and offhand
            List<ItemStack> drops = inventory.items.stream()
                    .filter(s -> !s.isEmpty() && !(s.getItem() instanceof Kaia))
                    .map(ItemStack::copy)
                    .collect(Collectors.toList());
            inventory.offhand.stream()
                    .filter(s -> !s.isEmpty())
                    .map(ItemStack::copy)
                    .forEach(drops::add);

            if (drops.isEmpty()) return;

            KaiaUtil.compactDrops(drops);
            wrapper.addItemsToBackpack(drops, player.containerMenu);
        });
        ctx.get().setPacketHandled(true);
    }
}
