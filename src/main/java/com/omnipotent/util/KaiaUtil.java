package com.omnipotent.util;

import com.mojang.logging.LogUtils;
import com.omnipotent.acessor.IEntity;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.constant.NbtNumberValues;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.animal.AbstractGolem;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.animal.Squid;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.util.*;

import static com.omnipotent.constant.NbtBooleanValues.*;
import static com.omnipotent.constant.NbtNumberValues.*;

public final class KaiaUtil {

    private static final Logger LOGGER = LogUtils.getLogger();

    private KaiaUtil() {}

    // --- Inventory lookup ---

    public static boolean hasInInventoryKaia(@Nullable Entity entity) {
        return findKaiaInInventory(entity).isPresent();
    }

    public static Optional<KaiaWrapper> findKaiaInInventory(@Nullable Entity entity) {
        if (!(entity instanceof Player player)) return Optional.empty();
        try {
            deleteDuplicateKaias(player);
            ItemStack offhand = player.getOffhandItem();
            if (offhand.getItem() instanceof Kaia)
                return KaiaWrapper.wrapIfKaia(offhand);
            for (ItemStack slot : player.getInventory().items) {
                if (slot.getItem() instanceof Kaia)
                    return KaiaWrapper.wrapIfKaia(slot);
            }
        } catch (Exception e) {
            LOGGER.error("Error in findKaiaInInventory", e);
        }
        return Optional.empty();
    }

    public static Optional<KaiaWrapper> findKaiaInMainHand(Player player) {
        return KaiaWrapper.wrapIfKaia(player.getMainHandItem());
    }

    public static KaiaWrapper getKaiaInMainHandOrInventory(Player player) {
        return findKaiaInMainHand(player)
                .orElseGet(() -> findKaiaInInventory(player)
                        .orElseThrow(() -> new IllegalStateException("Player has no Kaia")));
    }

    // --- Effect blocking ---

    public static boolean effectIsBlockedByKaia(Player player, MobEffect effect) {
        return findKaiaInInventory(player)
                .map(wrapper -> {
                    var key = ForgeRegistries.MOB_EFFECTS.getKey(effect);
                    return key != null && wrapper.listContainsElement(KaiaConstantsNbt.effectsBlockeds, key.toString());
                })
                .orElse(false);
    }

    // --- Entity queries ---

    public static List<Entity> getEntitiesInArea(Level level, BlockPos center, int range) {
        return level.getEntities((Entity) null,
                new AABB(center).inflate(range),
                e -> true);
    }

    /**
     * "Friendly" entities that Kaia won't kill unless {@code killFriendEntities} is enabled.
     */
    public static boolean entityIsFriendEntity(Entity entity) {
        return entity instanceof Bat
                || entity instanceof Squid
                || entity instanceof AgeableMob
                || entity instanceof AbstractGolem;
    }

    /**
     * Returns false if this entity should NOT be killed in area-kill / auto-kill scenarios.
     */
    public static boolean checkIfKaiaCanKill(Entity target, Player owner, KaiaWrapper kaia, boolean directAttack) {
        if (target == null) return false;
        // Never kill other Kaia holders
        if (target instanceof Player && hasInInventoryKaia(target)) return false;
        // Never kill self
        if (target == owner) return false;
        // attackYourWolf=false → skip the owner's own wolves
        if (!kaia.getBoolean(NbtBooleanValues.attackYourWolf)
                && target instanceof net.minecraft.world.entity.animal.Wolf wolf
                && wolf.isTame() && owner.getUUID().equals(wolf.getOwnerUUID()))
            return false;
        // Protected player check
        if (target instanceof Player && kaia.playerIsProtected(target.getStringUUID())) {
            if (directAttack) return !kaia.getBoolean(NbtBooleanValues.playerDontKillInDirectAttack);
            return false;
        }
        // Friendly entity — respect killFriendEntities flag
        if (entityIsFriendEntity(target)) return kaia.getBoolean(NbtBooleanValues.killFriendEntities);
        // Entity in explicit black-list
        var entityKey = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
        if (entityKey != null && kaia.listContainsElement(KaiaConstantsNbt.entitiesCantKill, entityKey.toString()))
            return false;
        return true;
    }

