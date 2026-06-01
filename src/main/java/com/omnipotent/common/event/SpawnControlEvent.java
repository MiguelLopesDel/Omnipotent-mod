package com.omnipotent.common.event;

import com.omnipotent.common.capability.IAntiEntitySpawn;
import com.omnipotent.common.capability.IUnbanEntities;
import com.omnipotent.common.capability.ModCapabilities;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.List;

/**
 * Per-world entity-spawn control using IAntiEntitySpawn + IUnbanEntities capabilities.
 * Ports LivingSpawnEventCheckSpawnListener and LivingSpawnEventSpecialSpawnListener.
 */
public class SpawnControlEvent {

    @SubscribeEvent
    public void onSpawnPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        String key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES
                .getKey(event.getEntityType()) != null
                ? net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES
                .getKey(event.getEntityType()).toString()
                : event.getEntityType().toShortString();
        if (shouldDeny(level, key))
            event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        String key = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES
                .getKey(event.getEntity().getType()) != null
                ? net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES
                .getKey(event.getEntity().getType()).toString()
                : event.getEntity().getType().toShortString();
        if (shouldDeny(level, key))
            event.setSpawnCancelled(true);
    }

    private boolean shouldDeny(ServerLevel level, String entityKey) {
        IAntiEntitySpawn antiSpawn = level.getCapability(ModCapabilities.ANTI_SPAWN).orElse(null);
        if (antiSpawn == null) return false;
        List<String> denied = antiSpawn.deniedEntityKeys();
        if (!denied.contains(entityKey)) return false;

        IUnbanEntities unban = level.getCapability(ModCapabilities.UNBAN_ENTITIES).orElse(null);
        if (unban != null && unban.unbannedEntityKeys().contains(entityKey)) return false;
        return true;
    }
}
