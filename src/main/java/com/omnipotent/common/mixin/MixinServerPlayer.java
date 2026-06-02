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
        if (!KaiaUtil.hasInInventoryKaia(player)) return;

        player.setHealth(player.getMaxHealth());

        // If the player fell out of the world, teleport them back to the surface.
        // Without this, die() is cancelled every tick while the player remains below
        // the world floor, creating an infinite cancel loop.
        if (player.getY() < player.level().getMinBuildHeight()) {
            double safeY = player.level().getHeightmapPos(
                    net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                    player.blockPosition()).getY() + 1.0;
            player.teleportTo(player.getX(), safeY, player.getZ());
        }

        ci.cancel();
    }
}
