package com.omnipotent.common.network.packets;

import com.omnipotent.common.capability.ModCapabilities;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.ChatFormatting;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S — Client presses G to return branded Kaias to their inventory.
 * Searches IKaiaBrand capability for the player's Kaias and puts them
 * back in the inventory, spilling non-Kaia items if inventory is full.
 * Port of 1.12.2 KaiaUtil.returnKaiaOfOwner + ReturnKaiaPacket handler.
 */
public record ReturnKaiaPacket() {

    public static ReturnKaiaPacket decode(FriendlyByteBuf buf) { return new ReturnKaiaPacket(); }
    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            returnKaiaOfOwner(player);
        });
        ctx.get().setPacketHandled(true);
    }

    private static void returnKaiaOfOwner(ServerPlayer player) {
        var cap = player.getCapability(ModCapabilities.KAIA_BRAND).orElse(null);
        if (cap == null) return;

        var kaias = cap.popAllKaias();
        // Also collect nearby Kaia ItemEntities belonging to this player
        player.level().getEntitiesOfClass(
                net.minecraft.world.entity.item.ItemEntity.class,
                player.getBoundingBox().inflate(50)
        ).forEach(ie -> {
            if (ie.getItem().getItem() instanceof Kaia) {
                KaiaWrapper w = new KaiaWrapper(ie.getItem());
                if (w.isOwner(player)) {
                    kaias.add(ie.getItem().copy());
                    ie.discard();
                }
            }
        });

        kaias.removeIf(s -> !(s.getItem() instanceof Kaia));
        if (kaias.isEmpty()) return;

        for (ItemStack kaia : kaias) {
            KaiaWrapper wrapper = new KaiaWrapper(kaia);
            if (!wrapper.isOwner(player)) continue;

            if (player.getInventory().add(kaia.copy())) continue;

            if (player.getOffhandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.OFF_HAND, kaia.copy());
                continue;
            }

            // Inventory full — find a non-Kaia slot, drop its contents, and place Kaia
            var inv = player.getInventory();
            boolean placed = false;
            for (int i = 0; i < inv.items.size(); i++) {
                ItemStack slot = inv.items.get(i);
                if (!slot.isEmpty() && !(slot.getItem() instanceof Kaia)) {
                    player.drop(slot.copy(), false);
                    inv.items.set(i, kaia.copy());
                    player.sendSystemMessage(Component.literal(
                            ChatFormatting.YELLOW + "Your inventory was full — items were dropped at your feet"));
                    placed = true;
                    break;
                }
            }
            if (!placed) player.drop(kaia.copy(), false);
        }
    }
}
