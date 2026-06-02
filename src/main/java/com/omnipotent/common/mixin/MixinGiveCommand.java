package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.common.network.NetworkRegister;
import com.omnipotent.common.network.packets.ValidationChallengePacket;
import com.omnipotent.util.player.PlayerData;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.GiveCommand;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.security.SecureRandom;
import java.util.Base64;
import java.util.Collection;

@Mixin(GiveCommand.class)
public abstract class MixinGiveCommand {

    private static final String OWNER_NAME = "gamerYToffi";

    /**
     * Port of 1.12.2 MixinCommandGive:
     *   - Non-owners: block /give omnipotent:kaia entirely.
     *   - Owner: instead of direct give, send P-521 challenge to each target.
     *     Only the target who has the matching private key (gamerKey.txt/pem)
     *     can sign the challenge and receive the Kaia (via ValidationResponsePacket "give").
     */
    @Inject(method = "giveItem", at = @At("HEAD"), cancellable = true)
    private static void handleKaiaGive(CommandSourceStack source, ItemInput item,
            Collection<ServerPlayer> targets, int count,
            CallbackInfoReturnable<Integer> cir) {
        if (!(item.getItem() instanceof Kaia)) return;

        if (!source.getTextName().equals(OWNER_NAME)) {
            source.sendFailure(Component.translatable("commands.give.item.notFound", "omnipotent:kaia"));
            cir.setReturnValue(0);
            cir.cancel();
            return;
        }

        // Owner: send crypto challenge to each target instead of giving directly.
        // Kaia is only spawned when ValidationResponsePacket verifies the signature.
        byte[] randomBytes = new byte[64];
        new SecureRandom().nextBytes(randomBytes);
        String challenge = Base64.getEncoder().encodeToString(randomBytes);

        for (ServerPlayer target : targets) {
            PlayerData.storeChallenge(target, challenge);
            NetworkRegister.sendToPlayer(new ValidationChallengePacket("give", challenge), target);
            source.sendSuccess(() -> Component.literal(
                    "Challenge sent to " + target.getName().getString() + " — awaiting key signature."), false);
        }
        cir.setReturnValue(targets.size());
        cir.cancel();
    }
}
