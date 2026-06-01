package com.omnipotent.acessor;

import net.minecraft.world.damagesource.DamageSource;

public interface IEntityLivingBase {
    boolean isCaptureDropsAbsolute();
    void setCaptureDropsAbsolute(boolean capture);
    boolean absoluteAttackEntityFrom(DamageSource source, float amount);
    void onAbsoluteDeath(DamageSource cause);
    void setAbsoluteHealth(float health);
}
