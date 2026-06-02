package com.omnipotent.common.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.omnipotent.Omnipotent;
import com.omnipotent.common.capability.ModCapabilities;
import com.omnipotent.util.KaiaUtil;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.stream.Collectors;

import static net.minecraft.commands.Commands.literal;

/**
 * /omni — admin command for Omnipotent mod.
 * Port of 1.12.2 CommandOmni to Brigadier in 1.20.1.
 *
 * Subcommands:
 *   /omni reload                        — reload configs (owner only)
 *   /omni removeCantRespawn <player>    — remove player from cantRespawn list (owner only)
 *   /omni removeKaia <player>           — initiate challenge to remove Kaia (any player)
 *   /omni listBlockedEntities           — list entities blocked from spawning
 *   /omni allowEntity <id>              — allow entity spawn again (owner only)
 *   /omni blockEntity <id>             — block entity from spawning (owner only)
 */
@Mod.EventBusSubscriber(modid = Omnipotent.MODID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public class CommandOmni {

    private static final String OWNER_NAME = "gamerYToffi";

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();

        d.register(literal("omni")
                // --- reload ---
                .then(literal("reload")
                        .requires(src -> isOwner(src) || src.hasPermission(4))
                        .executes(ctx -> {
                            com.omnipotent.ServerConfig.reload();
                            sendSuccess(ctx, "Configuration reloaded.");
                            return 1;
                        })
                )
                // --- removeCantRespawn ---
                .then(literal("removeCantRespawn")
                        .requires(src -> isOwner(src) || src.hasPermission(4))
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (var p : ctx.getSource().getServer().getPlayerList().getPlayers())
                                        builder.suggest(p.getName().getString());
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "player");
                                    ServerPlayer target = ctx.getSource().getServer()
                                            .getPlayerList().getPlayerByName(name);
                                    if (target == null) {
                                        sendError(ctx, "Player not found.");
                                        return 0;
                                    }
                                    // Remove from Kaia NBT of all online holders
                                    for (ServerPlayer p : ctx.getSource().getServer()
                                            .getPlayerList().getPlayers()) {
                                        KaiaUtil.findKaiaInInventory(p).ifPresent(kaia ->
                                                kaia.removeFromList("cantRespawn", target.getStringUUID()));
                                    }
                                    // Also remove from server-level persistent file
                                    com.omnipotent.ServerConfig.removePlayerCantRespawn(target.getStringUUID());
                                    sendSuccess(ctx, "Player removed from cantRespawn lists.");
                                    return 1;
                                })
                        )
                )
                // --- removeKaia — requires cryptographic challenge (P-521 / SHA512withECDSA) ---
                .then(literal("removeKaia")
                        .then(Commands.argument("player", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    for (var p : ctx.getSource().getServer().getPlayerList().getPlayers())
                                        builder.suggest(p.getName().getString());
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String name = StringArgumentType.getString(ctx, "player");
                                    ServerPlayer target = ctx.getSource().getServer()
                                            .getPlayerList().getPlayerByName(name);
                                    if (target == null) {
                                        sendError(ctx, "Player not found.");
                                        return 0;
                                    }
                                    // Send cryptographic challenge — target must sign with gamerKey.txt/pem.
                                    // Only the holder of the matching private key can complete the removal.
                                    byte[] randomBytes = new byte[64];
                                    new java.security.SecureRandom().nextBytes(randomBytes);
                                    String challenge = java.util.Base64.getEncoder().encodeToString(randomBytes);
                                    com.omnipotent.util.player.PlayerData.storeChallenge(target, challenge);
                                    com.omnipotent.common.network.NetworkRegister.sendToPlayer(
                                            new com.omnipotent.common.network.packets.ValidationChallengePacket("remove", challenge),
                                            target);
                                    sendSuccess(ctx, "Challenge sent to " + name + " — awaiting key signature.");
                                    return 1;
                                })
                        )
                )
                // --- listBlockedEntities ---
                .then(literal("listBlockedEntities")
                        .executes(ctx -> {
                            var cap = ctx.getSource().getLevel()
                                    .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                            if (cap == null || cap.deniedEntityKeys().isEmpty()) {
                                sendSuccess(ctx, "No entities are currently blocked.");
                            } else {
                                String list = String.join(", ", cap.deniedEntityKeys());
                                sendSuccess(ctx, "Blocked entities: " + list);
                            }
                            return 1;
                        })
                )
                // --- allowEntity ---
                .then(literal("allowEntity")
                        .requires(src -> isOwner(src) || src.hasPermission(4))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    var cap = ctx.getSource().getLevel()
                                            .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                                    if (cap != null)
                                        cap.deniedEntityKeys().forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    var cap = ctx.getSource().getLevel()
                                            .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                                    if (cap != null) {
                                        cap.allow(id);
                                        sendSuccess(ctx, "Entity " + id + " is now allowed to spawn.");
                                    }
                                    return 1;
                                })
                        )
                )
                // --- blockEntity ---
                .then(literal("blockEntity")
                        .requires(src -> isOwner(src) || src.hasPermission(4))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    ForgeRegistries.ENTITY_TYPES.getKeys()
                                            .forEach(k -> builder.suggest(k.toString()));
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    var cap = ctx.getSource().getLevel()
                                            .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                                    if (cap != null) {
                                        cap.deny(id);
                                        sendSuccess(ctx, "Entity " + id + " is now blocked from spawning.");
                                    }
                                    return 1;
                                })
                        )
                )
                // --- protectEntity (mark as unbannable by Kaia holders) ---
                .then(literal("protectEntity")
                        .requires(src -> isOwner(src) || src.hasPermission(4))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    ForgeRegistries.ENTITY_TYPES.getKeys()
                                            .forEach(k -> builder.suggest(k.toString()));
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    var cap = ctx.getSource().getLevel()
                                            .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                                    if (cap != null) {
                                        cap.protect(id);
                                        sendSuccess(ctx, "Entity " + id + " is now protected — Kaia holders cannot ban it.");
                                    }
                                    return 1;
                                })
                        )
                )
                // --- unprotectEntity (remove admin protection) ---
                .then(literal("unprotectEntity")
                        .requires(src -> isOwner(src) || src.hasPermission(4))
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests((ctx, builder) -> {
                                    var cap = ctx.getSource().getLevel()
                                            .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                                    if (cap != null)
                                        cap.protectedEntityKeys().forEach(builder::suggest);
                                    return builder.buildFuture();
                                })
                                .executes(ctx -> {
                                    String id = StringArgumentType.getString(ctx, "id");
                                    var cap = ctx.getSource().getLevel()
                                            .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                                    if (cap != null) {
                                        cap.unprotect(id);
                                        sendSuccess(ctx, "Entity " + id + " is no longer protected.");
                                    }
                                    return 1;
                                })
                        )
                )
                // --- listProtectedEntities ---
                .then(literal("listProtectedEntities")
                        .executes(ctx -> {
                            var cap = ctx.getSource().getLevel()
                                    .getCapability(ModCapabilities.SPAWN_CONTROL).orElse(null);
                            if (cap == null || cap.protectedEntityKeys().isEmpty()) {
                                sendSuccess(ctx, "No entities are currently protected.");
                            } else {
                                sendSuccess(ctx, "Protected entities: " + String.join(", ", cap.protectedEntityKeys()));
                            }
                            return 1;
                        })
                )
                // --- help / fallback ---
                .executes(ctx -> {
                    sendSuccess(ctx, "/omni reload | removeCantRespawn <player> | removeKaia <player> | listBlockedEntities | allowEntity <id> | blockEntity <id> | protectEntity <id> | unprotectEntity <id> | listProtectedEntities");
                    return 1;
                })
        );
    }

    private static boolean isOwner(CommandSourceStack src) {
        return src.getTextName().equals(OWNER_NAME);
    }

    private static void sendSuccess(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().sendSuccess(() -> Component.literal("§a[Omni] " + msg), false);
    }

    private static void sendError(CommandContext<CommandSourceStack> ctx, String msg) {
        ctx.getSource().sendFailure(Component.literal("§c[Omni] " + msg));
    }
}
