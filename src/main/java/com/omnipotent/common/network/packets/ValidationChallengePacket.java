package com.omnipotent.common.network.packets;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.network.NetworkEvent;

import java.util.function.Supplier;

/**
 * S2C — Server sends a cryptographic challenge to the target player.
 * Client must sign it with the private key stored in gamerKey.txt / gamerKey.pem
 * and reply with ValidationResponsePacket.
 *
 * Port of 1.12.2 ValidationPacket (server→client direction).
 */
public record ValidationChallengePacket(String type, String challenge) {

    public static ValidationChallengePacket decode(FriendlyByteBuf buf) {
        return new ValidationChallengePacket(buf.readUtf(), buf.readUtf());
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(type);
        buf.writeUtf(challenge);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(this::handleClient);
        ctx.get().setPacketHandled(true);
    }

    @OnlyIn(Dist.CLIENT)
    private void handleClient() {
        signAndRespond(type, challenge);
    }

    @OnlyIn(Dist.CLIENT)
    private static void signAndRespond(String type, String challenge) {
        try {
            // Read private key from gamerKey.txt or gamerKey.pem in the game directory
            java.nio.file.Path dir = net.minecraft.client.Minecraft.getInstance().gameDirectory.toPath();
            java.nio.file.Path keyTxt = dir.resolve("gamerKey.txt");
            java.nio.file.Path keyPem = dir.resolve("gamerKey.pem");
            java.nio.file.Path keyFile = java.nio.file.Files.exists(keyTxt) ? keyTxt
                    : java.nio.file.Files.exists(keyPem) ? keyPem : null;
            if (keyFile == null) return;

            byte[] decoded = java.util.Base64.getDecoder().decode(java.nio.file.Files.readAllBytes(keyFile));
            java.security.KeyFactory kf = java.security.KeyFactory.getInstance("EC");
            java.security.PrivateKey privateKey = kf.generatePrivate(
                    new java.security.spec.PKCS8EncodedKeySpec(decoded));

            java.security.Signature sig = java.security.Signature.getInstance("SHA512withECDSA");
            sig.initSign(privateKey);
            sig.update(challenge.getBytes());
            byte[] signature = sig.sign();

            com.omnipotent.common.network.NetworkRegister.sendToServer(
                    new ValidationResponsePacket(type, signature));
        } catch (Exception ignored) {}
    }
}
