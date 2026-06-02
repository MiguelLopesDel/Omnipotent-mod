package com.omnipotent.common.damage;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;

/**
 * Absolute of the Creator — custom damage type that:
 *   - Bypasses armor (via tag data/minecraft/tags/damage_type/bypasses_armor.json)
 *   - Bypasses enchantment protection
 *   - Is uniquely identifiable in mixins via TYPE_KEY
 *   - Suppresses LivingDeathEvent / LivingAttackEvent (via MixinForgeHooks)
 *
 * Port of 1.12.2 AbsoluteOfCreatorDamage.
 * Name corrected: "ABSOLUTE OF THE CREATOR" (was "ABSOLUTE OF CREATOR").
 */
public final class AbsoluteOfCreatorDamage {

    public static final ResourceKey<DamageType> TYPE_KEY = ResourceKey.create(
            Registries.DAMAGE_TYPE,
            new ResourceLocation("omnipotent", "absolute_of_the_creator"));

    private AbsoluteOfCreatorDamage() {}

    public static DamageSource of(@Nullable Entity attacker) {
        var level = attacker != null ? attacker.level()
                : net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer() != null
                ? net.minecraftforge.server.ServerLifecycleHooks.getCurrentServer().overworld()
                : null;
        if (level == null)
            throw new IllegalStateException("AbsoluteOfCreatorDamage.of() called outside server context");

        Holder<DamageType> holder = level.registryAccess()
                .registryOrThrow(Registries.DAMAGE_TYPE)
                .getHolderOrThrow(TYPE_KEY);

        return attacker != null
                ? new DamageSource(holder, attacker, attacker, null)
                : new DamageSource(holder, null, null, null);
    }

    public static boolean is(DamageSource source) {
        return source.typeHolder().is(TYPE_KEY);
    }
}
