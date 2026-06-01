package com.omnipotent.acessor;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.player.Player;

public interface IEntityLivingBase {
    boolean isCaptureDropsAbsolute();
    void setCaptureDropsAbsolute(boolean capture);
    boolean absoluteAttackEntityFrom(DamageSource source, float amount);
    void onAbsoluteDeath(DamageSource cause);
    void setAbsoluteHealth(float health);
    /**
     * Explicitly marks this entity as recently hurt by {@code player} for loot-table purposes.
     * Equivalent to the 1.12.2 {@code setRecentlyHit(60)} call in killMobs().
     * Ensures player-attributed drops (looting enchantment, player-only loot) even when the
     * kill bypasses the normal hurt() path (e.g. absoluteAttackEntityFrom fallback).
     */
    void creditKillToPlayer(Player player);
}
