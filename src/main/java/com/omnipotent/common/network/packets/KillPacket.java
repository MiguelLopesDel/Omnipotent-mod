package com.omnipotent.common.network.packets;

import com.omnipotent.util.KaiaWrapper;
import com.omnipotent.constant.NbtNumberValues;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.network.NetworkEvent;

import java.util.List;
import java.util.function.Supplier;

/**
 * C2S — Triggers area kill for the player's Kaia.
 */
public record KillPacket() {

    public static KillPacket decode(FriendlyByteBuf buf) {
        return new KillPacket();
    }

    public void encode(FriendlyByteBuf buf) {
        // no payload
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            var mainHand = player.getMainHandItem();
            KaiaWrapper.wrapIfKaia(mainHand).ifPresent(wrapper -> {
                int range = wrapper.getInteger(NbtNumberValues.rangeAttack);
                if (range <= 5) return;

                List<Entity> entities = player.level().getEntities(player,
                        new AABB(player.blockPosition()).inflate(range));
                entities.forEach(Entity::kill);
            });
        });
        ctx.get().setPacketHandled(true);
    }
}
