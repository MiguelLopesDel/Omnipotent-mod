package com.omnipotent.common.network.packets;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.player.PlayerData;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkEvent;

import java.security.KeyFactory;
import java.security.PublicKey;
import java.security.Signature;
import java.security.spec.X509EncodedKeySpec;
import java.util.Base64;
import java.util.function.Supplier;

/**
 * C2S — Client sends the signed response to the server's challenge.
 * Server verifies with the hardcoded P-521 public key and performs the action.
 *
 * Port of 1.12.2 ValidationPacket (client→server direction).
 */
public record ValidationResponsePacket(String type, byte[] response) {

    // Hardcoded P-521 public key — only the holder of the matching private key
    // (gamerKey.txt / gamerKey.pem) can produce a valid signature.
    private static final PublicKey PUBLIC_KEY = buildPublicKey();

    private static PublicKey buildPublicKey() {
        try {
            byte[] keyBytes = Base64.getDecoder().decode(
                    "MIGbMBAGByqGSM49AgEGBSuBBAAjA4GGAAQAHq9DZo+KvYmTrrPJNTx1DPuoOUuS" +
                    "YDmgcVov4ocNw8F3FU+wRdiwvcAeAyDb3jrJjN1HokzxBKa8rgLtqXO5ozkAWCI5" +
                    "C54xa0/hYtoDSWfuVJem33quiSNxXT8Ijtk7GLJAbzo7G9sodLwJMEnJhJMJuZSQ" +
                    "rKC+2iFDpuCRGgia5Do=");
            return KeyFactory.getInstance("EC").generatePublic(new X509EncodedKeySpec(keyBytes));
        } catch (Exception e) {
            return null;
        }
    }

    public static ValidationResponsePacket decode(FriendlyByteBuf buf) {
        String type = buf.readUtf();
        int len = buf.readVarInt();
        byte[] resp = new byte[len];
        buf.readBytes(resp);
        return new ValidationResponsePacket(type, resp);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(type);
        buf.writeVarInt(response.length);
        buf.writeBytes(response);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null || PUBLIC_KEY == null) return;
            try {
                String challenge = PlayerData.getChallenge(player);
                if (challenge == null) return;

                Signature verifier = Signature.getInstance("SHA512withECDSA");
                verifier.initVerify(PUBLIC_KEY);
                verifier.update(challenge.getBytes());
                if (!verifier.verify(response)) return;

                executeAction(player);
            } catch (Exception ignored) {}
        });
        ctx.get().setPacketHandled(true);
    }

    private void executeAction(ServerPlayer player) {
        switch (type) {
            case "remove" -> {
                if (player.getMainHandItem().getItem() instanceof Kaia)
                    player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
            }
            case "give" -> {
                // Spawn Kaia item at player position
                player.drop(new ItemStack(com.omnipotent.Omnipotent.KAIA.get()), false);
            }
        }
    }
}
