package com.omnipotent.common.mixin;

import com.omnipotent.acessor.IEntityPlayer;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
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

    @Unique private boolean renderSpecialName;
    @Unique private boolean hasKaia;

    // ---- Death prevention ----

    // Kaia holders never die — cancel the full death sequence
    @Inject(method = "die", at = @At("HEAD"), cancellable = true)
    private void preventPlayerDeath(DamageSource cause, CallbackInfo ci) {
        Player player = (Player)(Object)this;
        if (KaiaUtil.hasInInventoryKaia(player)) {
            player.setHealth(player.getMaxHealth());
            ci.cancel();
        }
    }

    // ---- Damage / counter-attack ----

    // All damage is cancelled for Kaia holders; counter-attack if configured
    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true)
    private void onPlayerHurt(DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        Player player = (Player)(Object)this;
        Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInInventory(player);
        if (opt.isEmpty()) return;

        KaiaWrapper kaia = opt.get();
        Entity attacker = source.getEntity();

        if (attacker instanceof Player attackerPlayer) {
            if (kaia.getBoolean(NbtBooleanValues.playersWhoShouldNotBeKilledInCounterAttack)
                    && kaia.playerIsProtected(attackerPlayer.getStringUUID())) {
                // Decrement the forgiveness counter for this protected player.
                // playerDontKillInDirectAttackCount shares the same NBT key as the boolean flag
                // (stored as a byte). Each time the protected player attacks, count goes down;
                // when it reaches 0 the flag becomes false and counter-attack is allowed.
                decrementProtectedPlayerCount(kaia, attackerPlayer);
                cir.setReturnValue(false);
                cir.cancel();
                return;
            }
        }

        if (kaia.getBoolean(NbtBooleanValues.counterAttack) && attacker != null) {
            KaiaUtil.killChoice(attacker, player, kaia);
        }

        cir.setReturnValue(false);
        cir.cancel();
    }

    // ---- Kaia drop protection ----

    /**
     * Kaia can only be dropped by the player's own voluntary action (Q key).
     * Voluntary drops come from net.minecraft.* callers (ServerGamePacketListenerImpl).
     * External mods calling player.drop(kaiaStack, ...) directly are blocked.
     *
     * Matches 1.12.2 cancelExecution() / dropItem() mixin logic.
     */
    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;ZZ)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void guardKaiaDrop(ItemStack item, boolean dropAround, boolean traceItem,
            CallbackInfoReturnable<ItemEntity> cir) {
        if (item.getItem() instanceof Kaia && isExternalCaller()) {
            cir.setReturnValue(null);
            cir.cancel();
        }
    }

    @Inject(method = "drop(Lnet/minecraft/world/item/ItemStack;Z)Lnet/minecraft/world/entity/item/ItemEntity;",
            at = @At("HEAD"), cancellable = true)
    private void guardKaiaDropSimple(ItemStack item, boolean dropAround,
            CallbackInfoReturnable<ItemEntity> cir) {
        if (item.getItem() instanceof Kaia && isExternalCaller()) {
            cir.setReturnValue(null);
            cir.cancel();
        }
    }

    // ---- Direct entity attack ----

    /**
     * Intercept Player.attack(Entity) when Kaia is in main hand.
     * Replaces the vanilla pickaxe-damage attack with an absolute kill, mirroring
     * the 1.12.2 MixinEntityPlayer.attackEntity injection.
     *
     * - Kills the directly targeted entity with directAttack=true so that
     *   playerDontKillInDirectAttack is respected for protected players.
     * - Triggers killArea() for the cone area-kill (rangeAttack > 5).
     * - Cancels the vanilla attack entirely so the pickaxe swing is suppressed.
     */
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void onKaiaDirectAttack(Entity target, CallbackInfo ci) {
        Player player = (Player)(Object)this;
        if (player.level().isClientSide) return;
        Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInMainHand(player);
        if (opt.isEmpty()) return;

        KaiaWrapper kaia = opt.get();
        KaiaUtil.killChoice(target, player, kaia, true);
        KaiaUtil.killArea(player, kaia);
        ci.cancel();
    }

    /**
     * Decrements the forgiveness counter for {@code attacker} in the Kaia NBT.
     * The counter is stored as a byte at the same key as {@code playerDontKillInDirectAttack}.
     * When it reaches 0 the player is no longer shielded from counter-attacks.
     * Mirrors 1.12.2 MixinEntityPlayer counter-hit logic.
     */
    @Unique
    private static void decrementProtectedPlayerCount(KaiaWrapper kaia, Player attacker) {
        String key = com.omnipotent.constant.NbtBooleanValues.playerDontKillInDirectAttack.getValue();
        net.minecraft.nbt.CompoundTag nbt = kaia.getNbt();
        int current = nbt.getByte(key) & 0xFF; // read as unsigned byte
        if (current <= 0) return;
        int next = current - 1;
        nbt.putByte(key, (byte) next); // 0 → getBoolean() returns false → no longer protected
    }

    /**
     * Returns true if the call originates from code OUTSIDE minecraft/forge/omnipotent.
     * Stack depth: [0]=getStackTrace [1]=isExternalCaller [2]=inject proxy [3]=Player.drop [4]=caller
     */
    @Unique
    private static boolean isExternalCaller() {
        StackTraceElement[] trace = Thread.currentThread().getStackTrace();
        if (trace.length > 4) {
            String caller = trace[4].getClassName();
            return !caller.startsWith("net.minecraft")
                    && !caller.startsWith("net.minecraftforge")
                    && !caller.startsWith("com.omnipotent");
        }
        return false;
    }

    // ---- IEntityPlayer ----

    @Override public boolean renderSpecialName() { return renderSpecialName; }
    @Override public void setRenderSpecialName(boolean v) { this.renderSpecialName = v; }
    @Override public boolean hasKaia() { return hasKaia; }
    @Override public void setHasKaia(boolean v) { this.hasKaia = v; }
}
