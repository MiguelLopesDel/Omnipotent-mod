package com.omnipotent.common.mixin;

import com.omnipotent.util.KaiaUtil;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerPlayer.class)
public abstract class MixinServerPlayer {

    // Server-side death: prevent the full death sequence (packets, respawn, drops)
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void preventServerDeath(DamageSource cause, CallbackInfo ci) {
        ServerPlayer player = (ServerPlayer)(Object)this;
        if (KaiaUtil.hasInInventoryKaia(player)) {
            player.setHealth(player.getMaxHealth());
            ci.cancel();
        }
    }
}
