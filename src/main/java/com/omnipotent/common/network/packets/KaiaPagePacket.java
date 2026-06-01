package com.omnipotent.common.network.packets;

import com.omnipotent.common.container.KaiaContainerMenu;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S — Flips the Kaia backpack page (0=prev, 1=next).
 */
public record KaiaPagePacket(int direction) {

    public static KaiaPagePacket decode(FriendlyByteBuf buf) {
        return new KaiaPagePacket(buf.readVarInt());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(direction);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            if (player.containerMenu instanceof KaiaContainerMenu menu) {
                menu.clickMenuButton(player, direction);
            }
        });
        ctx.get().setPacketHandled(true);
    }
}
