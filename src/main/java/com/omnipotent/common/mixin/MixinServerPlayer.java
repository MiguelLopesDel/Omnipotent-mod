package com.omnipotent.common.mixin;

import com.omnipotent.common.capability.ModCapabilities;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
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
        // Step 1 — port of 1.12.2 MixinEntityPlayerMp.onDeath() first check:
        // Player has Kaia in inventory → unconditional immortality.
        if (KaiaUtil.hasInInventoryKaia(player)) {
            player.setHealth(player.getMaxHealth());
            if (player.getY() < player.level().getMinBuildHeight()) {
                double safeY = player.level().getHeightmapPos(
                        net.minecraft.world.level.levelgen.Heightmap.Types.WORLD_SURFACE,
                        player.blockPosition()).getY() + 1.0;
                player.teleportTo(player.getX(), safeY, player.getZ());
            }
            ci.cancel();
            return;
        }

        // Step 3 — port of 1.12.2 MixinEntityPlayerMp.onDeath() rescueBeforeDeath check:
        // Player has no Kaia in inventory but has one in the brand list with the flag set.
        // Return Kaias from brand list to inventory, restore health, cancel death.
        // (Step 2 — ForgeHooks.onLivingDeath / LivingDeathEvent — is handled by the event system.)
        var cap = player.getCapability(ModCapabilities.KAIA_BRAND).orElse(null);
        if (cap == null || cap.peekKaias().isEmpty()) return;
        boolean shouldRescue = cap.peekKaias().stream()
                .anyMatch(k -> new KaiaWrapper(k).getBoolean(NbtBooleanValues.rescueBeforeDeath));
        if (!shouldRescue) return;

        for (var kaia : cap.popAllKaias()) {
            if (!player.getInventory().add(kaia))
                player.drop(kaia, false);
        }
        player.setHealth(player.getMaxHealth());
        ci.cancel();
    }
}
