package com.omnipotent.common.network.packets;

import com.omnipotent.acessor.IEntityPlayer;
import net.minecraft.client.Minecraft;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.network.NetworkEvent;

import java.util.UUID;
import java.util.function.Supplier;

/**
 * S2C — Notifies clients that a player's Kaia custom name state changed.
 * Used to trigger the rainbow name rendering on nearby clients.
 */
public final class ChangedValuePacket {

    private final String playerUuid;
    private final boolean hasKaia;

    public ChangedValuePacket(String playerUuid, boolean hasKaia) {
        this.playerUuid = playerUuid;
        this.hasKaia = hasKaia;
    }

    public static ChangedValuePacket decode(FriendlyByteBuf buf) {
        return new ChangedValuePacket(buf.readUtf(), buf.readBoolean());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(playerUuid);
        buf.writeBoolean(hasKaia);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(this::handleClient);
        ctx.get().setPacketHandled(true);
    }

    @OnlyIn(Dist.CLIENT)
    private void handleClient() {
        Minecraft mc = Minecraft.getInstance();
        if (mc.level == null) return;
        try {
            UUID uuid = UUID.fromString(playerUuid);
            Player target = mc.level.getPlayerByUUID(uuid);
            if (target == null) return;
            if (target instanceof IEntityPlayer iep) {
                iep.setRenderSpecialName(hasKaia);
                iep.setHasKaia(hasKaia);
            }
        } catch (IllegalArgumentException ignored) {}
    }
}
