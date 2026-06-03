package com.omnipotent.common.mixin;

import com.omnipotent.acessor.IEntityLivingBase;
import com.omnipotent.acessor.IEntityLivingBaseAcessor;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.GameRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(LivingEntity.class)
public abstract class MixinLivingEntity implements IEntityLivingBase, IEntityLivingBaseAcessor {

    @Shadow @Final private static EntityDataAccessor<Float> DATA_HEALTH_ID;

    // True while an absolute kill is in progress — used by dropAllDeathLoot redirects
    // to bypass shouldDropLoot() and doMobLoot gamerule checks (port of 1.12.2 captureDropsAbsolute).
    @Unique private boolean omnipotentForceDrops = false;

    @Unique
    private boolean captureDropsAbsolute;

    // Shadowed for onAbsoluteDeath vanilla-die replication
    @Shadow protected boolean dead;
    @Shadow protected int deathScore;
    @Shadow @Nullable public abstract LivingEntity getKillCredit();
    @Shadow protected abstract void createWitherRose(@Nullable LivingEntity source);
    @Shadow protected abstract void dropAllDeathLoot(DamageSource source);

    // Shadowed for creditKillToPlayer — equivalent of 1.12.2 setRecentlyHit(60)
    @Shadow @Nullable protected Player lastHurtByPlayer;
    @Shadow protected int lastHurtByPlayerTime;
    @Shadow public abstract void setLastHurtByMob(@Nullable LivingEntity mob);

    // Shadowed for IEntityLivingBaseAcessor — mirrors 1.12.2 setlastDamageSource/setlastDamageStamp
    @Shadow @Nullable private DamageSource lastDamageSource;
    @Shadow private long lastDamageStamp;

    // ---- cantRespawn health lock (port of 1.12.2 MixinEntityLivingBase) ----

