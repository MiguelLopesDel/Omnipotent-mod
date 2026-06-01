package com.omnipotent.common.damage;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;

/**
 * Absolute-of-Creator damage — bypasses all armor, enchantments, invincibility,
 * and resistance. Used by KaiaEntity attack collisions.
 *
 * Port of 1.12.2 AbsoluteOfCreatorDamage.
 * In 1.20.1: DamageSource is a final record — we create a magic-typed
 * source attributed to the attacker entity. MAGIC bypasses armor/protection.
 */
public final class AbsoluteOfCreatorDamage {

    private AbsoluteOfCreatorDamage() {}

    public static DamageSource of(@Nullable Entity attacker) {
        if (attacker == null) {
            // No attacker available — use the server overworld as fallback level
            var server = net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer();
            if (server != null) {
                var overworld = server.overworld();
                return overworld.damageSources().magic();
            }
            // Truly unreachable in normal gameplay; satisfies the compiler
            throw new IllegalStateException("AbsoluteOfCreatorDamage.of(null) called outside server context");
        }
        var holder = attacker.level().damageSources().magic().typeHolder();
        return new DamageSource(holder, attacker, attacker, null);
    }
}
