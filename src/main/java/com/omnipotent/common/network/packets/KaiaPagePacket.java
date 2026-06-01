package com.omnipotent.common.network.packets;

import com.omnipotent.common.container.KaiaContainerMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S — Kaia backpack page actions.
 *   dir=0,1 → prev/next page
 *   dir=2   → sort all pages
 *   dir=3   → jump to targetPage (0–99)
 */
public record KaiaPagePacket(int direction, int extra) {

    public static KaiaPagePacket decode(FriendlyByteBuf buf) {
        return new KaiaPagePacket(buf.readVarInt(), buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(direction);
        buf.writeVarInt(extra);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (player.containerMenu instanceof KaiaContainerMenu menu) {
                menu.clickMenuButton(player, direction, extra);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
