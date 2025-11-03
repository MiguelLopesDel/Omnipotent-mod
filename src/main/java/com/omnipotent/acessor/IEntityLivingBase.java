package com.omnipotent.acessor;

import net.minecraft.util.DamageSource;

public interface IEntityLivingBase {

    boolean isCaptureDropsAbsolute();
    void setCaptureDropsAbsolute(boolean capture);
    boolean absoluteAttackEntityFrom(DamageSource source, float amount);
    void onAbsoluteDeath(DamageSource cause);
    void setAbsoluteHealth(float health);
    //apenas para compilação
    boolean isLoliDead();
    int loliDeathTime();
    boolean loliCool();
    void isLoliDead(boolean b);
    void loliCool(boolean b);
}
