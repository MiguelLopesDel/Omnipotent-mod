package com.omnipotent.common.mixin;

import com.omnipotent.common.damage.AbsoluteOfCreatorDamage;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.common.ForgeHooks;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Port of 1.12.2 MixinForgeHooks.
 *
 * Suppresses LivingDeathEvent and LivingAttackEvent for AbsoluteOfTheCreator damage:
 *   - Other mods cannot cancel or interfere with Kaia kills.
 *   - Events are not posted at all — no handler sees them.
 *
 * 1.12.2 used @Overwrite; 1.20.1 uses @Inject at HEAD to avoid full method replacement.
 *
 * onLivingDeath return semantics: false = death proceeds, true = death cancelled.
 * onLivingAttack return semantics: true = attack allowed, false = attack cancelled.
 */
@Mixin(value = ForgeHooks.class, remap = false)
public abstract class MixinForgeHooks {

    @Inject(method = "onLivingDeath",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void suppressAbsoluteDeath(LivingEntity entity, DamageSource src,
                                              CallbackInfoReturnable<Boolean> cir) {
        if (AbsoluteOfCreatorDamage.is(src))
            cir.setReturnValue(false); // death proceeds without posting LivingDeathEvent
    }

    @Inject(method = "onLivingAttack",
            at = @At("HEAD"),
            cancellable = true,
            remap = false)
    private static void suppressAbsoluteAttack(LivingEntity entity, DamageSource src, float amount,
                                               CallbackInfoReturnable<Boolean> cir) {
        if (AbsoluteOfCreatorDamage.is(src))
            cir.setReturnValue(true); // attack allowed without posting LivingAttackEvent
    }
}
