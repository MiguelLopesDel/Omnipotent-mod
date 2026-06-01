package com.omnipotent.integration;

import com.omnipotent.util.KaiaWrapper;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.fml.ModList;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.Optional;
import java.util.Random;

/**
 * Optional Draconic Evolution integration via reflection.
 * No DE classes on the compile classpath — works if DE is present at runtime,
 * fails silently if it isn't.
 *
 * Port of 1.12.2 KaiaUtil.setReaperEnchant():
 *   Kaia with Reaper enchantment has a chance to drop a DE mob soul when killing.
 *   Chance = 1 in (DEConfig.soulDropChance / (reaperLevel + 5)).
 */
public final class DragonicIntegration {

    public static final String MODID = "draconicevolution";

    private DragonicIntegration() {}

    public static boolean isLoaded() {
        return ModList.get().isLoaded(MODID);
    }

    /**
     * Try to drop a mob soul. Returns the ItemStack if the roll succeeds, null otherwise.
     */
    @Nullable
    public static ItemStack tryGetSoulDrop(LivingEntity target, Player killer, KaiaWrapper kaia) {
        if (!isLoaded()) return null;
        try {
            return computeSoul(target, kaia);
        } catch (Throwable t) {
            return null;
        }
    }

    private static ItemStack computeSoul(LivingEntity target, KaiaWrapper kaia) throws Exception {
        // --- 1. Get Reaper enchantment level ---
        int reaperLevel = 0;
        try {
            Class<?> deContent = Class.forName("com.brandon3055.draconicevolution.init.DEContent");
            Object reaperRegObj = deContent.getField("ENCHANTMENT_REAPER").get(null);
            Enchantment reaperEnch = (Enchantment)
                    reaperRegObj.getClass().getMethod("get").invoke(reaperRegObj);
            if (reaperEnch != null)
                reaperLevel = EnchantmentHelper.getItemEnchantmentLevel(reaperEnch, kaia.getStack());
        } catch (Throwable ignored) {}

        // --- 2. Check drop chance ---
        int soulDropChance = 1000; // default fallback
        try {
            Class<?> config = Class.forName("com.brandon3055.draconicevolution.DEConfig");
            soulDropChance = config.getField("soulDropChance").getInt(null);
        } catch (Throwable ignored) {}

        int divisor = reaperLevel + 5;
        if (new Random().nextInt(Math.max(soulDropChance / divisor, 1)) != 0) return null;

        // --- 3. Get soul item from entity ---
        Class<?> deContent = Class.forName("com.brandon3055.draconicevolution.init.DEContent");
        Object mobSoulRegObj = deContent.getField("MOB_SOUL").get(null);
        Object mobSoulItem = mobSoulRegObj.getClass().getMethod("get").invoke(mobSoulRegObj);

        Method getSoul = mobSoulItem.getClass().getMethod(
                "getSoulFromEntity", net.minecraft.world.entity.Entity.class, boolean.class);
        ItemStack soul = (ItemStack) getSoul.invoke(mobSoulItem, target, false);

        return (soul != null && !soul.isEmpty()) ? soul : null;
    }
}
