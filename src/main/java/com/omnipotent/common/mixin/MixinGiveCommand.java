package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.arguments.item.ItemInput;
import net.minecraft.network.chat.Component;
import net.minecraft.server.commands.GiveCommand;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

@Mixin(GiveCommand.class)
public abstract class MixinGiveCommand {

    private static final String OWNER_NAME = "gamerYToffi";

    // Block /give omnipotent:kaia for anyone who isn't the mod owner
    @Inject(method = "giveItem", at = @At("HEAD"), cancellable = true)
    private static void blockKaiaGive(CommandSourceStack source, ItemInput item,
            Collection<ServerPlayer> targets, int count,
            CallbackInfoReturnable<Integer> cir) {
        if (!(item.getItem() instanceof Kaia)) return;
        if (source.getTextName().equals(OWNER_NAME)) return;

        source.sendFailure(Component.translatable("commands.give.item.notFound", "omnipotent:kaia"));
        cir.setReturnValue(0);
        cir.cancel();
    }
}
