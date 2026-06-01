package com.omnipotent.common.network.packets;

import com.omnipotent.common.container.KaiaContainerMenu;
import com.omnipotent.common.item.Kaia;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkHooks;

import javax.annotation.Nullable;
import java.util.function.Supplier;

/**
 * C2S — Opens the Kaia backpack container GUI.
 */
public record OpenBackpackPacket() {

    public static OpenBackpackPacket decode(FriendlyByteBuf buf) {
        return new OpenBackpackPacket();
    }

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            ItemStack kaia = findKaia(player);
            if (kaia == null) return;

            // Write server's authoritative Kaia NBT into extraData so the client
            // constructor can use it instead of its potentially stale local copy.
            NetworkHooks.openScreen(player, new KaiaMenuProvider(kaia), buf -> {
                net.minecraft.nbt.CompoundTag tag = kaia.getTag();
                buf.writeNbt(tag != null ? tag : new net.minecraft.nbt.CompoundTag());
            });
        });
        ctx.get().setPacketHandled(true);
    }

    @Nullable
    private static ItemStack findKaia(ServerPlayer player) {
        ItemStack main = player.getMainHandItem();
        if (main.getItem() instanceof Kaia) return main;
        ItemStack off = player.getOffhandItem();
        if (off.getItem() instanceof Kaia) return off;
        return null;
    }

    private record KaiaMenuProvider(ItemStack kaia) implements MenuProvider {
        @Override
        public Component getDisplayName() {
            return kaia.getHoverName();
        }

        @Override
        public AbstractContainerMenu createMenu(int containerId, Inventory playerInv, Player player) {
            return new KaiaContainerMenu(containerId, playerInv, kaia);
        }
    }
}
