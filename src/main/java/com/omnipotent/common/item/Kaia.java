package com.omnipotent.common.item;

import com.mojang.logging.LogUtils;
import com.omnipotent.common.backpack.InventoryKaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.constant.NbtNumberValues;
import com.omnipotent.constant.NbtStringValues;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.*;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraftforge.common.ForgeMod;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.*;

import static com.omnipotent.constant.NbtBooleanValues.*;
import static com.omnipotent.constant.NbtNumberValues.*;
import static com.omnipotent.util.KaiaConstantsNbt.*;

/**
 * Kaia — the supreme power item of the Omnipotent mod.
 *
 * Port from 1.12.2. All NBT access goes through {@link KaiaWrapper}.
 */
public class Kaia extends PickaxeItem {

    public static final String NAME = "kaia";
    public static final OmnipotentTier TIER = new OmnipotentTier();
    private static final Logger LOGGER = LogUtils.getLogger();

    private static final int REPAIR_COST = 1_000_000_000;

    public Kaia() {
        super(TIER, 0, -2.4f, new Properties()
                .rarity(Rarity.EPIC)
                .fireResistant()
                .setNoRepair());
    }

    // =====================================================================
    // INVENTORY TICK
    // =====================================================================

    @Override
    public void inventoryTick(ItemStack stack, Level level, Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof Player player)) return;

        KaiaWrapper wrapper = new KaiaWrapper(stack);

        nbtManager(wrapper, entity);

        if (!wrapper.isOwner(player)) {
            ejectFromNonOwner(stack, level, player, wrapper);
            return;
        }

        energyManager(wrapper, player);
        manaManager(wrapper, player);
        moveAllItemsToPlayer(wrapper, player);
        managerPotion(wrapper, player);
        customNameManager(wrapper, player);
        KaiaUtil.killInAreaConstantly(player, wrapper);
    }

    // =====================================================================
    // NBT INITIALIZATION
    // =====================================================================

    private static void nbtManager(KaiaWrapper w, Entity entity) {
        CompoundTag tag = w.getNbt();

        // Identity UUID
        if (!tag.hasUUID("identify"))
            tag.putUUID("identify", UUID.randomUUID());

        // Boolean flags — all false by default except killFriendEntities
        for (NbtBooleanValues flag : NbtBooleanValues.values()) {
            if (!tag.contains(flag.getValue())) {
                boolean defaultValue = flag == killFriendEntities;
                tag.putBoolean(flag.getValue(), defaultValue);
            }
        }

        // Integer defaults
        checkAndSetInt(tag, blockBreakArea.getValue(), 1);
        checkAndSetInt(tag, rangeAttack.getValue(), 1);
        checkAndSetIntMin(tag, blockReachDistance.getValue(), 5, 1);
        setIfMissing(tag, rangeAutoKill.getValue(), 0);
        setIfMissing(tag, chargeEnergyInBlocksAround.getValue(), 0);
        setIfMissing(tag, chargeManaInBlocksAround.getValue(), 0);
        setIfMissing(tag, teleportAllItemsToBackpack.getValue(), 0);
        setIfMissing(tag, optionOfColor.getValue(), 0);
        if (tag.getInt(maxCountSlot.getValue()) < 1)
            tag.putInt(maxCountSlot.getValue(), 200_000_000);
        int color = tag.getInt(optionOfColor.getValue());
        if (color < 0 || color > 3)
            tag.putInt(optionOfColor.getValue(), 0);

        // Lists
        if (!tag.contains(playersDontKill)) tag.put(playersDontKill, new ListTag());
        if (!tag.contains(entitiesCantKill)) tag.put(entitiesCantKill, new ListTag());
        if (!tag.contains(effectsBlockeds)) tag.put(effectsBlockeds, new ListTag());
        if (!tag.contains(bannedGuis)) tag.put(bannedGuis, new ListTag());
        if (!tag.contains(bannedItems)) tag.put(bannedItems, new ListTag());

        // Coordinates
        if (!tag.contains(listOfCoordenatesKaia))
            tag.putIntArray(listOfCoordenatesKaia, new int[]{0, 300, 0});

        // Custom player name
        if (!tag.contains(NbtStringValues.customPlayerName.getValue()))
            tag.putString(NbtStringValues.customPlayerName.getValue(), "");

        // Repair cost
        if (!tag.contains("RepairCost") || tag.getInt("RepairCost") != REPAIR_COST)
            tag.putInt("RepairCost", REPAIR_COST);

        // Owner — claimed on first tick
        w.createOwnerIfNecessary(entity);
    }

    private static void checkAndSetInt(CompoundTag tag, String key, int minValue) {
        if (!tag.contains(key) || tag.getInt(key) < minValue)
            tag.putInt(key, minValue);
    }

    private static void checkAndSetIntMin(CompoundTag tag, String key, int defaultValue, int min) {
        if (!tag.contains(key) || tag.getInt(key) < min)
            tag.putInt(key, defaultValue);
    }

    private static void setIfMissing(CompoundTag tag, String key, int value) {
        if (!tag.contains(key)) tag.putInt(key, value);
    }

    // =====================================================================
    // OWNER VALIDATION
    // =====================================================================

    private void ejectFromNonOwner(ItemStack stack, Level level, Player player, KaiaWrapper wrapper) {
        CompoundTag tag = wrapper.getNbt();
        tag.putBoolean("noowner", true);
        var copy = stack.copy();
        stack.setCount(0);
        level.addFreshEntity(new ItemEntity(level,
                player.getX(), player.getY() + 5, player.getZ(), copy));
    }

    // =====================================================================
    // ENERGY MANAGEMENT
    // =====================================================================

    private void energyManager(KaiaWrapper wrapper, Player player) {
        if (wrapper.getBoolean(chargeEnergyItemsInInventory))
            chargeEnergyItems(player);

        int range = wrapper.getInteger(chargeEnergyInBlocksAround);
        if (range > 1)
            chargeEnergyInBlocksAround(player, range);
    }

    private void chargeEnergyItems(Player player) {
        for (var item : player.getInventory().items) {
            item.getCapability(ForgeCapabilities.ENERGY).ifPresent(cap -> {
                if (cap.canReceive())
                    cap.receiveEnergy(cap.getMaxEnergyStored() - cap.getEnergyStored(), false);
            });
        }
    }

    private void chargeEnergyInBlocksAround(Player player, int range) {
        BlockPos center = player.blockPosition();
        Level level = player.level();
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-range, -range, -range),
                center.offset(range, range, range))) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) continue;
            be.getCapability(ForgeCapabilities.ENERGY).ifPresent(cap -> {
                int missing = cap.getMaxEnergyStored() - cap.getEnergyStored();
                if (missing > 0) cap.receiveEnergy(missing, false);
            });
        }
    }

    // =====================================================================
    // MANA MANAGEMENT (Botania)
    // =====================================================================

    private static final String BOTANIA_MODID = "botania";

    private void manaManager(KaiaWrapper wrapper, Player player) {
        if (!net.minecraftforge.fml.ModList.get().isLoaded(BOTANIA_MODID)) return;

        if (wrapper.getBoolean(chargeManaItemsInInventory))
            chargeManaInInventory(player);

        int range = wrapper.getInteger(chargeManaInBlocksAround);
        if (range > 1)
            chargeManaInAroundBlocks(player, range);
    }

    private void chargeManaInInventory(Player player) {
        for (ItemStack stack : player.getInventory().items) {
            if (stack.isEmpty()) continue;
            stack.getCapability(vazkii.botania.api.BotaniaForgeCapabilities.MANA_ITEM).ifPresent(manaItem -> {
                int missing = manaItem.getMaxMana() - manaItem.getMana();
                if (missing > 0) manaItem.addMana(missing);
            });
        }
    }

    private void chargeManaInAroundBlocks(Player player, int range) {
        BlockPos center = player.blockPosition();
        Level level = player.level();
        for (BlockPos pos : BlockPos.betweenClosed(
                center.offset(-range, -range, -range),
                center.offset(range, range, range))) {
            BlockEntity be = level.getBlockEntity(pos);
            if (be == null) continue;
            be.getCapability(vazkii.botania.api.BotaniaForgeCapabilities.MANA_RECEIVER).ifPresent(receiver -> {
                if (!receiver.isFull()) receiver.receiveMana(Integer.MAX_VALUE);
            });
        }
    }

    // =====================================================================
    // ITEM COLLECTION
    // =====================================================================

    private void moveAllItemsToPlayer(KaiaWrapper wrapper, Player player) {
        int range = wrapper.getInteger(teleportAllItemsToBackpack);
        if (range <= 0) return;

        List<ItemEntity> nearby = player.level().getEntitiesOfClass(ItemEntity.class,
                new AABB(player.blockPosition()).inflate(range));
        if (nearby.isEmpty()) return;

        // Collect item stacks, then compact (merge same-type stacks) before inserting
        List<ItemStack> drops = new java.util.ArrayList<>();
        for (ItemEntity ie : nearby) {
            drops.add(ie.getItem().copy());
            ie.discard();
        }
        KaiaUtil.compactDrops(drops);

        wrapper.addItemsToBackpack(drops, player.containerMenu);
    }

    // =====================================================================
    // POTION MANAGEMENT
    // =====================================================================

    private static void managerPotion(KaiaWrapper wrapper, Player player) {
        // Remove effects that are blocked by Kaia
        List<String> blocked = wrapper.getStringList(effectsBlockeds);
        if (!blocked.isEmpty()) {
            Set<String> blockedSet = new HashSet<>(blocked);
            player.getActiveEffects().removeIf(instance -> {
                var key = ForgeRegistries.MOB_EFFECTS.getKey(instance.getEffect());
                return key != null && blockedSet.contains(key.toString());
            });
        }

        // Re-apply permanent effects stored as Compound NBT: key=id, value=int level
        if (!(player instanceof net.minecraft.server.level.ServerPlayer)) return;
        var potions = wrapper.getNbt().getCompound("potionData");
        for (String key : potions.getAllKeys()) {
            int lvl = potions.getInt(key);
            var rl = net.minecraft.resources.ResourceLocation.tryParse(key);
            if (rl == null) continue;
            net.minecraft.world.effect.MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(rl);
            if (effect == null) continue;
            var active = player.getEffect(effect);
            if (active == null || active.getDuration() < 100) {
                // ambient=false, showParticles=false, showIcon=true — invisible particles but
                // icon shows so the player knows which effects their Kaia is applying
                player.addEffect(new net.minecraft.world.effect.MobEffectInstance(
                        effect, Integer.MAX_VALUE / 15, Math.max(0, lvl - 1), false, false, true));
            }
        }
    }

    // =====================================================================
    // CUSTOM NAME
    // =====================================================================

    private static void customNameManager(KaiaWrapper wrapper, Player player) {
        if (wrapper.getBoolean(activeCustomPlayerName)) {
            String name = wrapper.getString(NbtStringValues.customPlayerName);
            if (!name.isEmpty()) {
                player.setCustomName(Component.literal(name));
                player.setCustomNameVisible(true);
            }
        } else {
            player.setCustomName(null);
        }
    }

    // =====================================================================
    // REACH DISTANCE
    // =====================================================================

    // Stable UUID for the Kaia reach attribute modifier — must not change between sessions
    private static final java.util.UUID KAIA_REACH_UUID =
            java.util.UUID.fromString("5c1f58b5-68ef-4c13-86bc-8e10c9e2a5b1");

    /** Apply the Kaia's custom reach distance as attribute modifiers on both block and entity reach. */
    public static void applyReachModifier(Player player, int targetReach) {
        // ForgeMod.BLOCK_REACH default = 4.5, ENTITY_REACH default = 3.0
        setReachAttr(player, ForgeMod.BLOCK_REACH.get(),   targetReach, 4.5);
        setReachAttr(player, ForgeMod.ENTITY_REACH.get(), targetReach, 3.0);
    }

    /** Remove the Kaia reach modifier — called when the player no longer has a Kaia. */
    public static void removeReachModifier(Player player) {
        removeAttr(player, ForgeMod.BLOCK_REACH.get());
        removeAttr(player, ForgeMod.ENTITY_REACH.get());
    }

    private static void setReachAttr(Player player,
                                      net.minecraft.world.entity.ai.attributes.Attribute attribute,
                                      int targetReach, double defaultReach) {
        var inst = player.getAttribute(attribute);
        if (inst == null) return;
        double bonus = targetReach - defaultReach;
        var existing = inst.getModifier(KAIA_REACH_UUID);
        // Skip redundant update — modifier already correct
        if (existing != null && Math.abs(existing.getAmount() - bonus) < 0.001) return;
        inst.removeModifier(KAIA_REACH_UUID);
        if (bonus > 0) {
            inst.addTransientModifier(new AttributeModifier(
                    KAIA_REACH_UUID, "kaia_reach", bonus, AttributeModifier.Operation.ADDITION));
        }
    }

    private static void removeAttr(Player player,
                                    net.minecraft.world.entity.ai.attributes.Attribute attribute) {
        var inst = player.getAttribute(attribute);
        if (inst != null) inst.removeModifier(KAIA_REACH_UUID);
    }

    // =====================================================================
    // DISPLAY
    // =====================================================================

    /**
     * Suppress the vanilla purple enchantment glint when the rainbow flag is on.
     * MixinItemRenderer draws its own rainbow glint instead.
     */
    @Override
    public boolean isFoil(ItemStack stack) {
        if (stack.hasTag() && stack.getTag().getBoolean(NbtBooleanValues.rgbEnchantmentGlitch.getValue()))
            return false;
        return super.isFoil(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        // Placeholder markers — replaced by KaiaToolTip client event handler
        tooltip.add(Component.literal("donoverdadeiro"));
        tooltip.add(Component.literal("dono"));
    }

    // =====================================================================
    // RIGHT-CLICK (sneak = area kill, normal = XP orb)
    // =====================================================================

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide) return InteractionResultHolder.success(stack);

        KaiaWrapper wrapper = new KaiaWrapper(stack);

        if (player.isShiftKeyDown()) {
            // Original used hardcoded 100-block radius for sneak right-click area kill
            List<Entity> entities = KaiaUtil.getEntitiesInArea(level, player.blockPosition(), 100);
            KaiaUtil.filterEntities(entities, player, wrapper);
            int killed = 0;
            for (Entity e : entities) {
                if (KaiaUtil.killChoice(e, player, wrapper)) killed++;
            }
            player.displayClientMessage(
                    Component.literal(killed + " Entities Killed").withStyle(ChatFormatting.DARK_RED), false);
        } else {
            level.addFreshEntity(new ExperienceOrb(level,
                    player.getX(), player.getY(), player.getZ(), Integer.MAX_VALUE / 10000));
        }
        return InteractionResultHolder.success(stack);
    }

    // =====================================================================
    // LEFT-CLICK ENTITY (direct attack — instant kill with kill rules)
    // =====================================================================

    @Override
    public boolean onLeftClickEntity(ItemStack stack, Player player, Entity target) {
        if (player.level().isClientSide) return false;
        KaiaWrapper kaia = new KaiaWrapper(stack);
        // Return true = cancel vanilla hit; matches 1.12.2 cancelAttack logic
        if (!KaiaUtil.checkIfKaiaCanKill(target, player, kaia, true)) return true;
        KaiaUtil.killChoice(target, player, kaia);
        return false; // allow vanilla swing animation; entity already killed
    }

    // =====================================================================
    // DAMAGE (indestructible)
    // =====================================================================

    @Override
    public void setDamage(ItemStack stack, int damage) {
        super.setDamage(stack, 0);
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return false;
    }

    // =====================================================================
    // DROP & ENTITY ITEM
    // =====================================================================

    /**
     * In 1.12.2 vanilla never checked this method during Q-drop.
     * In 1.20.1 ServerPlayer.drop(boolean) calls it as a guard BEFORE proceeding:
     *   if (!selected.onDroppedByPlayer(this)) return false; // block drop
     *
     * We return true so the drop proceeds server-side → ItemEntity is created
     * → EntityJoinLevelEvent fires → Kaia is branded for G-key recovery.
     * The item never actually hits the ground because EntityJoinLevelEvent
     * cancels the join.
     */
    @Override
    public boolean onDroppedByPlayer(ItemStack item, Player player) {
        return true;
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide && entity.blockPosition().getY() < -5) {
            entity.setPos(entity.getX(), 150, entity.getZ());
            entity.level().players().forEach(p ->
                    p.displayClientMessage(
                            Component.translatable("kaia.message.void").withStyle(ChatFormatting.DARK_RED), false));
        }
        return super.onEntityItemUpdate(stack, entity);
    }

    // =====================================================================
    // MISC
    // =====================================================================

    @Override
    public boolean shouldCauseReequipAnimation(ItemStack oldStack, ItemStack newStack, boolean slotChanged) {
        return slotChanged;
    }

    // =====================================================================
    // TIER
    // =====================================================================

    public static class OmnipotentTier implements Tier {
        @Override public int getUses() { return -1; }
        @Override public float getSpeed() { return 50.0f; }
        @Override public float getAttackDamageBonus() { return 9998.0f; }
        @Override public int getLevel() { return Integer.MAX_VALUE; }
        @Override public int getEnchantmentValue() { return 100; }
        @Override public Ingredient getRepairIngredient() { return Ingredient.EMPTY; }
    }
}
