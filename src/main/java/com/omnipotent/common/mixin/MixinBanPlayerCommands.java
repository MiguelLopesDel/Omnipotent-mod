package com.omnipotent.common.mixin;

import com.mojang.authlib.GameProfile;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.BanPlayerCommands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.Collection;

@Mixin(BanPlayerCommands.class)
public abstract class MixinBanPlayerCommands {

    @Inject(method = "banPlayers", at = @At("HEAD"), cancellable = true)
    private static void blockBanForKaia(CommandSourceStack source,
            Collection<GameProfile> profiles, @Nullable Component reason,
            CallbackInfoReturnable<Integer> cir) {
        for (GameProfile profile : profiles) {
            ServerPlayer player = source.getServer().getPlayerList().getPlayer(profile.getId());
            if (player != null && KaiaUtil.hasInInventoryKaia(player)) {
                source.getServer().getPlayerList().broadcastSystemMessage(
                        Component.literal(net.minecraft.ChatFormatting.BLACK
                                + " The player cannot be banned because he is"
                                + net.minecraft.ChatFormatting.OBFUSCATED + "GOD"), false);
                cir.setReturnValue(0);
                cir.cancel();
                return;
            }
        }
    }
}
