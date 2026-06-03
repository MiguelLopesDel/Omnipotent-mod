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
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.item.crafting.SmeltingRecipe;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.registries.ForgeRegistries;
import org.slf4j.Logger;

import javax.annotation.Nullable;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.Callable;

import static com.omnipotent.constant.NbtBooleanValues.*;
import static com.omnipotent.constant.NbtNumberValues.*;

public final class KaiaUtil {

    private static final Logger LOGGER = LogUtils.getLogger();

    /**
     * Temporary block list used during kill sequences.
     * Port of 1.12.2 antiEntity: prevents a mob from re-entering the world
     * (via EntityJoinLevelEvent) while it's being killed by Kaia — blocks
     * respawn mechanics from other mods that trigger during the death.
     * Add class before kill, remove immediately after (synchronous, same tick).
     */
    public static final Set<Class<? extends Entity>> antiEntity = new HashSet<>();

    private KaiaUtil() {}

    // --- Inventory lookup ---

    public static boolean hasInInventoryKaia(@Nullable Entity entity) {
        return findKaiaInInventory(entity).isPresent();
    }

    public static Optional<KaiaWrapper> findKaiaInInventory(@Nullable Entity entity) {
        if (!(entity instanceof Player player)) return Optional.empty();
        if (player.getInventory() == null) return Optional.empty(); // guard: called during LivingEntity.<init> before Player.<init>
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
        // Friendly entity — respect killFriendEntities flag.
        // Port of 1.12.2 entityFriendCanKilledByKaia(): if killFriendEntities=false but
        // the player directly left-clicked the entity, still allow the kill.
        if (entityIsFriendEntity(target)) {
            if (!kaia.getBoolean(NbtBooleanValues.killFriendEntities)) return directAttack;
            return true;
        }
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
        return killChoice(target, owner, kaia, false);
    }

