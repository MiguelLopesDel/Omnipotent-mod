package com.omnipotent.common.mixin;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.server.commands.KillCommand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Collection;

@Mixin(KillCommand.class)
public abstract class MixinKillCommand {

    // Block /kill for Kaia holders and Kaia item entities
    @Inject(method = "kill", at = @At("HEAD"), cancellable = true)
    private static void blockKillForKaia(CommandSourceStack source,
            Collection<? extends Entity> targets, CallbackInfoReturnable<Integer> cir) {
        targets.removeIf(entity -> {
            if (entity instanceof ItemEntity ie && ie.getItem().getItem() instanceof Kaia)
                return true;
            return KaiaUtil.hasInInventoryKaia(entity);
        });
    }
}