    /**
     * Removes entities from the list that Kaia is not allowed to kill.
     */
    public static void filterEntities(List<Entity> entities, Player owner, KaiaWrapper kaia) {
        entities.removeIf(e -> !checkIfKaiaCanKill(e, owner, kaia, false));
    }

    // ========================================================================
    // DUPLICATE DETECTION — deleteDuplicateKaias
    // ========================================================================

    /**
     * Removes duplicate Kaias from the player's inventory by comparing identify UUIDs.
     * Called at the start of findKaiaInInventory to ensure a player never has 2+
     * copies of the same Kaia. Port of 1.12.2 deleteDuplicateKaias().
     */
    public static void deleteDuplicateKaias(Player player) {
        var inv = player.getInventory();
        java.util.List<KaiaWrapper> found = new java.util.ArrayList<>();
        for (int i = 0; i < inv.items.size(); i++) {
            ItemStack a = inv.items.get(i);
            if (!(a.getItem() instanceof com.omnipotent.common.item.Kaia)) continue;
            KaiaWrapper wa = new KaiaWrapper(a);
            for (int j = i + 1; j < inv.items.size(); j++) {
                ItemStack b = inv.items.get(j);
                if (!(b.getItem() instanceof com.omnipotent.common.item.Kaia)) continue;
                KaiaWrapper wb = new KaiaWrapper(b);
                if (wa.getIdentify().equals(wb.getIdentify())) {
                    inv.items.set(j, ItemStack.EMPTY);
                    found.add(wa);
                }
            }
        }
        // Also check offhand
        KaiaWrapper.wrapIfKaia(player.getOffhandItem()).ifPresent(offhand -> {
            boolean dup = found.stream().anyMatch(f -> f.getIdentify().equals(offhand.getIdentify()));
            if (dup) player.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
        });
    }

    /**
     * Kills a single entity, applying all Kaia kill effects.
     * Handles: summonLightBoltsInKill, ignoreKeepInventory, playersCantRespawn, maximumObliteration.
     * Drop capture (autoBackPackEntities) is handled via LivingDropsEvent.
     */
    public static boolean killChoice(Entity target, Player owner, KaiaWrapper kaia) {
        if (!checkIfKaiaCanKill(target, owner, kaia, false)) return false;

        // banEntityToSealedDimension: teleport to sealed dimension instead of killing
        if (kaia.getBoolean(NbtBooleanValues.banEntityToSealedDimension)
                && !(target instanceof Player)
                && owner.getServer() != null) {
            var sealedLevel = owner.getServer().getLevel(com.omnipotent.Omnipotent.SEALED_LEVEL);
            if (sealedLevel != null && target.level() != sealedLevel) {
                target.changeDimension(sealedLevel);
                return true;
            }
        }

        if (target instanceof LivingEntity living) {
            if (living.isDeadOrDying()) return false;

            // banEntitiesAttacked: add entity type to world's anti-spawn list
            if (kaia.getBoolean(NbtBooleanValues.banEntitiesAttacked)) {
                var entityKey = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
                if (entityKey != null) {
                    owner.level().getCapability(
                            com.omnipotent.common.capability.ModCapabilities.ANTI_SPAWN)
                            .ifPresent(cap -> cap.denySpawn(entityKey.toString()));
                }
            }

            // maximumObliteration: zero out max health so entity can't be revived
            if (kaia.getBoolean(NbtBooleanValues.maximumObliteration)) {
                living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                        .setBaseValue(0);
            }

            // ignoreKeepInventory + playersCantRespawn (player-specific)
            if (living instanceof net.minecraft.server.level.ServerPlayer targetPlayer) {
                killServerPlayer(targetPlayer, owner, kaia);
                return true;
            }

            living.kill();

            // Draconic Evolution: attempt mob soul drop via Reaper enchantment
            if (com.omnipotent.integration.DragonicIntegration.isLoaded()) {
                ItemStack soul = com.omnipotent.integration.DragonicIntegration.tryGetSoulDrop(living, owner, kaia);
                if (soul != null) {
                    if (kaia.getBoolean(NbtBooleanValues.autoBackPack)) {
                        kaia.addItemsToBackpack(java.util.List.of(soul), owner.containerMenu);
                    } else {
                        owner.drop(soul, false);
                    }
                }
            }

            if (kaia.getBoolean(NbtBooleanValues.summonLightBoltsInKill))
                spawnKillLightning(owner);

            return true;

        } else if (kaia.getBoolean(NbtBooleanValues.killAllEntities)) {
            ((IEntity) target).setAbsoluteDead();
            if (kaia.getBoolean(NbtBooleanValues.summonLightBoltsInKill))
                spawnKillLightning(owner);
            return true;
        }
        return false;
    }

