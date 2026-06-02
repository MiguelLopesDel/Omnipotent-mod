package com.omnipotent;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.reflect.TypeToken;
import com.mojang.logging.LogUtils;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.event.server.ServerStartingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;

import java.io.*;
import java.lang.reflect.Type;
import java.nio.file.*;
import java.util.*;

/**
 * Server-level persistent storage for the cantRespawn list.
 *
 * Port of 1.12.2 Config.java:
 *   - replaces net.minecraftforge.common.config.Configuration with a plain JSON file
 *   - list is independent of the Kaia holder being online — persists across restarts
 *   - file location: config/omnipotent_server.json
 *
 * NOT a mod config for gameplay tuning — purely a runtime-mutable player ban list.
 */
@Mod.EventBusSubscriber(modid = Omnipotent.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class ServerConfig {

    private static final Logger LOGGER = LogUtils.getLogger();
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Type MAP_TYPE = new TypeToken<Map<String, List<String>>>() {}.getType();

    private static Path configPath;
    private static final Set<String> playersCantRespawn = new LinkedHashSet<>();

    @SubscribeEvent
    public static void onServerStarting(ServerStartingEvent event) {
        configPath = FMLPaths.CONFIGDIR.get().resolve("omnipotent_server.json");
        load();
        // Port of 1.12.2 CommonProxy.init: after loading, immediately write back to normalize
        // the file and guarantee it exists on disk (equivalent of reloadConfigsOfFile()).
        save();
    }

    // -----------------------------------------------------------------------
    // Public API — mirrors 1.12.2 Config methods
    // -----------------------------------------------------------------------

    /** Add a player to the cantRespawn list and persist to file. */
    public static synchronized void addPlayerCantRespawn(Player player) {
        if (playersCantRespawn.add(player.getStringUUID()))
            save();
    }

    /** Remove a player from the cantRespawn list by UUID and persist. */
    public static synchronized void removePlayerCantRespawn(String uuid) {
        if (playersCantRespawn.remove(uuid))
            save();
    }

    /** Returns true if the given UUID is in the cantRespawn list. */
    public static synchronized boolean isPlayerBanned(String uuid) {
        return playersCantRespawn.contains(uuid);
    }

    /** Reload the list from disk. Called by /omni reload. */
    public static synchronized void reload() {
        load();
        LOGGER.info("[ServerConfig] cantRespawn list reloaded from disk ({} entries)", playersCantRespawn.size());
    }

    // -----------------------------------------------------------------------
    // File I/O
    // -----------------------------------------------------------------------

    private static void load() {
        playersCantRespawn.clear();
        if (configPath == null || !Files.exists(configPath)) return;
        try (Reader reader = Files.newBufferedReader(configPath)) {
            Map<String, List<String>> data = GSON.fromJson(reader, MAP_TYPE);
            if (data != null && data.containsKey("playersCantRespawn"))
                playersCantRespawn.addAll(data.get("playersCantRespawn"));
            LOGGER.info("[ServerConfig] Loaded cantRespawn list: {} entries", playersCantRespawn.size());
        } catch (IOException e) {
            LOGGER.error("[ServerConfig] Failed to load config: {}", e.getMessage());
        }
    }

    private static void save() {
        if (configPath == null) return;
        try {
            Files.createDirectories(configPath.getParent());
            Map<String, Object> data = new LinkedHashMap<>();
            data.put("playersCantRespawn", new ArrayList<>(playersCantRespawn));
            try (Writer writer = Files.newBufferedWriter(configPath)) {
                GSON.toJson(data, writer);
            }
        } catch (IOException e) {
            LOGGER.error("[ServerConfig] Failed to save config: {}", e.getMessage());
        }
    }
}
