package com.omnipotent.common.mixin;

import net.minecraft.world.item.enchantment.EnchantmentHelper;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/**
 * Removes the 255 cap on enchantment level reads.
 *
 * Vanilla EnchantmentHelper.getEnchantmentLevel(CompoundTag) does:
 *   return Mth.clamp(compoundTag.getInt("lvl"), 0, 255);
 *
 * The NBT "lvl" is stored as a Short (max 32767) but the read always clamps
 * to 255, silently discarding levels above that.
 *
 * @ModifyConstant replaces just the 255 literal with Short.MAX_VALUE (32767)
 * without touching the rest of the method.
 */
@Mixin(EnchantmentHelper.class)
public class MixinEnchantmentHelper {

    @ModifyConstant(
            method = "getEnchantmentLevel(Lnet/minecraft/nbt/CompoundTag;)I",
            constant = @Constant(intValue = 255)
    )
    private static int uncapEnchantmentLevel(int ignored) {
        return Short.MAX_VALUE; // 32767 — true NBT Short maximum
    }
}