    /** Kill a server player respecting ignoreKeepInventory and playersCantRespawn. */
    private static void killServerPlayer(net.minecraft.server.level.ServerPlayer target,
                                          Player owner, KaiaWrapper kaia) {
        boolean restoredKeep = false;
        var rules = target.level().getGameRules();
        var keepRule = net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY;

        if (kaia.getBoolean(NbtBooleanValues.ignoreKeepInventory)
                && rules.getBoolean(keepRule)) {
            rules.getRule(keepRule).set(false, null);
            restoredKeep = true;
        }

        target.kill();

        if (restoredKeep) {
            rules.getRule(keepRule).set(true, null);
        }

        if (kaia.getBoolean(NbtBooleanValues.playersCantRespawn)) {
            // Track UUID in the Kaia's NBT "cantRespawn" list
            kaia.addInList("cantRespawn", target.getStringUUID());
        }

        if (kaia.getBoolean(NbtBooleanValues.summonLightBoltsInKill)) {
            spawnKillLightning(owner);
        }
    }

    /**
     * Spawn several cosmetic lightning bolts scattered around the look direction.
     * Bolts are visual-only (setVisualOnly=true) — they don't deal damage, set fire,
     * or ignite blocks. Damage/death is handled exclusively by killChoice().
     * Matches original CustomLightningBolt(effectOnly=true) behaviour.
     */
    private static void spawnKillLightning(Player player) {
        var level = player.level();
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) return;
        var look = player.getLookAngle().normalize();
        var rand = player.level().random;
        for (int i = 0; i < 8; i++) {
            if (i % 4 != 0) continue;
            double dx = player.getX() + look.x * rand.nextInt(100) - 20;
            double dy = player.getY() + look.y * rand.nextInt(7);
            double dz = player.getZ() + look.z * rand.nextInt(100) - 20;
            var bolt = com.omnipotent.Omnipotent.CUSTOM_LIGHTNING.get().create(serverLevel);
            if (bolt != null) {
                bolt.moveTo(dx, dy, dz);
                serverLevel.addFreshEntity(bolt);
            }
        }
    }

    // ========================================================================
    // KAIAENTITY — summon and attack
    // ========================================================================

    /**
     * Summon up to {@code limit} KaiaEntity companions around the player.
     * Each entity orbits at a slightly offset angle (index).
     * Already-summoned entities (tracked in IKaiaBrand) count toward the limit.
     */
    public static void summonKaiaEntities(net.minecraft.server.level.ServerPlayer player, int limit) {
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) return;
        var cap = player.getCapability(com.omnipotent.common.capability.ModCapabilities.KAIA_BRAND).orElse(null);
        if (cap == null) return;

        var summoned = cap.getSummonedUUIDs();
        int existing = summoned.size();

        // If already at limit, kill all and return (toggle off)
        if (existing >= limit) {
            killKaiaEntities(serverLevel, summoned);
            summoned.clear();
            return;
        }

        for (int c = 0; c < limit - existing; c++) {
            var entity = com.omnipotent.Omnipotent.KAIA_ENTITY.get().create(serverLevel);
            if (entity == null) continue;
            entity.setOwnerId(player.getUUID());
            double offsetX = player.getX() + 0.1 * (c + 1);
            double offsetZ = player.getZ() + 0.1 * (c + 1);
            entity.moveTo(offsetX, player.getY() + 0.5, offsetZ);
            serverLevel.addFreshEntity(entity);
            cap.addSummonedUUID(entity.getStringUUID());
        }
    }

    private static void killKaiaEntities(net.minecraft.server.level.ServerLevel level,
                                          java.util.List<String> uuids) {
        for (String uuid : uuids) {
            try {
                java.util.UUID id = java.util.UUID.fromString(uuid);
                var entity = level.getEntity(id);
                if (entity != null) entity.discard();
            } catch (IllegalArgumentException ignored) {}
        }
    }

    /**
     * Direct summoned KaiaEntities to attack a target entity.
     * type2=false: existing entities attack the target.
     * type2=true:  summon 80 overhead entities all attack with limited live.
     */
    public static void kaiaAttackShow(net.minecraft.server.level.ServerPlayer player,
                                       int targetEntityId, boolean type2) {
        if (!(player.level() instanceof net.minecraft.server.level.ServerLevel serverLevel)) return;
        var cap = player.getCapability(com.omnipotent.common.capability.ModCapabilities.KAIA_BRAND).orElse(null);
        if (cap == null) return;

        net.minecraft.world.entity.LivingEntity target = null;
        if (targetEntityId != -1) {
            var e = serverLevel.getEntity(targetEntityId);
            if (e instanceof net.minecraft.world.entity.LivingEntity le) target = le;
        }
        // If no explicit target, find nearest non-player living entity in look direction
        if (target == null) {
            var look = player.getLookAngle().normalize();
            var candidates = serverLevel.getEntitiesOfClass(
                    net.minecraft.world.entity.LivingEntity.class,
                    player.getBoundingBox().inflate(50),
                    e -> e != player);
            double bestDot = 0.5;
            for (var c : candidates) {
                var dir = c.position().subtract(player.position()).normalize();
                double dot = dir.dot(look);
                if (dot > bestDot) { bestDot = dot; target = c; }
            }
        }
        if (target == null) return;

        if (type2) {
            // Summon massive overhead cloud (80 entities, limited live)
            for (int c = 0; c < 80; c++) {
                var entity = com.omnipotent.Omnipotent.KAIA_ENTITY.get().create(serverLevel);
                if (entity == null) continue;
                entity.setOwnerId(player.getUUID());
                double angle = (2 * Math.PI / 25) * (c % 25);
                double radius = ((c / 25) + 1) * 0.5;
                entity.moveTo(player.getX() + radius * Math.cos(angle),
                              player.getY() + 13,
                              player.getZ() + radius * Math.sin(angle));
                entity.setAttackMode(true);
                entity.setAttackTargetId(target.getId());
                entity.setLimitedLive(true);
                serverLevel.addFreshEntity(entity);
                cap.addSummonedUUID(entity.getStringUUID());
            }
        } else {
            // Direct existing summoned entities to attack
            for (String uuid : cap.getSummonedUUIDs()) {
                try {
                    var e = serverLevel.getEntity(java.util.UUID.fromString(uuid));
                    if (e instanceof com.omnipotent.common.entity.KaiaEntity ke) {
                        ke.setAttackMode(true);
                        ke.setAttackTargetId(target.getId());
                    }
                } catch (IllegalArgumentException ignored) {}
            }
        }
    }

    /**
     * Cone-shaped area kill along the player's look direction.
     * Triggered by left-click-empty (swing in air) when rangeAttack > 5.
     * Ported from 1.12.2 KaiaUtil.killArea().
     */
    public static void killArea(Player player, KaiaWrapper kaia) {
        int range = kaia.getInteger(NbtNumberValues.rangeAttack);
        if (range <= 5) return;

        List<Entity> entities = new java.util.ArrayList<>();
        double slope = 0.1;
        var lookVec = player.getLookAngle().normalize();

        for (int dist = 0; dist <= range; dist += 2) {
            AABB bb = player.getBoundingBox()
                    .inflate(slope * dist + 2.0, slope * dist + 0.25, slope * dist + 2.0)
                    .move(lookVec.x * dist, lookVec.y * dist, lookVec.z * dist);
            entities.addAll(player.level().getEntities(player, bb));
        }

        filterEntities(entities, player, kaia);
        entities.forEach(e -> killChoice(e, player, kaia));
    }

    /**
     * Per-tick auto-kill in rangeAutoKill radius when autoKill flag is set.
     */
    public static void killInAreaConstantly(Player player, KaiaWrapper kaia) {
        if (!kaia.getBoolean(NbtBooleanValues.autoKill)) return;
        int range = kaia.getInteger(NbtNumberValues.rangeAutoKill);
        if (range <= 0) return;

        List<Entity> entities = getEntitiesInArea(player.level(), player.blockPosition(), range);
        filterEntities(entities, player, kaia);
        entities.forEach(e -> killChoice(e, player, kaia));
    }

    // ========================================================================
    // ITEM COLLECTION UTILITIES
    // ========================================================================

    /**
     * Merges stacks with the same item+NBT into single stacks.
     * Matches original UtilityHelper.compactListItemStacks().
     */
    public static void compactDrops(List<ItemStack> drops) {
        List<ItemStack> result = new java.util.ArrayList<>();
        for (ItemStack incoming : drops) {
            if (incoming.isEmpty()) continue;
            boolean merged = false;
            for (ItemStack existing : result) {
                if (ItemStack.isSameItemSameTags(existing, incoming)) {
                    existing.grow(incoming.getCount());
                    merged = true;
                    break;
                }
            }
            if (!merged) result.add(incoming.copy());
        }
        drops.clear();
        drops.addAll(result);
    }

    // ========================================================================
    // MINING — area block breaking
    // ========================================================================

    public static boolean withKaiaMainHand(Player player) {
        return player.getMainHandItem().getItem() instanceof Kaia;
    }

    public static void decideBreakBlock(ServerPlayer player, BlockPos pos) {
        KaiaWrapper kaia = getKaiaInMainHandOrInventory(player);
        int area = kaia.getInteger(blockBreakArea);
        if (area > 1 && area % 2 != 0) {
            breakBlocksInArea(area, player, pos, kaia);
        } else {
            // Single block break with fortune & auto-smelt
            Level level = player.level();
            BlockPos[] positions = {pos};
            List<ItemStack> drops = collectBlockDrops(player, positions, kaia);
            level.removeBlock(pos, false); // removeBlock avoids vanilla drop logic — we collect drops manually
            deliverDropsToPlayer(player, drops, kaia, pos);
        }
    }

    public static void breakBlocksInArea(int area, ServerPlayer player, BlockPos center, KaiaWrapper kaia) {
        Level level = player.level();
        int half = area / 2;

        // If noBreakTileEntity is set, only break the center block if the area has TEs
        if (kaia.getBoolean(noBreakTileEntity) && areaHasTileEntities(level, center, half)) {
            List<ItemStack> drops = collectBlockDrops(player, new BlockPos[]{center}, kaia);
            level.removeBlock(center, false);
            deliverDropsToPlayer(player, drops, kaia, center);
            return;
        }

        boolean excludeTEs = kaia.getBoolean(excludeTileEntityDestruction);
        List<BlockPos> toBreak = new ArrayList<>();

        for (BlockPos bp : BlockPos.betweenClosed(
                center.offset(-half, -half, -half),
                center.offset(half, half, half))) {
            if (!level.isEmptyBlock(bp)) {
                if (excludeTEs && level.getBlockEntity(bp) != null) continue;
                toBreak.add(bp.immutable());
            }
        }

        // Collect drops with fortune
        List<ItemStack> allDrops = collectBlockDrops(player,
                toBreak.toArray(new BlockPos[0]), kaia);

        // Destroy blocks
        for (BlockPos bp : toBreak)
            level.removeBlock(bp, false);

        deliverDropsToPlayer(player, allDrops, kaia, center);
    }

    private static boolean areaHasTileEntities(Level level, BlockPos center, int half) {
        for (BlockPos bp : BlockPos.betweenClosed(
                center.offset(-half, -half, -half),
                center.offset(half, half, half))) {
            if (level.getBlockEntity(bp) != null) return true;
        }
        return false;
    }

    private static List<ItemStack> collectBlockDrops(ServerPlayer player, BlockPos[] positions, KaiaWrapper kaia) {
        List<ItemStack> drops = new ArrayList<>();
        ServerLevel level = (ServerLevel) player.level();
        boolean autoSmelt = kaia.getBoolean(automaticSmelting);

        for (BlockPos pos : positions) {
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;

            var block = state.getBlock();

            if (autoSmelt) {
                var smeltResult = getSmeltingResult(level, pos);
                if (smeltResult.isPresent()) {
                    drops.add(smeltResult.get());
                    continue;
                }
            }

            // Get normal block drops with fortune
            var blockDrops = Block.getDrops(state, level, pos,
                    level.getBlockEntity(pos), player, player.getMainHandItem());

            // If block has no natural loot table (e.g. bedrock), drop the block itself
            if (blockDrops.isEmpty()) {
                var blockItem = block.asItem();
                if (blockItem != Items.AIR) {
                    drops.add(new ItemStack(blockItem));
                }
            } else {
                drops.addAll(blockDrops);
            }
        }
        return drops;
    }

    private static Optional<ItemStack> getSmeltingResult(Level level, BlockPos pos) {
        // Get the item form of the block and check furnace recipe
        var state = level.getBlockState(pos);
        var blockItem = state.getBlock().asItem();
        if (blockItem == net.minecraft.world.item.Items.AIR) return Optional.empty();

        var input = new ItemStack(blockItem);
        var recipes = level.getRecipeManager()
                .getRecipesFor(net.minecraft.world.item.crafting.RecipeType.SMELTING,
                        new net.minecraft.world.SimpleContainer(input), level);
        return recipes.stream()
                .findFirst()
                .map(recipe -> recipe.getResultItem(level.registryAccess()).copy());
    }

    /**
     * Deliver mining drops.
     * autoBackPack=true  → compact + add to Kaia backpack
     * autoBackPack=false → spawn ItemEntities at the broken block positions
     */
    private static void deliverDropsToPlayer(ServerPlayer player, List<ItemStack> drops,
                                              KaiaWrapper kaia, BlockPos at) {
        if (drops.isEmpty()) return;
        compactDrops(drops);
        drops.removeIf(ItemStack::isEmpty);
        if (drops.isEmpty()) return;

        if (kaia.getBoolean(NbtBooleanValues.autoBackPack)) {
            kaia.addItemsToBackpack(drops, player.containerMenu);
        } else {
            for (ItemStack drop : drops) {
                if (!drop.isEmpty())
                    player.level().addFreshEntity(
                            new net.minecraft.world.entity.item.ItemEntity(
                                    player.level(), at.getX() + 0.5, at.getY() + 0.5, at.getZ() + 0.5, drop));
            }
        }
    }
}