    /**
     * Same as {@link #killChoice(Entity, Player, KaiaWrapper)} but allows marking the kill
     * as a direct player attack (left-click on entity).  When {@code directAttack=true},
     * protected players are handled via the {@code playerDontKillInDirectAttack} flag
     * instead of being unconditionally spared.
     */
    public static boolean killChoice(Entity target, Player owner, KaiaWrapper kaia, boolean directAttack) {
        if (!checkIfKaiaCanKill(target, owner, kaia, directAttack)) return false;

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

        // Port of 1.12.2 MultiPartEntityPart handling: target the PARENT living entity,
        // not the part itself (e.g. Ender Dragon wing/tail → kills the Dragon).
        if (target instanceof net.minecraftforge.entity.PartEntity<?> part
                && part.getParent() instanceof LivingEntity parentLiving) {
            return killChoice(parentLiving, owner, kaia, directAttack);
        }

        if (target instanceof LivingEntity living) {
            if (living.isDeadOrDying()) return false;

            // banEntitiesAttacked: add entity type to world's anti-spawn list,
            // but only if the admin has NOT marked it as unbannable (port of 1.12.2 dennyEntitySpawnInWorld).
            if (kaia.getBoolean(NbtBooleanValues.banEntitiesAttacked)) {
                var entityKey = ForgeRegistries.ENTITY_TYPES.getKey(target.getType());
                if (entityKey != null) {
                    String keyStr = entityKey.toString();
                    owner.level()
                            .getCapability(com.omnipotent.common.capability.ModCapabilities.SPAWN_CONTROL)
                            .ifPresent(sc -> {
                                if (!sc.protectedEntityKeys().contains(keyStr))
                                    sc.deny(keyStr);
                            });
                }
            }

            // maximumObliteration: instantly remove the entity with no death animation,
            // no drops, and no death events — mirrors 1.12.2 setDead() + attribute wipe.
            // Zero MAX_HEALTH first to prevent revival mechanics from restoring health.
            if (kaia.getBoolean(NbtBooleanValues.maximumObliteration)) {
                living.getAttribute(net.minecraft.world.entity.ai.attributes.Attributes.MAX_HEALTH)
                        .setBaseValue(0);
                living.discard();
                return true;
            }

            // ignoreKeepInventory + playersCantRespawn (player-specific)
            if (living instanceof net.minecraft.server.level.ServerPlayer targetPlayer) {
                killServerPlayer(targetPlayer, owner, kaia);
                return true;
            }

            // Fire aspect: if the Kaia has Fire Aspect, ignite the mob before killing.
            // This triggers cooked-drop loot table conditions (entity.isOnFire() at death time).
            // Mirrors 1.12.2 verifyFireEnchantmentAndExecute().
            int fireAspect = kaia.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.FIRE_ASPECT);
            if (fireAspect > 0) {
                // setRemainingFireTicks bypasses fire-resistance checks (Kaia absolute kill)
                living.setRemainingFireTicks(200); // 10 s — entity dies this tick, just need isOnFire()=true
            }

            // Explicitly credit the kill to the player BEFORE the damage sequence.
            // Mirrors 1.12.2 killMobs() setRecentlyHit(60): guarantees lastHurtByPlayer and
            // lastHurtByMob are set even if absoluteAttackEntityFrom falls back to kill()
            // (which uses genericKill with no player entity → drops wouldn't have looting).
            var iLiving = (com.omnipotent.acessor.IEntityLivingBase) living;
            iLiving.creditKillToPlayer(owner);

            var killSource = com.omnipotent.common.damage.AbsoluteOfCreatorDamage.of(owner);

            // Block the entity's class from re-entering the world during the kill sequence.
            // Port of 1.12.2 killMobs() antiEntity add/remove: prevents respawn mechanics
            // from other mods that trigger an EntityJoinLevel during the death.
            antiEntity.add(living.getClass());
            try {
                // absoluteAttackEntityFrom zeroes invulnerableTime and falls back to kill() if hurt() fails.
                iLiving.absoluteAttackEntityFrom(killSource, Float.MAX_VALUE);

                // Mirrors 1.12.2 attackEntity(): explicitly set lastDamageSource/Stamp after the damage
                // sequence to guarantee the correct source is recorded even if the kill() fallback path
                // in absoluteAttackEntityFrom used genericKill internally.
                var iAcessor = (com.omnipotent.acessor.IEntityLivingBaseAcessor) living;
                iAcessor.setlastDamageStamp(living.level().getGameTime());
                iAcessor.setlastDamageSource(killSource);

                // Safety-net second death pass — matches 1.12.2 onAbsoluteDeath() call after attackEntity().
                // No-op if entity is already dead (die() checks this.dead internally).
                iLiving.onAbsoluteDeath(killSource);
            } finally {
                antiEntity.remove(living.getClass());
            }

            // Draconic Evolution: attempt mob soul drop via Reaper enchantment
            if (com.omnipotent.integration.DragonicIntegration.isLoaded()) {
                ItemStack soul = com.omnipotent.integration.DragonicIntegration.tryGetSoulDrop(living, owner, kaia);
                if (soul != null) {
                    if (kaia.getBoolean(NbtBooleanValues.autoBackPackEntities)) {
                        kaia.addItemsToBackpack(java.util.List.of(soul), owner.containerMenu);
                    } else {
                        owner.drop(soul, false);
                    }
                }
            }

            if (kaia.getBoolean(NbtBooleanValues.summonLightBoltsInKill))
                spawnKillLightning(owner, kaia);

            return true;

        } else if (kaia.getBoolean(NbtBooleanValues.killAllEntities)) {
            ((IEntity) target).setAbsoluteDead();
            if (kaia.getBoolean(NbtBooleanValues.summonLightBoltsInKill))
                spawnKillLightning(owner, kaia);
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
            // Track in both Kaia NBT (fast in-memory) and ServerConfig file (persists across restarts)
            kaia.addInList("cantRespawn", target.getStringUUID());
            com.omnipotent.ServerConfig.addPlayerCantRespawn(target);
        }

