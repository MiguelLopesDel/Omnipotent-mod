package com.omnipotent.util;

import com.omnipotent.common.capability.ModCapabilities;
import com.omnipotent.common.entity.CustomLightningBolt;
import com.omnipotent.common.item.Kaia;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Port of 1.12.2 MixinWorld.removeTileEntity Kaia-recovery logic.
 *
 * When a container holding a Kaia is destroyed (any cause — destroy, setBlock,
 * removeBlock — all go through Level.removeBlockEntity()):
 *   - Owner online  → add to IKaiaBrand + spawn lightning + send recovery message
 *   - Owner offline → write to kaia_recovery/<uuid>.nbt in the world save;
 *                     on next login the player receives the Kaia back
 *
 * The kaia_recovery/ directory avoids touching the player .dat file directly,
 * eliminating race conditions with the server's own save cycle.
 */
public final class KaiaContainerRecovery {

    private static final Logger LOG = LoggerFactory.getLogger(KaiaContainerRecovery.class);
    private static final String RECOVERY_DIR = "kaia_recovery";

    private KaiaContainerRecovery() {}

    public static void handleContainerRemoval(ServerLevel level, Container container) {
        MinecraftServer server = level.getServer();
        for (int i = 0; i < container.getContainerSize(); i++) {
            ItemStack stack = container.getItem(i);
            if (!(stack.getItem() instanceof Kaia)) continue;
            KaiaWrapper kaia = new KaiaWrapper(stack);
            kaia.getOwner().ifPresentOrElse(
                    owner -> handleOnline((ServerPlayer) owner, stack, level),
                    () -> kaia.getOwnerUUID().ifPresent(uuid -> handleOffline(server, uuid, stack))
            );
            // Clear the slot so vanilla block-drop doesn't create a duplicate ItemEntity
            // (which would re-trigger onEntityJoinLevel and double-brand/double-lightning)
            container.setItem(i, ItemStack.EMPTY);
        }
    }

    // ---- online owner ----

    private static void handleOnline(ServerPlayer player, ItemStack kaia, ServerLevel level) {
        player.getCapability(ModCapabilities.KAIA_BRAND).ifPresent(cap -> cap.brandKaias(List.of(kaia)));
        player.sendSystemMessage(Component.translatable("omnipotent.message.kaia_in_container_destroyed")
                .withStyle(ChatFormatting.AQUA));
        net.minecraft.core.BlockPos playerPos = player.blockPosition();
        CustomLightningBolt bolt = new CustomLightningBolt(
                net.minecraft.world.entity.EntityType.LIGHTNING_BOLT, level);
        bolt.moveTo(playerPos.getX(), playerPos.getY(), playerPos.getZ());
        bolt.setVisualOnly(true);
        level.addFreshEntity(bolt);
    }

    // ---- offline owner ----

    public static void handleOffline(MinecraftServer server, UUID ownerUUID, ItemStack kaia) {
        try {
            Path recoveryDir = server.getWorldPath(LevelResource.ROOT).resolve(RECOVERY_DIR);
            Files.createDirectories(recoveryDir);
            File recoveryFile = recoveryDir.resolve(ownerUUID + ".nbt").toFile();

            CompoundTag root = recoveryFile.exists() ? NbtIo.read(recoveryFile) : new CompoundTag();
            ListTag list = root.contains("kaias", Tag.TAG_LIST)
                    ? root.getList("kaias", Tag.TAG_COMPOUND)
                    : new ListTag();

            CompoundTag entry = new CompoundTag();
            kaia.save(entry);
            list.add(entry);
            root.put("kaias", list);
            NbtIo.write(root, recoveryFile);
        } catch (IOException e) {
            LOG.error("Failed to save Kaia recovery for offline player {}", ownerUUID, e);
        }
    }

    // ---- called on player login ----

    public static void checkAndRestoreOnLogin(ServerPlayer player) {
        try {
            Path recoveryFile = player.server.getWorldPath(LevelResource.ROOT)
                    .resolve(RECOVERY_DIR)
                    .resolve(player.getStringUUID() + ".nbt");
            if (!Files.exists(recoveryFile)) return;

            CompoundTag root = NbtIo.read(recoveryFile.toFile());
            if (root == null || !root.contains("kaias", Tag.TAG_LIST)) return;

            ListTag list = root.getList("kaias", Tag.TAG_COMPOUND);
            List<ItemStack> restored = new ArrayList<>();
            for (int i = 0; i < list.size(); i++) {
                ItemStack stack = ItemStack.of(list.getCompound(i));
                if (!stack.isEmpty()) restored.add(stack);
            }

            if (restored.isEmpty()) {
                Files.deleteIfExists(recoveryFile);
                return;
            }

            for (ItemStack stack : restored) {
                if (!player.getInventory().add(stack)) {
                    // Inventory full — drop at feet
                    player.drop(stack, false);
                }
            }
            player.sendSystemMessage(Component.translatable("omnipotent.message.kaia_recovered",
                    restored.size()).withStyle(ChatFormatting.AQUA));

            Files.deleteIfExists(recoveryFile);
        } catch (IOException e) {
            LOG.error("Failed to restore Kaia recovery for player {}", player.getGameProfile().getName(), e);
        }
    }
}
