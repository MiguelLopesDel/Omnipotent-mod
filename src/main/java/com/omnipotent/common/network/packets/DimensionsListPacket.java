package com.omnipotent.common.network.packets;

import com.omnipotent.client.gui.KaiaDimensionScreen;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.network.NetworkEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

/**
 * S2C — Server responds to RequestDimensionsPacket with the full list of dimension IDs.
 */
public record DimensionsListPacket(List<String> dimensionIds) {

    public static DimensionsListPacket decode(FriendlyByteBuf buf) {
        int size = buf.readVarInt();
        List<String> ids = new ArrayList<>(size);
        for (int i = 0; i < size; i++) ids.add(buf.readUtf());
        return new DimensionsListPacket(ids);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeVarInt(dimensionIds.size());
        dimensionIds.forEach(buf::writeUtf);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(this::handleClient);
        ctx.get().setPacketHandled(true);
    }

    @OnlyIn(Dist.CLIENT)
    private void handleClient() {
        KaiaDimensionScreen.onDimensionsReceived(dimensionIds);
    }
}