        if (kaia.getBoolean(NbtBooleanValues.summonLightBoltsInKill)) {
            spawnKillLightning(owner, kaia);
        }
    }

    /**
     * Spawn cosmetic lightning bolts scattered around the player's look direction.
     * Port of 1.12.2 generateLightBolts(): 30-iteration loop, extra bolt every 4 → ~38 total.
     * Render style (solid vs fade) is read from the Kaia's lightningBoltSolid NBT flag.
     */
    private static void spawnKillLightning(Player player, KaiaWrapper kaia) {
        var level = player.level();
        if (!(level instanceof net.minecraft.server.level.ServerLevel serverLevel)) return;
        var look = player.getLookAngle().normalize();
        var rand = player.level().random;
        boolean solid = kaia.getBoolean(NbtBooleanValues.lightningBoltSolid);
        for (int c = 0; c < 30; c++) {
            if (c % 4 == 0) spawnOneBolt(serverLevel, player, look, rand, solid);
            spawnOneBolt(serverLevel, player, look, rand, solid);
        }
    }

    private static void spawnOneBolt(net.minecraft.server.level.ServerLevel level,
                                     Player player,
                                     net.minecraft.world.phys.Vec3 look,
                                     net.minecraft.util.RandomSource rand,
                                     boolean solid) {
        double dx = player.getX() + look.x * rand.nextInt(100) - 20;
        double dy = player.getY() + look.y * rand.nextInt(7);
        double dz = player.getZ() + look.z * rand.nextInt(100) - 20;
        var bolt = com.omnipotent.Omnipotent.CUSTOM_LIGHTNING.get().create(level);
        if (bolt != null) {
            bolt.moveTo(dx, dy, dz);
            bolt.setSolidRender(solid);
            level.addFreshEntity(bolt);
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
            ServerLevel level = (ServerLevel) player.level();
            MiningResult result = collectBlockDrops(player, new BlockPos[]{pos}, kaia);
            // removeBlock() uses fluidState.createLegacyBlock() which keeps fluid blocks in place.
            // For fluid blocks, force AIR directly — same as 1.12.2's destroyBlock() behaviour.
            if (!level.getFluidState(pos).isEmpty()) {
                level.setBlock(pos, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            } else {
                level.removeBlock(pos, false);
            }
            spawnXP(level, pos, (int) result.xp());
            deliverDropsToPlayer(player, result.drops(), kaia, pos);
        }
    }

    public static void breakBlocksInArea(int area, ServerPlayer player, BlockPos center, KaiaWrapper kaia) {
        ServerLevel level = (ServerLevel) player.level();
        int half = area / 2;

        // If noBreakTileEntity is set, only break the center block when the area contains TEs
        if (kaia.getBoolean(noBreakTileEntity) && areaHasTileEntities(level, center, half)) {
            MiningResult result = collectBlockDrops(player, new BlockPos[]{center}, kaia);
            level.removeBlock(center, false);
            spawnXP(level, center, (int) result.xp());
            deliverDropsToPlayer(player, result.drops(), kaia, center);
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

        MiningResult result = collectBlockDrops(player, toBreak.toArray(new BlockPos[0]), kaia);
        deliverDropsToPlayer(player, result.drops(), kaia, center);
        spawnXP(level, center, (int) result.xp());

        // Remove blocks in batches of 1000 per tick to avoid server lag on huge areas.
        // Areas >150 000 blocks use setBlock (skips block update cascade, matching 1.12.2).
        final boolean useFast = toBreak.size() > 150_000;
        TickScheduler.schedule(Duration.ofMillis(50), new Callable<Boolean>() {
            private int idx = 0;
            @Override
            public Boolean call() {
                int end = Math.min(idx + 1000, toBreak.size());
                for (; idx < end; idx++) {
                    BlockPos bp = toBreak.get(idx);
                    if (useFast || !level.getFluidState(bp).isEmpty())
                        level.setBlock(bp, Blocks.AIR.defaultBlockState(), 3);
                    else
                        level.removeBlock(bp, false);
                }
                return idx >= toBreak.size();
            }
        });
    }

    private static boolean areaHasTileEntities(Level level, BlockPos center, int half) {
        for (BlockPos bp : BlockPos.betweenClosed(
                center.offset(-half, -half, -half),
                center.offset(half, half, half))) {
            if (level.getBlockEntity(bp) != null) return true;
        }
        return false;
    }

    /**
     * Collects drops and XP for each block in {@code positions}.
     *
     * Auto-smelt works on the actual drops (not the block item), matching 1.12.2:
     *   - fortune already baked into drops via Block.getDrops(..., tool)
     *   - each smeltable drop is replaced by its furnace result × drop count
     *   - an additional fortune multiplier is applied to the result count (matching 1.12.2 behavior)
     *   - furnace XP scales with result count after the fortune multiplier
     *   - block break XP from getExpDrop is accumulated separately
     *
     * The drop list is compacted when it exceeds 5 000 entries to avoid OOM on huge areas.
     */
    private static MiningResult collectBlockDrops(ServerPlayer player, BlockPos[] positions, KaiaWrapper kaia) {
        List<ItemStack> allDrops = new ArrayList<>();
        float totalXp = 0f;
        ServerLevel level = (ServerLevel) player.level();
        boolean autoSmelt = kaia.getBoolean(automaticSmelting);
        int fortuneLevel = EnchantmentHelper.getItemEnchantmentLevel(
                Enchantments.BLOCK_FORTUNE, player.getMainHandItem());

        for (BlockPos pos : positions) {
            var state = level.getBlockState(pos);
            if (state.isAir()) continue;

            // Block break XP (fortune-aware for ores that care)
            totalXp += state.getExpDrop(level, level.getRandom(), pos, fortuneLevel, 0);

            // Drops with fortune applied via tool (Block.getDrops honours item enchantments)
            List<ItemStack> blockDrops = new ArrayList<>(Block.getDrops(
                    state, level, pos, level.getBlockEntity(pos), player, player.getMainHandItem()));

            if (blockDrops.isEmpty()) {
                var blockItem = state.getBlock().asItem();
                if (blockItem != Items.AIR)
                    blockDrops.add(new ItemStack(blockItem));
            }

            if (autoSmelt) {
                List<ItemStack> processed = new ArrayList<>(blockDrops.size());
                for (ItemStack drop : blockDrops) {
                    var recipe = getSmeltingRecipeFor(level, drop);
                    if (recipe.isPresent()) {
                        var r = recipe.get();
                        ItemStack result = r.getResultItem(level.registryAccess()).copy();
                        // Scale result count by drop count (1 raw_iron × 4 drops → 4 iron_ingot)
                        result.setCount(result.getCount() * drop.getCount());
                        // Extra fortune multiplier on smelt result, matching 1.12.2
                        if (fortuneLevel > 0) {
                            int mult = level.getRandom().nextInt(fortuneLevel + 2);
                            if (mult == 0) mult = 1;
                            result.setCount(result.getCount() * mult);
                        }
                        // Furnace XP scales with final result count
                        totalXp += r.getExperience() * result.getCount();
                        processed.add(result);
                    } else {
                        processed.add(drop);
                    }
                }
                allDrops.addAll(processed);
            } else {
                allDrops.addAll(blockDrops);
            }

            // Compact when large to avoid OOM on huge areas (matches 1.12.2 5 000-entry threshold)
            if (allDrops.size() > 5_000) compactDrops(allDrops);
        }
        return new MiningResult(allDrops, totalXp);
    }

    private static Optional<SmeltingRecipe> getSmeltingRecipeFor(Level level, ItemStack stack) {
        if (stack.isEmpty()) return Optional.empty();
        return level.getRecipeManager()
                .getRecipesFor(RecipeType.SMELTING, new SimpleContainer(stack), level)
                .stream().findFirst();
    }

    private static void spawnXP(ServerLevel level, BlockPos pos, int xp) {
        if (xp <= 0) return;
        level.addFreshEntity(new ExperienceOrb(
                level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, xp));
    }

    private record MiningResult(List<ItemStack> drops, float xp) {}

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
