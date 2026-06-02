package com.omnipotent.common.event;

import com.omnipotent.acessor.IEntityPlayer;
import com.omnipotent.common.capability.IBlockMode;
import com.omnipotent.common.capability.ModCapabilities;
import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.constant.NbtNumberValues;
import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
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
import net.minecraftforge.event.entity.item.ItemExpireEvent;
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

    /** Sync IKaiaBrand capability to server on player login (port of PlayerLoggedInEventHandler). */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        player.getCapability(ModCapabilities.KAIA_BRAND).ifPresent(cap -> {
            var kaias = cap.popAllKaias();
            for (var kaia : kaias) {
                if (!player.getInventory().add(kaia))
                    player.drop(kaia, false);
            }
        });
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onLivingTick(LivingEvent.LivingTickEvent event) {
        if (!(event.getEntity() instanceof Player player)) return;

        Optional<KaiaWrapper> inventoryKaia = KaiaUtil.findKaiaInInventory(player);
        boolean hasKaia = inventoryKaia.isPresent();

        if (hasKaia && player instanceof ServerPlayer sp) {
            IBlockMode blockMode = sp.getCapability(ModCapabilities.BLOCK_MODE).orElse(null);
            if (blockMode != null) {
                boolean blockCreative  = blockMode.getBlockCreativeMode() && sp.isCreative();
                boolean blockSpectator = blockMode.getBlockNoEditMode() && sp.isSpectator();
                if (blockCreative || blockSpectator)
                    sp.setGameMode(GameType.SURVIVAL);
            }
        }

        if (hasKaia) {
            if (player.getHealth() < 5f)
                player.setHealth(player.getMaxHealth());

            if (player instanceof IEntityPlayer iep) {
                iep.setHasKaia(true);
                iep.setRenderSpecialName(true);
            }

            var abilities = player.getAbilities();
            if (!abilities.mayfly) {
                abilities.mayfly = true;
                player.onUpdateAbilities();
            }

            Optional<KaiaWrapper> reachKaia = KaiaUtil.findKaiaInMainHand(player);
            if (reachKaia.isEmpty()) reachKaia = KaiaWrapper.wrapIfKaia(player.getOffhandItem());
            if (reachKaia.isEmpty()) reachKaia = inventoryKaia;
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
            Kaia.removeReachModifier(player);
        }
    }

    /**
     * Port of 1.12.2 cancelTimeItem: prevent Kaia items from despawning after
     * the vanilla 5-minute item expiry (ItemEntity.age >= lifespan).
     */
    @SubscribeEvent
    public void onItemExpire(ItemExpireEvent event) {
        if (event.getEntity().getItem().getItem() instanceof Kaia
                && event.getEntity().getItem().hasTag()) {
            event.setCanceled(true);
            event.setExtraLife(200); // add 10s each time, preventing total expire
        }
    }

    /**
     * Port of 1.12.2 PlayerClone: copy KaiaBrand capability from the old
     * player entity to the new one on death/respawn.
     * Without this, the summoned-Kaia UUID list is lost when the player dies.
     */
    @SubscribeEvent
    public void onPlayerClone(PlayerEvent.Clone event) {
        if (!event.isWasDeath()) return;
        // reviveCaps() restores capability access on the original (invalidated after clone)
        event.getOriginal().reviveCaps();
        try {
            event.getOriginal().getCapability(ModCapabilities.KAIA_BRAND).ifPresent(oldCap ->
                event.getEntity().getCapability(ModCapabilities.KAIA_BRAND).ifPresent(newCap -> {
                    newCap.brandKaias(oldCap.peekKaias());
                    oldCap.getSummonedUUIDs().forEach(newCap::addSummonedUUID);
                })
            );
        } finally {
            event.getOriginal().invalidateCaps();
        }
    }

    /**
     * Port of 1.12.2 MixinEntityPlayerMp.die() rescueBeforeDeath path.
     *
     * MixinServerPlayer already cancels death for players WITH Kaia in inventory.
     * This covers: player DROPPED their Kaia (in IKaiaBrand brand list, not inventory)
     * and is dying. If any branded Kaia has rescueBeforeDeath=true → return Kaias + cancel.
     *
     * Priority LOWEST + receiveCanceled=true matches 1.12.2 KaiaEvent.killEvent — runs
     * after all other mods as a final safety net.
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onLivingDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        if (KaiaUtil.hasInInventoryKaia(player)) return; // MixinServerPlayer handles this

        var cap = player.getCapability(ModCapabilities.KAIA_BRAND).orElse(null);
        if (cap == null || cap.peekKaias().isEmpty()) return;

        boolean shouldRescue = cap.peekKaias().stream()
                .anyMatch(k -> new KaiaWrapper(k).getBoolean(NbtBooleanValues.rescueBeforeDeath));
        if (!shouldRescue) return;

        // Return branded Kaias to inventory (port of returnKaiaOfOwner in 1.12.2 rescue path)
        for (var kaia : cap.popAllKaias()) {
            if (!player.getInventory().add(kaia))
                player.drop(kaia, false);
        }
        player.setHealth(player.getMaxHealth());
        event.setCanceled(true);
    }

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

    /**
     * Intercept Kaia drops (ItemTossEvent fires before EntityJoinLevel).
     * Owner drop: cancel, brand for G-key recovery, spawn lightning.
     * Non-owner: let it enter the world (invulnerable, no pickup delay).
     */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public void onItemToss(ItemTossEvent event) {
        if (!(event.getEntity().getItem().getItem() instanceof Kaia)) return;
        if (event.getPlayer().level().isClientSide()) return;

        ItemStack stack = event.getEntity().getItem();
        KaiaWrapper wrapper = new KaiaWrapper(stack);
        Player player = event.getPlayer();

        if (!wrapper.isOwner(player)) {
            event.getEntity().setInvulnerable(true);
            event.getEntity().setDefaultPickUpDelay();
            return;
        }

        event.setCanceled(true);
        player.sendSystemMessage(Component.literal(
                ChatFormatting.AQUA + "Your Kaia is nearby — press G to return it"));
        player.getCapability(ModCapabilities.KAIA_BRAND).ifPresent(cap ->
                cap.brandKaias(java.util.List.of(stack.copy())));

        if (player.level() instanceof ServerLevel serverLevel) {
            var bolt = com.omnipotent.Omnipotent.CUSTOM_LIGHTNING.get().create(serverLevel);
            if (bolt != null) {
                bolt.moveTo(event.getEntity().getX(), event.getEntity().getY(), event.getEntity().getZ());
                serverLevel.addFreshEntity(bolt);
            }
        }
    }

    /**
     * Port of 1.12.2 onEntityItemJoinWorld.
     * Priority LOWEST with receiveCanceled=true matches original — runs after all
     * other handlers, including already-cancelled events (so we can un-cancel for
     * Kaia holders if needed).
     */
    @SubscribeEvent(priority = EventPriority.LOWEST, receiveCanceled = true)
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) return;

        // Port of 1.12.2 stopJoinOfEntity: block entities whose class is in
        // antiEntity (temporarily added during Kaia kill sequences to prevent
        // respawn mechanics from re-entering the world mid-kill).
        Entity joining = event.getEntity();
        for (Class<? extends Entity> blocked : KaiaUtil.antiEntity) {
            if (blocked.isInstance(joining)) {
                event.setCanceled(true);
                return;
            }
        }

        if (!(joining instanceof ItemEntity ie)) return;
        if (!(ie.getItem().getItem() instanceof Kaia)) return;

        // 1.12.2: un-cancel if a Kaia holder entity was blocked from joining
        if (event.isCanceled() && KaiaUtil.hasInInventoryKaia(ie))
            event.setCanceled(false);

        KaiaWrapper wrapper = new KaiaWrapper(ie.getItem());
        if (!wrapper.hasOwner()) {
            ie.setInvulnerable(true);
            ie.setDefaultPickUpDelay();
            return;
        }

        Optional<net.minecraft.world.entity.player.Player> ownerOpt = wrapper.getOwner();
        if (ownerOpt.isPresent()) {
            event.setCanceled(true);
            var owner = ownerOpt.get();
            owner.sendSystemMessage(Component.literal(
                    ChatFormatting.AQUA + "Your Kaia is nearby — press G to return it"));
            owner.getCapability(ModCapabilities.KAIA_BRAND)
                    .ifPresent(cap -> cap.brandKaias(java.util.List.of(ie.getItem().copy())));
            if (event.getLevel() instanceof ServerLevel serverLevel) {
                var bolt = com.omnipotent.Omnipotent.CUSTOM_LIGHTNING.get().create(serverLevel);
                if (bolt != null) {
                    bolt.moveTo(ie.getX(), ie.getY(), ie.getZ());
                    serverLevel.addFreshEntity(bolt);
                }
            }
        } else {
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
        if (!stack.hasTag()) return;
        if (!new KaiaWrapper(stack).isOwner(player))
            event.setCanceled(true);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public void onPlayerRespawn(PlayerEvent.PlayerRespawnEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer respawned)) return;

        if (com.omnipotent.ServerConfig.isPlayerBanned(respawned.getStringUUID())) {
            respawned.kill();
            return;
        }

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
