package com.omnipotent.integration;

import com.brandon3055.draconicevolution.DEConfig;
import com.brandon3055.draconicevolution.init.DEContent;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.util.Random;

/**
 * Optional Draconic Evolution integration — direct calls, no reflection.
 * Compiled against DE via modCompileOnly; all fields/methods verified public.
 * Guarded at runtime by ModList.isLoaded() — no-op if DE is absent.
 *
 * Port of 1.12.2 KaiaUtil.setReaperEnchant():
 *   Kaia with Reaper enchantment has a chance to drop a DE mob soul when killing.
 *   Mob:    chance = 1 in (DEConfig.soulDropChance / (reaperLevel + 5))
 *   Animal: chance = 1 in (DEConfig.passiveSoulDropChance / (reaperLevel + 5))
 */
public final class DragonicIntegration {

    public static final String MODID = "draconicevolution";
    private static final Random RANDOM = new Random();

    private DragonicIntegration() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MODID);
    }

    /**
     * Try to drop a mob soul from the killed entity.
     * Returns the soul ItemStack if the roll succeeds, null otherwise.
     */
    @Nullable
    public static ItemStack tryGetSoulDrop(LivingEntity target, Player killer, KaiaWrapper kaia) {
        if (!isLoaded()) return null;

        int reaperLevel = EnchantmentHelper.getItemEnchantmentLevel(
                DEContent.ENCHANTMENT_REAPER.get(), kaia.getStack());
        int divisor = reaperLevel + 5;

        boolean isAnimal = target instanceof Animal;
        int dropChance = isAnimal ? DEConfig.passiveSoulDropChance : DEConfig.soulDropChance;

        if (RANDOM.nextInt(Math.max(dropChance / divisor, 1)) != 0) return null;

        ItemStack soul = DEContent.MOB_SOUL.get().getSoulFromEntity(target, false);
        return (soul != null && !soul.isEmpty()) ? soul : null;
    }
}
