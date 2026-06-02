package com.omnipotent.common.network;

import com.omnipotent.common.network.packets.*;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.Optional;

import static com.omnipotent.Omnipotent.MODID;

/**
 * Networking channel for Omnipotent.
 * Ported from 1.12.2 SimpleNetworkWrapper to 1.20.1 SimpleChannel.
 *
 * Direction key:
 *   C2S = Client → Server
 *   S2C = Server → Client
 */
public class NetworkRegister {

    private static final String PROTOCOL = "1";
    public static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(
            new ResourceLocation(MODID, "main"),
            () -> PROTOCOL,
            PROTOCOL::equals,
            PROTOCOL::equals
    );

    private static int id = 0;

    public static void register() {
        // C2S
        CHANNEL.messageBuilder(ReturnKaiaPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(ReturnKaiaPacket::decode)
                .encoder(ReturnKaiaPacket::encode)
                .consumerMainThread(ReturnKaiaPacket::handle)
                .add();

        CHANNEL.messageBuilder(KillPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(KillPacket::decode)
                .encoder(KillPacket::encode)
                .consumerMainThread(KillPacket::handle)
                .add();

        CHANNEL.messageBuilder(KaiaNbtPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(KaiaNbtPacket::decode)
                .encoder(KaiaNbtPacket::encode)
                .consumerMainThread(KaiaNbtPacket::handle)
                .add();

        CHANNEL.messageBuilder(MoveAndBanItemsPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(MoveAndBanItemsPacket::decode)
                .encoder(MoveAndBanItemsPacket::encode)
                .consumerMainThread(MoveAndBanItemsPacket::handle)
                .add();

        CHANNEL.messageBuilder(OpenBackpackPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(OpenBackpackPacket::decode)
                .encoder(OpenBackpackPacket::encode)
                .consumerMainThread(OpenBackpackPacket::handle)
                .add();

        CHANNEL.messageBuilder(KaiaPagePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(KaiaPagePacket::decode)
                .encoder(KaiaPagePacket::encode)
                .consumerMainThread(KaiaPagePacket::handle)
                .add();

        CHANNEL.messageBuilder(ValidationResponsePacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(ValidationResponsePacket::decode)
                .encoder(ValidationResponsePacket::encode)
                .consumerMainThread(ValidationResponsePacket::handle)
                .add();

        CHANNEL.messageBuilder(RequestDimensionsPacket.class, id++, NetworkDirection.PLAY_TO_SERVER)
                .decoder(RequestDimensionsPacket::decode)
                .encoder(RequestDimensionsPacket::encode)
                .consumerMainThread(RequestDimensionsPacket::handle)
                .add();

        // S2C
        CHANNEL.messageBuilder(ChangedValuePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ChangedValuePacket::decode)
                .encoder(ChangedValuePacket::encode)
                .consumerMainThread(ChangedValuePacket::handle)
                .add();

        CHANNEL.messageBuilder(ValidationChallengePacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .decoder(ValidationChallengePacket::decode)
                .encoder(ValidationChallengePacket::encode)
                .consumerMainThread(ValidationChallengePacket::handle)
                .add();

        CHANNEL.messageBuilder(DimensionsListPacket.class, id++, NetworkDirection.PLAY_TO_CLIENT)
                .decoder(DimensionsListPacket::decode)
                .encoder(DimensionsListPacket::encode)
                .consumerMainThread(DimensionsListPacket::handle)
                .add();
    }

    // --- Send helpers ---

    public static void sendToServer(Object packet) {
        CHANNEL.sendToServer(packet);
    }

    public static void sendToPlayer(Object packet, ServerPlayer player) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> player), packet);
    }

    public static void sendToAll(Object packet) {
        CHANNEL.send(PacketDistributor.ALL.noArg(), packet);
    }

    public static void sendToAround(Object packet, ServerPlayer origin, int range) {
        CHANNEL.send(PacketDistributor.NEAR.with(
                PacketDistributor.TargetPoint.p(origin.getX(), origin.getY(), origin.getZ(), range, origin.level().dimension())
        ), packet);
    }
}
