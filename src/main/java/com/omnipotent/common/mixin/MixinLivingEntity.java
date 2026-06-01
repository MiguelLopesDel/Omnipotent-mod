package com.omnipotent.common.mixin;

import com.omnipotent.acessor.IEntityLivingBase;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;

@Mixin(LivingEntity.class)
public abstract class MixinLivingEntity implements IEntityLivingBase {

    @Shadow public int invulnerableTime;

    @Unique
    private boolean captureDropsAbsolute;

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
        // Bypass invincibility frames so damage always lands
        int saved = this.invulnerableTime;
        this.invulnerableTime = 0;
        boolean result = self.hurt(source, amount);
        // If still alive after maximum damage, force health to zero and kill
        if (!result && !self.isDeadOrDying()) {
            self.setHealth(0);
            self.kill();
            result = true;
        }
        if (!result) this.invulnerableTime = saved;
        return result;
    }

    @Override
    public void onAbsoluteDeath(DamageSource cause) {
        LivingEntity self = (LivingEntity)(Object)this;
        // Force the entity to die regardless of current state
        this.invulnerableTime = 0;
        self.setHealth(0);
        self.kill();
        self.die(cause);
    }

    @Override
    public void setAbsoluteHealth(float health) {
        ((LivingEntity)(Object)this).setHealth(health);
    }
}