    /**
     * Port of 1.12.2 MixinEntityLivingBase.getHealth() @Overwrite:
     *   - Kaia holder → always report 20 (never show "dying" state)
     *   - Player in cantRespawn list (no Kaia) → report 0 (trigger die() every tick → permanent death)
     */
    @Inject(method = "getHealth", at = @At("HEAD"), cancellable = true)
    private void lockHealthForBannedOrKaia(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self.level().isClientSide) return;
        if (!(self instanceof Player player)) return;
        if (KaiaUtil.hasInInventoryKaia(player)) {
            cir.setReturnValue(20f);
            cir.cancel();
            return;
        }
        if (com.omnipotent.ServerConfig.isPlayerBanned(player.getStringUUID())) {
            cir.setReturnValue(0f);
            cir.cancel();
        }
    }

    /**
     * Port of 1.12.2 MixinEntityLivingBase.getMaxHealth() @Overwrite:
     *   - Player in cantRespawn list (no Kaia) → return 0 so setHealth() is clamped to 0.
     *
     * Works together with lockHealthForBannedOrKaia: getMaxHealth()=0 ensures
     * any call to setHealth() on a banned player also resolves to 0.
     */
    @Inject(method = "getMaxHealth", at = @At("HEAD"), cancellable = true)
    private void lockMaxHealthForBanned(CallbackInfoReturnable<Float> cir) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self.level().isClientSide) return;
        if (!(self instanceof Player player)) return;
        if (KaiaUtil.hasInInventoryKaia(player)) {
            cir.setReturnValue(20f);
            cir.cancel();
            return;
        }
        if (com.omnipotent.ServerConfig.isPlayerBanned(player.getStringUUID())) {
            cir.setReturnValue(0f);
            cir.cancel();
        }
    }

    /**
     * Port of 1.12.2 MixinEntityLivingBase.setHealth() @Overwrite:
     * Forces the internal DataParameter to 20 for Kaia holders so the client-side
     * health bar always shows full hearts. Without this, damage calls setHealth(<20)
     * which syncs to the client and visually empties the bar even though the player
     * is invincible (getHealth() only overrides on the server side).
     */
    @Inject(method = "setHealth", at = @At("HEAD"), cancellable = true)
    private void lockSetHealthForKaia(float health, CallbackInfo ci) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (!(self instanceof Player player)) return;
        if (!KaiaUtil.hasInInventoryKaia(player)) return;
        self.getEntityData().set(DATA_HEALTH_ID, self.getMaxHealth());
        ci.cancel();
    }

    // Block effects that Kaia's owner has blacklisted
    @Inject(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z",
            at = @At("HEAD"), cancellable = true)
    private void cancelBlockedEffects(MobEffectInstance effectInstance, @Nullable Entity source,
            CallbackInfoReturnable<Boolean> cir) {
        LivingEntity self = (LivingEntity)(Object)this;
        if (self instanceof Player player && KaiaUtil.effectIsBlockedByKaia(player, effectInstance.getEffect())) {
            cir.setReturnValue(false);
            cir.cancel();
        }
    }

    // --- IEntityLivingBase ---

    @Override
    public boolean isCaptureDropsAbsolute() { return captureDropsAbsolute; }

    @Override
    public void setCaptureDropsAbsolute(boolean capture) { this.captureDropsAbsolute = capture; }

    @Override
    public boolean absoluteAttackEntityFrom(DamageSource source, float amount) {
        LivingEntity self = (LivingEntity)(Object)this;
        Entity entity = (Entity)(Object)this;
        int saved = entity.invulnerableTime;
        entity.invulnerableTime = 0;
        omnipotentForceDrops = com.omnipotent.common.damage.AbsoluteOfCreatorDamage.is(source);
        boolean result = self.hurt(source, amount);
        if (!result && !self.isDeadOrDying()) {
            self.getEntityData().set(DATA_HEALTH_ID, 0f);
            self.kill();
            result = true;
        }
        omnipotentForceDrops = false;
        if (!result) entity.invulnerableTime = saved;
        return result;
    }

    @Override
    public void onAbsoluteDeath(DamageSource cause) {
        LivingEntity self = (LivingEntity)(Object)this;
        Entity asEntity = (Entity)(Object)this;

        // MixinForgeHooks prevents LivingDeathEvent from being cancelled for AbsoluteOfCreatorDamage,
        // but we still call onLivingDeath so other mod hooks (logging, stats, etc.) run normally.
        if (net.minecraftforge.common.ForgeHooks.onLivingDeath(self, cause)) return;
        if (asEntity.isRemoved() || this.dead) return;

        asEntity.invulnerableTime = 0;
        self.getEntityData().set(DATA_HEALTH_ID, 0f);

        // Replicate LivingEntity.die() body directly — bypasses subclass overrides of die() that
        // might prevent death (e.g. boss mobs that override die() without calling super).
        Entity killer = cause.getEntity();
        LivingEntity killCredit = this.getKillCredit();
        if (this.deathScore >= 0 && killCredit != null) {
            killCredit.awardKillScore(self, this.deathScore, cause);
        }
        if (self.isSleeping()) self.stopSleeping();

        this.dead = true;
        self.getCombatTracker().recheckStatus();

        net.minecraft.world.level.Level level = self.level();
        if (level instanceof net.minecraft.server.level.ServerLevel serverLevel) {
            omnipotentForceDrops = true;
            if (killer == null || killer.killedEntity(serverLevel, self)) {
                self.gameEvent(net.minecraft.world.level.gameevent.GameEvent.ENTITY_DIE);
                this.dropAllDeathLoot(cause);
                this.createWitherRose(killCredit);
            }
            omnipotentForceDrops = false;
            level.broadcastEntityEvent(self, (byte) 3);
        }
        self.setPose(net.minecraft.world.entity.Pose.DYING);
    }

    // --- Port of 1.12.2 captureDropsAbsolute: force drops on absolute kills ---
    // Bypasses shouldDropLoot() — ensures drops even if entity wasn't "recently hit"
    @Shadow protected abstract boolean shouldDropLoot();

    @Redirect(method = "dropAllDeathLoot",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/LivingEntity;shouldDropLoot()Z"))
    private boolean omnipotentShouldDropLoot(LivingEntity self) {
        return omnipotentForceDrops || this.shouldDropLoot();
    }

    // Bypasses doMobLoot gamerule — ensures drops regardless of server config
    @Redirect(method = "dropAllDeathLoot",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/GameRules;getBoolean(Lnet/minecraft/world/level/GameRules$Key;)Z"))
    private boolean omnipotentDoMobLoot(GameRules rules, GameRules.Key<GameRules.BooleanValue> key) {
        return omnipotentForceDrops || rules.getBoolean(key);
    }

    // TODO: port de 1.12.2 MixinEntityLivingBase @WrapOperation em prevCameraPitch —
    // impedia que mods manipulassem a câmera de Kaia holders (limitava a variação de
    // prevCameraPitch a 5.0F por tick). Ficou mal implementado na 1.12.2 e o campo
    // prevCameraPitch não existe mais em LivingEntity na 1.20.1 (movido para o cliente).
    // Reativar quando houver um caminho claro para o equivalente 1.20.1.

    @Override
    public void setAbsoluteHealth(float health) {
        // Write directly to the DataParameter, bypassing setHealth() and any other
        // overrides/injects (including our own lockSetHealthForKaia).
        LivingEntity self = (LivingEntity)(Object)this;
        self.getEntityData().set(DATA_HEALTH_ID, Mth.clamp(health, 0.0F, self.getMaxHealth()));
    }

    /**
     * Explicitly credits this kill to {@code player} for loot-table resolution.
     * Sets lastHurtByPlayer (player kill credit + advancements) and lastHurtByMob
     * (KILLER_ENTITY loot context param → looting enchantment level).
     * Mirrors the 1.12.2 killMobs() explicit setRecentlyHit(60) call.
     */
    @Override
    public void creditKillToPlayer(Player player) {
        this.lastHurtByPlayer = player;
        this.lastHurtByPlayerTime = 100;
        this.setLastHurtByMob(player);
    }

    // --- IEntityLivingBaseAcessor ---

    @Override
    public void setlastDamageSource(DamageSource lastDamageSource) {
        this.lastDamageSource = lastDamageSource;
    }

    @Override
    public void setlastDamageStamp(long lastDamageStamp) {
        this.lastDamageStamp = lastDamageStamp;
    }
}
