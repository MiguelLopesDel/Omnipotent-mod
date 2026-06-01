package com.omnipotent.common.network.packets;

import com.mojang.logging.LogUtils;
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
import org.slf4j.Logger;

import java.util.function.Supplier;

/**
 * C2S — Client presses G to return branded Kaias to their inventory.
 * Searches IKaiaBrand capability for the player's Kaias and puts them
 * back in the inventory, spilling non-Kaia items if inventory is full.
 * Port of 1.12.2 KaiaUtil.returnKaiaOfOwner + ReturnKaiaPacket handler.
 */
public record ReturnKaiaPacket() {

    private static final Logger LOG = LogUtils.getLogger();

    public static ReturnKaiaPacket decode(FriendlyByteBuf buf) { return new ReturnKaiaPacket(); }
    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) {
                LOG.warn("[GaiaG] ReturnKaiaPacket received but sender is null");
                return;
            }
            LOG.info("[GaiaG] Packet received from player '{}' (UUID={})",
                    player.getGameProfile().getName(), player.getStringUUID());
            returnKaiaOfOwner(player);
        });
        ctx.get().setPacketHandled(true);
    }

    private static void returnKaiaOfOwner(ServerPlayer player) {
        var cap = player.getCapability(ModCapabilities.KAIA_BRAND).orElse(null);
        if (cap == null) {
            LOG.warn("[GaiaG] IKaiaBrand capability NOT ATTACHED for player '{}'",
                    player.getGameProfile().getName());
            player.sendSystemMessage(Component.literal(
                    ChatFormatting.RED + "[DEBUG] KaiaBrand capability is null"));
            return;
        }

        var kaias = cap.popAllKaias();
        int brandedCount = kaias.size();
        LOG.info("[GaiaG] Branded Kaias popped from capability: {} stacks", brandedCount);

        // Also collect nearby Kaia ItemEntities belonging to this player
        var nearby = player.level().getEntitiesOfClass(
                net.minecraft.world.entity.item.ItemEntity.class,
                player.getBoundingBox().inflate(50)
        );
        LOG.info("[GaiaG] Scanning 50-block radius: found {} ItemEntities", nearby.size());
        for (var ie : nearby) {
            if (ie.getItem().getItem() instanceof Kaia) {
                KaiaWrapper w = new KaiaWrapper(ie.getItem());
                LOG.info("[GaiaG]   Found Kaia on ground at ({},{},{}) — ownerID={} ownerName={} isOwner={}",
                        (int)ie.getX(), (int)ie.getY(), (int)ie.getZ(),
                        w.getNbt().getString("ownerID"),
                        w.getNbt().getString("ownerName"),
                        w.isOwner(player));
                if (w.isOwner(player)) {
                    kaias.add(ie.getItem().copy());
                    ie.discard();
                    LOG.info("[GaiaG]   Collected from ground and discarded ItemEntity");
                }
            }
        }

        kaias.removeIf(s -> !(s.getItem() instanceof Kaia));
        int afterFilter = kaias.size();
        LOG.info("[GaiaG] After filter: {} stacks (branded={} ground={})",
                afterFilter, brandedCount, afterFilter - brandedCount);

        if (kaias.isEmpty()) {
            LOG.info("[GaiaG] No Kaias to return — sending 'not found' message");
            player.sendSystemMessage(Component.literal(
                    ChatFormatting.RED + "No Kaia found. Brand list empty, none on ground."));
            return;
        }

        int placed = 0;
        for (ItemStack kaia : kaias) {
            KaiaWrapper wrapper = new KaiaWrapper(kaia);
            if (!wrapper.isOwner(player)) {
                LOG.info("[GaiaG] Skipping non-owned Kaia (owner={})", wrapper.getNbt().getString("ownerName"));
                continue;
            }

            if (player.getInventory().add(kaia.copy())) {
                placed++;
                LOG.info("[GaiaG] Placed in inventory slot");
                continue;
            }

            if (player.getOffhandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.OFF_HAND, kaia.copy());
                placed++;
                LOG.info("[GaiaG] Placed in offhand");
                continue;
            }

            // Inventory full — find a non-Kaia slot, drop its contents, and place Kaia
            var inv = player.getInventory();
            boolean forcePlaced = false;
            for (int i = 0; i < inv.items.size(); i++) {
                ItemStack slotInv = inv.items.get(i);
                if (!slotInv.isEmpty() && !(slotInv.getItem() instanceof Kaia)) {
                    player.drop(slotInv.copy(), false);
                    inv.items.set(i, kaia.copy());
                    player.sendSystemMessage(Component.literal(
                            ChatFormatting.YELLOW + "Your inventory was full — items were dropped at your feet"));
                    forcePlaced = true;
                    placed++;
                    break;
                }
            }
            if (!forcePlaced) {
                player.drop(kaia.copy(), false);
                LOG.info("[GaiaG] Dropped on ground (inventory full of Kaias)");
            }
        }

        LOG.info("[GaiaG] Done — placed {} Kaias back in inventory", placed);
        player.sendSystemMessage(Component.literal(
                ChatFormatting.AQUA + "Kaia returned! (" + placed + " Kaias back in inventory)"));
    }
}
