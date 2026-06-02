package com.omnipotent.util.player;

import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server-side in-memory store of per-player challenge strings for the
 * ValidationPacket cryptographic auth system.
 * Port of 1.12.2 PlayerData.
 */
public class PlayerData {

    private static final ConcurrentHashMap<UUID, String> challenges = new ConcurrentHashMap<>();

    public static void storeChallenge(ServerPlayer player, String challenge) {
        challenges.put(player.getUUID(), challenge);
    }

    public static String getChallenge(ServerPlayer player) {
        return challenges.get(player.getUUID());
    }

    @SubscribeEvent
    public void onPlayerLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        challenges.remove(event.getEntity().getUUID());
    }
}
