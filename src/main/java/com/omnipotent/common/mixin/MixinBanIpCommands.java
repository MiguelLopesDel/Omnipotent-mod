package com.omnipotent.common.mixin;

import com.omnipotent.util.KaiaUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.BanIpCommands;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(BanIpCommands.class)
public abstract class MixinBanIpCommands {

    @Inject(method = "banIpOrName", at = @At("HEAD"), cancellable = true)
    private static void blockBanIpForKaia(CommandSourceStack source, String target,
            @Nullable Component reason, CallbackInfoReturnable<Integer> cir) {
        ServerPlayer player = source.getServer().getPlayerList().getPlayerByName(target);
        if (player != null && KaiaUtil.hasInInventoryKaia(player)) {
            source.getServer().getPlayerList().broadcastSystemMessage(
                    Component.literal(net.minecraft.ChatFormatting.BLACK
                            + " The player cannot be banned because he is"
                            + net.minecraft.ChatFormatting.OBFUSCATED + "GOD"), false);
            cir.setReturnValue(0);
            cir.cancel();
        }
    }
}
