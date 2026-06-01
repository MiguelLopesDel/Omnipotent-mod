package com.omnipotent.common.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;
import com.omnipotent.common.item.Kaia;

import java.util.function.Supplier;

/**
 * C2S — Client requests Kaia to return to owner's inventory.
 * Previously called "return Kaia from saves/world".
 */
public record ReturnKaiaPacket() {

    public static ReturnKaiaPacket decode(FriendlyByteBuf buf) {
        return new ReturnKaiaPacket();
    }

    public void encode(FriendlyByteBuf buf) {
        // no payload
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;
            // Find Kaia in world around player and bring it back to inventory
            player.level().getEntitiesOfClass(
                    net.minecraft.world.entity.item.ItemEntity.class,
                    player.getBoundingBox().inflate(50)
            ).forEach(ie -> {
                if (ie.getItem().getItem() instanceof Kaia) {
                    ItemStack kaia = ie.getItem().copy();
                    ie.discard();
                    if (!player.getInventory().add(kaia))
                        player.drop(kaia, false);
                }
            });
        });
        ctx.get().setPacketHandled(true);
    }
}
