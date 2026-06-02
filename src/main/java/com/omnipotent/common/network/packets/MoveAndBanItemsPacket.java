package com.omnipotent.common.network.packets;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.util.*;
import java.util.function.Supplier;

/**
 * C2S — Multi-pass inventory sweep for Kaia holders (Ctrl+H).
 *
 * Port of 1.12.2 MoveAndBanItemsPacket:
 *   Passes 0-2: collect all non-Kaia items (main + offhand + armor), move to Kaia
 *               backpack, force-clear those slots. Items present in each pass are
 *               recorded as suspects.
 *   Pass 3:     ban every Item that was still recorded as a suspect — these are items
 *               that resisted both addItemsToBackpack and the explicit slot clear, meaning
 *               some hook or mechanic is keeping them in the inventory.
 *               Vanilla (minecraft:*) and omnipotent:* items are protected in banItem().
 *
 * The double-pass (move + force-clear) per iteration serves two purposes:
 *   1. Guarantees normal items leave the inventory even if addItemsToBackpack has edge cases.
 *   2. Differentiates: an item that leaves via setItem(EMPTY) but not via move is NOT banned;
 *      an item that survives BOTH is truly suspicious.
 */
public record MoveAndBanItemsPacket() {

    public static MoveAndBanItemsPacket decode(FriendlyByteBuf buf) { return new MoveAndBanItemsPacket(); }
    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInInventory(player);
            if (opt.isEmpty()) return;
            player.getServer().execute(new SweepTask(player, opt.get()));
        });
        ctx.get().setPacketHandled(true);
    }

    private static final class SweepTask implements Runnable {

        private final ServerPlayer player;
        private final KaiaWrapper wrapper;
        private final Map<Item, Integer> suspectItems = new HashMap<>();
        private int count = 0;

        SweepTask(ServerPlayer player, KaiaWrapper wrapper) {
            this.player = player;
            this.wrapper = wrapper;
        }

        @Override
        public void run() {
            var inv = player.getInventory();

            // Collect current non-Kaia items from main + offhand + armor
            List<ItemStack> drops = new ArrayList<>();
            for (ItemStack s : inv.items)
                if (!s.isEmpty() && !(s.getItem() instanceof Kaia)) drops.add(s.copy());
            for (ItemStack s : inv.offhand)
                if (!s.isEmpty()) drops.add(s.copy());
            for (ItemStack s : inv.armor)
                if (!s.isEmpty()) drops.add(s.copy());

            if (count == 3) {
                suspectItems.forEach((item, c) -> wrapper.banItem(item));
            } else {
                // Record current items as suspects
                drops.forEach(s -> suspectItems.put(s.getItem(), 1));
                if (!suspectItems.isEmpty())
                    drops.forEach(s -> suspectItems.merge(s.getItem(), 1, Integer::sum));

                // Move to Kaia backpack
                if (!drops.isEmpty()) {
                    KaiaUtil.compactDrops(drops);
                    wrapper.addItemsToBackpack(drops, player.containerMenu);
                }

                // Force-clear all slots except the Kaia's own slot
                clearExceptKaia(inv);
                inv.setChanged();
            }

            count++;
            if (count < 4) player.getServer().execute(this);
        }

        private void clearExceptKaia(net.minecraft.world.entity.player.Inventory inv) {
            ItemStack kaiaStack = wrapper.getStack();
            // Main inventory (slots 0-35)
            for (int i = 0; i < inv.items.size(); i++)
                if (inv.items.get(i) != kaiaStack)
                    inv.setItem(i, ItemStack.EMPTY);
            // Offhand (slot 40)
            inv.setItem(40, ItemStack.EMPTY);
            // Armor (slots 36-39)
            for (int i = 0; i < inv.armor.size(); i++)
                inv.setItem(36 + i, ItemStack.EMPTY);
        }
    }
}
