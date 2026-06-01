package com.omnipotent.common.network.packets;

import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * C2S — Triggers cone-shaped area kill (left-click empty while holding Kaia).
 * Server executes KaiaUtil.killArea() with proper filterEntities/killChoice logic.
 */
public record KillPacket() {

    public static KillPacket decode(FriendlyByteBuf buf) {
        return new KillPacket();
    }

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            KaiaWrapper.wrapIfKaia(player.getMainHandItem())
                    .ifPresent(wrapper -> KaiaUtil.killArea(player, wrapper));
        });
        ctx.get().setPacketHandled(true);
    }
}
