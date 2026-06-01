package com.omnipotent.common.mixin;

import com.omnipotent.acessor.IEntityPlayer;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.UtilityHelper;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Optional;

@Mixin(Player.class)
public abstract class MixinPlayer implements IEntityPlayer {

    @Unique
    private boolean renderSpecialName;
    @Unique
    private boolean hasKaia;

    // Kaia holders never die — cancel the full death sequence
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void preventPlayerDeath(DamageSource cause, CallbackInfo ci) {
        Player player = (Player)(Object)this;
        if (KaiaUtil.hasInInventoryKaia(player)) {
            player.setHealth(player.getMaxHealth());
            ci.cancel();
        }
    }

    // All damage is cancelled for Kaia holders; counter-attack if configured
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void onPlayerHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player)(Object)this;
        Optional<com.omnipotent.util.KaiaWrapper> opt = KaiaUtil.findKaiaInInventory(player);
        if (opt.isEmpty()) return;

        com.omnipotent.util.KaiaWrapper kaia = opt.get();
        Entity attacker = source.getEntity();

        if (attacker instanceof Player attackerPlayer) {
            if (kaia.getBoolean(NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack)
                    && kaia.playerIsProtected(attackerPlayer.getStringUUID())) {
                cir.setReturnValue(false);
                cir.cancel();
                return;
            }
        }

        if (kaia.getBoolean(NbtBooleanValues.counterAttack) && attacker != null) {
            attacker.kill();
        }

        cir.setReturnValue(false);
        cir.cancel();
    }

    // Kaia can never be dropped by the player (Q key / death drops)
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void preventKaiaDrop(ItemStack item, boolean dropAround, boolean traceItem,
            CallbackInfoReturnable<ItemEntity> cir) {
        if (item.getItem() instanceof Kaia) {
            cir.setReturnValue(null);
            cir.cancel();
        }
    }

    // Death inventory drops also go through the other overload — block it too
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void preventKaiaDropSimple(ItemStack item, boolean dropAround,
            CallbackInfoReturnable<ItemEntity> cir) {
        if (item.getItem() instanceof Kaia) {
            cir.setReturnValue(null);
            cir.cancel();
        }
    }

    // --- IEntityPlayer ---

    @Override public boolean renderSpecialName() { return renderSpecialName; }
    @Override public void setRenderSpecialName(boolean v) { this.renderSpecialName = v; }
    @Override public boolean hasKaia() { return hasKaia; }
    @Override public void setHasKaia(boolean v) { this.hasKaia = v; }
}
