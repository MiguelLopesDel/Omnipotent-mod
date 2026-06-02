package com.omnipotent.common.event;

import com.omnipotent.common.capability.ModCapabilities;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.living.MobSpawnEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Per-world entity-spawn control using ISpawnControl capability.
 * Ports LivingSpawnEventCheckSpawnListener and LivingSpawnEventSpecialSpawnListener.
 */
public class SpawnControlEvent {

    @SubscribeEvent
    public void onSpawnPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (shouldDeny(level, entityKey(event.getEntityType())))
            event.setResult(Event.Result.DENY);
    }

    @SubscribeEvent
    public void onFinalizeSpawn(MobSpawnEvent.FinalizeSpawn event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (shouldDeny(level, entityKey(event.getEntity().getType())))
            event.setSpawnCancelled(true);
    }

    private boolean shouldDeny(ServerLevel level, String key) {
        return level.getCapability(ModCapabilities.SPAWN_CONTROL)
                .map(sc -> sc.shouldDenySpawn(key))
                .orElse(false);
    }

    private String entityKey(net.minecraft.world.entity.EntityType<?> type) {
        var key = ForgeRegistries.ENTITY_TYPES.getKey(type);
        return key != null ? key.toString() : type.toShortString();
    }
}
