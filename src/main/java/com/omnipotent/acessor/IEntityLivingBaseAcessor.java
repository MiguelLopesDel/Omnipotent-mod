package com.omnipotent.acessor;

import net.minecraft.world.damagesource.DamageSource;

public interface IEntityLivingBaseAcessor {
    void setlastDamageSource(DamageSource lastDamageSource);
    void setlastDamageStamp(long lastDamageStamp);
}
