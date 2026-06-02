package com.omnipotent.common.event;

import com.mojang.logging.LogUtils;
import com.omnipotent.acessor.IEntityPlayer;
import com.omnipotent.common.capability.IBlockMode;
import com.omnipotent.common.capability.ModCapabilities;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.constant.NbtNumberValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import org.slf4j.Logger;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.item.ItemTossEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingDropsEvent;
import net.minecraftforge.event.entity.living.LivingExperienceDropEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;
import java.util.Optional;
import java.util.stream.Collectors;

public class EntityEvent {

    private static final Logger LOG = LogUtils.getLogger();


    /** Sync IKaiaBrand capability to server on player login (port of PlayerLoggedInEventHandler). */
    @SubscribeEvent
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        player.getCapability(ModCapabilities.KAIA_BRAND).ifPresent(cap -> {
            var peeked = cap.peekKaias();
            LOG.info("[GaiaG] PlayerLoggedIn — brand list has {} Kaias BEFORE restore", peeked.size());
            var kaias = cap.popAllKaias();
            LOG.info("[GaiaG] Popped {} Kaias, restoring to inventory...", kaias.size());
            for (var kaia : kaias) {
                if (!player.getInventory().add(kaia))
                    player.drop(kaia, false);
            }
        });
    }



    @SubscribeEvent
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        // Single inventory scan — reused for both hasKaia check and reach fallback.
        Optional<KaiaWrapper> inventoryKaia = KaiaUtil.findKaiaInInventory(player);
        boolean hasKaia = inventoryKaia.isPresent();

        if (hasKaia && player instanceof ServerPlayer sp) {
            // blockCreativeMode: if flag set and player is in Creative → force Survival
            // blockNoEditMode:   if flag set and player is in Spectator → force Survival
            IBlockMode blockMode = sp.getCapability(ModCapabilities.BLOCK_MODE).orElse(null);
            if (blockMode != null) {
                boolean blockCreative  = blockMode.getBlockCreativeMode() && sp.isCreative();
                boolean blockSpectator = blockMode.getBlockNoEditMode() && sp.isSpectator();
                if (blockCreative || blockSpectator)
                    sp.setGameMode(GameType.SURVIVAL);
            }
        }

        if (hasKaia) {
            // Health never drops below 5
            if (player.getHealth() < 5f)
                player.setHealth(player.getMaxHealth());

            // Mark the accessor for rainbow name rendering
            if (player instanceof IEntityPlayer iep) {
                iep.setHasKaia(true);
                iep.setRenderSpecialName(true);
            }

            // Enable creative-style flight
            var abilities = player.getAbilities();
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                abilities.flying = player.getAbilities().flying;
                player.onUpdateAbilities();
            }

            // Apply reach distance from the highest-priority Kaia:
            //   main hand > off hand > first found in inventory
            // Re-applied every tick so world-reload / drop-pickup never leave a stale value.
            Optional<KaiaWrapper> reachKaia = KaiaUtil.findKaiaInMainHand(player);
            if (reachKaia.isEmpty())
                reachKaia = KaiaWrapper.wrapIfKaia(player.getOffhandItem());
            if (reachKaia.isEmpty())
                reachKaia = inventoryKaia;
            reachKaia.ifPresent(k -> Kaia.applyReachModifier(
                    player, k.getInteger(NbtNumberValues.blockReachDistance)));
        }

        if (!hasKaia) {
            if (player instanceof IEntityPlayer iep) {
                iep.setHasKaia(false);
                iep.setRenderSpecialName(false);
            }
            var abilities = player.getAbilities();
            if (abilities.mayfly && !player.isCreative() && !player.isSpectator()) {
                abilities.mayfly = false;
                abilities.flying = false;
                player.onUpdateAbilities();
            }
            // Reset reach to vanilla default when no Kaia in inventory
            Kaia.removeReachModifier(player);
        }
    }

    /**
     * rescueBeforeDeath: if the dying player holds a Kaia with this flag, cancel death
     * and restore full health. Catches burst-damage cases the tick health-floor misses.
     * Matches the 1.12.2 MixinEntityPlayerMp.onDeath rescue path.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInInventory(player);
        if (opt.isEmpty()) return;
        KaiaWrapper kaia = opt.get();
        if (!kaia.getBoolean(NbtBooleanValues.rescueBeforeDeath)) return;

        player.setHealth(player.getMaxHealth());
        event.setCanceled(true);
    }

    /**
     * autoBackPackEntities: intercept item drops → Kaia backpack instead of ground.
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingDrops(LivingDropsEvent event) {
        if (!(event.getSource().getEntity() instanceof Player killer)) return;
        Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInInventory(killer);
        if (opt.isEmpty()) return;
        KaiaWrapper kaia = opt.get();
        if (!kaia.getBoolean(NbtBooleanValues.autoBackPackEntities)) return;

        List<ItemStack> drops = event.getDrops().stream()
                .map(ItemEntity::getItem)
                .filter(s -> !s.isEmpty())
                .collect(Collectors.toList());

        if (!drops.isEmpty()) {
            kaia.addItemsToBackpack(drops, killer.containerMenu);
            event.setCanceled(true);
        }
    }

    /**
     * autoBackPackEntities: XP also goes directly to the player instead of
     * spawning orbs on the ground (mirrors item-drop intercept above).
     */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public void onLivingXpDrop(LivingExperienceDropEvent event) {
        Player killer = event.getAttackingPlayer();
        if (killer == null) return;
        Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInInventory(killer);
        if (opt.isEmpty()) return;
        if (!opt.get().getBoolean(NbtBooleanValues.autoBackPackEntities)) return;

        int xp = event.getDroppedExperience();
        if (xp > 0) killer.giveExperiencePoints(xp);
        event.setCanceled(true);
    }

    // ========================================================================
    // OWNER PROTECTION — pickup + join + returnKaia
    // ========================================================================

    // ========================================================================
    // KAIA DROP INTERCEPT — ItemTossEvent fires BEFORE addFreshEntity in ForgeHooks.
    // ========================================================================

    /**
     * Intercept Kaia drops at the ItemTossEvent level (fires in ForgeHooks.onPlayerTossEvent
     * BEFORE addFreshEntity is called). If we wait for EntityJoinLevelEvent, the entity
     * is already in the world queue.
     *
     * Owner online  → cancel event, brand Kaia, send message + lightning.
     * No owner      → never happens (Kaia always has an owner after first tick).
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onItemToss(ItemTossEvent event) {
        if (!(event.getEntity().getItem().getItem() instanceof Kaia)) return;
        if (event.getPlayer().level().isClientSide()) return;

        ItemStack stack = event.getEntity().getItem();
        KaiaWrapper wrapper = new KaiaWrapper(stack);
        Player player = event.getPlayer();

        LOG.warn("[KaiaDrop] ItemTossEvent — player='{}' hasOwner={} ownerName='{}'",
                player.getGameProfile().getName(),
                wrapper.hasOwner(),
                wrapper.hasOwner() ? wrapper.getNbt().getString("ownerName") : "N/A");

        if (!wrapper.isOwner(player)) {
            LOG.warn("[KaiaDrop] Player '{}' is NOT owner → letting toss proceed (Kaia enters world)", player.getGameProfile().getName());
            event.getEntity().setInvulnerable(true);
            event.getEntity().setDefaultPickUpDelay();
            return;
        }

        // Owner dropped their own Kaia — cancel toss, brand for G-key recovery
        event.setCanceled(true);
        LOG.warn("[KaiaDrop] ItemTossEvent CANCELED — branding for G-key recovery");

        player.sendSystemMessage(Component.literal(
                ChatFormatting.AQUA + "Your Kaia is nearby — press G to return it"));
        player.getCapability(ModCapabilities.KAIA_BRAND).ifPresent(cap -> {
            cap.brandKaias(java.util.List.of(stack.copy()));
            LOG.warn("[KaiaDrop] Branded — brand list size={}", cap.peekKaias().size());
        });

        // Spawn cosmetic lightning at drop position
        if (player.level() instanceof ServerLevel serverLevel) {
            var bolt = com.omnipotent.Omnipotent.CUSTOM_LIGHTNING.get().create(serverLevel);
            if (bolt != null) {
                bolt.moveTo(event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ());
                serverLevel.addFreshEntity(bolt);
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getEntity() instanceof ItemEntity ie)) return;
        if (!(ie.getItem().getItem() instanceof Kaia)) return;
        if (event.getLevel().isClientSide()) return;

        LOG.warn("[KaiaDrop] EntityJoinLevelEvent fired — side=SERVER pos=({},{},{}) alreadyCanceled={}",
                (int)ie.getX(), (int)ie.getY(), (int)ie.getZ(), event.isCanceled());

        KaiaWrapper wrapper = new KaiaWrapper(ie.getItem());
        boolean hasOwner = wrapper.hasOwner();
        LOG.warn("[KaiaDrop] hasOwner={} ownerID='{}' ownerName='{}'",
                hasOwner,
                wrapper.getNbt().getString("ownerID"),
                wrapper.getNbt().getString("ownerName"));

        if (!hasOwner) {
            LOG.warn("[KaiaDrop] No owner → item enters world (invulnerable)");
            ie.setInvulnerable(true);
            ie.setDefaultPickUpDelay();
            return;
        }

        Optional<net.minecraft.world.entity.player.Player> ownerOpt = wrapper.getOwner();
        LOG.warn("[KaiaDrop] getOwner() present={}", ownerOpt.isPresent());

        if (ownerOpt.isPresent()) {
            event.setCanceled(true);
            LOG.warn("[KaiaDrop] Event CANCELED — branding Kaia for owner '{}'", ownerOpt.get().getName().getString());

            double px = ie.getX(), py = ie.getY(), pz = ie.getZ();
            var owner = ownerOpt.get();
            owner.sendSystemMessage(Component.literal(
                    ChatFormatting.AQUA + "Your Kaia is nearby — press G to return it"));
            owner.getCapability(ModCapabilities.KAIA_BRAND)
                    .ifPresent(cap -> {
                        cap.brandKaias(java.util.List.of(ie.getItem().copy()));
                        LOG.warn("[KaiaDrop] Branded — brand list size now={}", cap.peekKaias().size());
                    });
            if (event.getLevel() instanceof ServerLevel serverLevel) {
                var bolt = com.omnipotent.Omnipotent.CUSTOM_LIGHTNING.get().create(serverLevel);
                if (bolt != null) {
                    bolt.moveTo(px, py, pz);
                    serverLevel.addFreshEntity(bolt);
                }
            }
        } else {
            LOG.info("[KaiaDrop] getOwner() returned empty → item enters world (invulnerable)");
            ie.setInvulnerable(true);
            ie.setDefaultPickUpDelay();
        }
    }

    @SubscribeEvent
    public void onItemPickup(EntityItemPickupEvent event) {
        if (!(event.getItem().getItem().getItem() instanceof Kaia)) return;
        if (event.getEntity().level().isClientSide()) return;
        Player player = event.getEntity();
        ItemStack stack = event.getItem().getItem();
        if (!stack.hasTag()) {
            LOG.info("[KaiaDrop] onItemPickup — Kaia has no tag, allowing pickup by {}", player.getName().getString());
            return;
        }
        KaiaWrapper w = new KaiaWrapper(stack);
        boolean owner = w.isOwner(player);
        LOG.info("[KaiaDrop] onItemPickup — player='{}' isOwner={}", player.getName().getString(), owner);
        if (!owner) event.setCanceled(true);
    }

    /**
     * playersCantRespawn: block respawn for players whose UUID is in the Kaia's cantRespawn list.
     * The server simply kills them again on respawn if they're on the list.
     */
    @SubscribeEvent
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer respawned)) return;

        // Check server-level persistent file first (works even if Kaia holder is offline)
        if (com.omnipotent.ServerConfig.isPlayerBanned(respawned.getStringUUID())) {
            respawned.kill();
            return;
        }

        // Fallback: check Kaia NBT of online holders (covers cases where ban was added
        // in the current session before ServerConfig was flushed, e.g. startup race)
        var server = respawned.getServer();
        if (server == null) return;
        for (ServerPlayer online : server.getPlayerList().getPlayers()) {
            Optional<KaiaWrapper> opt = KaiaUtil.findKaiaInInventory(online);
            if (opt.isEmpty()) continue;
            if (opt.get().listContainsElement("cantRespawn", respawned.getStringUUID())) {
                respawned.kill();
                return;
            }
        }
    }
}
