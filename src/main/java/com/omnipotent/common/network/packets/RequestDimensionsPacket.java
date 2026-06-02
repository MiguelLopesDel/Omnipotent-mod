package com.omnipotent.common.network.packets;

import com.omnipotent.common.network.NetworkRegister;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/**
 * C2S — Client requests the list of available dimension IDs from the server.
 * Used by KaiaDimensionScreen when running as a remote client (dedicated server or
 * someone else's LAN world) where the logical server is not accessible directly.
 */
public record RequestDimensionsPacket() {

    public static RequestDimensionsPacket decode(FriendlyByteBuf buf) {
        return new RequestDimensionsPacket();
    }

    public void encode(FriendlyByteBuf buf) {}

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            List<String> dims = StreamSupport
                    .stream(player.getServer().getAllLevels().spliterator(), false)
                    .map(level -> level.dimension().location().toString())
                    .sorted()
                    .collect(Collectors.toList());
            NetworkRegister.sendToPlayer(new DimensionsListPacket(dims), player);
        });
        ctx.get().setPacketHandled(true);
    }
}
