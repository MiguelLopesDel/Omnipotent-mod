package com.omnipotent.common.event;

import com.omnipotent.Omnipotent;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Sealed-dimension specific event handlers.
 *
 * Rules ported from 1.12.2 WorldProviderMod:
 *   - All living entities call enablePersistence() so they never despawn
 *     (limited to ≤100 entities in the level to avoid performance issues)
 *   - Players receive a welcome message on entry
 */
public class SealedDimensionEvents {

    private static final int MAX_PERSIST_COUNT = 100;

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent event) {
        if (event.phase != TickEvent.Phase.END) return;
        if (!(event.level instanceof ServerLevel level)) return;
        if (!level.dimension().equals(Omnipotent.SEALED_LEVEL)) return;

        var entities = level.getAllEntities();
        int count = 0;
        for (var entity : entities) {
            if (++count > MAX_PERSIST_COUNT) break;
            if (entity instanceof Mob mob)
                mob.setPersistenceRequired();
        }
    }

    @SubscribeEvent
    public void onEntityJoinLevel(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        if (!level.dimension().equals(Omnipotent.SEALED_LEVEL)) return;
        if (!(event.getEntity() instanceof Player player)) return;

        player.sendSystemMessage(Component.literal(
                ChatFormatting.AQUA + "Seja bem-vindo à dimensão selada."));
    }
}
