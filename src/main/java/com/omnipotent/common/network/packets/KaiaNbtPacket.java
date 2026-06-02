package com.omnipotent.common.network.packets;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.constant.NbtNumberValues;
import com.omnipotent.constant.NbtStringValues;
import com.omnipotent.util.KaiaConstantsNbt;
import com.omnipotent.util.KaiaWrapper;
import com.mojang.logging.LogUtils;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import org.slf4j.Logger;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.*;
import java.util.function.Supplier;

/**
 * C2S — General-purpose NBT mutation packet for Kaia.
 *
 * Carries:
 *   type      — the NBT key or action name
 *   text      — auxiliary string (enchant ID, player name, dimension coords, etc.)
 *   boolValue — for boolean toggles
 *   intValue  — for integer values or list operation (0=add, 1=remove)
 */
public final class KaiaNbtPacket {

    private static final Logger LOG = LogUtils.getLogger();

    public final String type;
    public final String text;
    public final boolean boolValue;
    public final int intValue;

    public KaiaNbtPacket(String type, boolean boolValue) {
        this(type, "", boolValue, 0);
    }

    public KaiaNbtPacket(String type, int intValue) {
        this(type, "", false, intValue);
    }

    public KaiaNbtPacket(String type, String text, int intValue) {
        this(type, text, false, intValue);
    }

    public KaiaNbtPacket(String type, String text, boolean boolValue, int intValue) {
        this.type = type;
        this.text = text;
        this.boolValue = boolValue;
        this.intValue = intValue;
    }

    public static KaiaNbtPacket decode(FriendlyByteBuf buf) {
        String type = buf.readUtf();
        String text = buf.readUtf();
        boolean boolValue = buf.readBoolean();
        int intValue = buf.readInt();
        return new KaiaNbtPacket(type, text, boolValue, intValue);
    }

    public void encode(FriendlyByteBuf buf) {
        buf.writeUtf(type);
        buf.writeUtf(text != null ? text : "");
        buf.writeBoolean(boolValue);
        buf.writeInt(intValue);
    }

    public void handle(Supplier<NetworkEvent.Context> ctx) {
        ctx.get().enqueueWork(() -> {
            ServerPlayer player = ctx.get().getSender();
            if (player == null) return;

            ItemStack mainHand = player.getMainHandItem();
            if (!(mainHand.getItem() instanceof Kaia)) return;

            KaiaWrapper wrapper = new KaiaWrapper(mainHand);

            switch (type) {
                // --- Enchantments ---
                case KaiaConstantsNbt.kaiaEnchant -> handleEnchantment(wrapper, mainHand);
                // --- Potions ---
                case KaiaConstantsNbt.kaiaPotion -> handlePotion(player);
                // --- Lists ---
                case KaiaConstantsNbt.effectsBlockeds -> {
                    if (intValue == 0) wrapper.addInList(KaiaConstantsNbt.effectsBlockeds, text);
                    else wrapper.removeFromList(KaiaConstantsNbt.effectsBlockeds, text);
                }
                case KaiaConstantsNbt.playersDontKill -> {
                    if (intValue == 0) {
                        // Add: look up UUID by name — player must be online (port of 1.12.2 behaviour).
                        // Store as "UUID::name" so playerIsProtected(uuid) works via startsWith.
                        var target = player.getServer().getPlayerList().getPlayerByName(text);
                        if (target != null) {
                            String entry = target.getStringUUID() + KaiaConstantsNbt.PLAYER_SEPARATOR + text;
                            wrapper.addInList(KaiaConstantsNbt.playersDontKill, entry);
                        }
                    } else {
                        // Remove: text is the UUID; remove the "UUID::name" entry that starts with it.
                        wrapper.removeAllFromList(KaiaConstantsNbt.playersDontKill, text);
                    }
                }
                case KaiaConstantsNbt.entitiesCantKill -> {
                    if (intValue == 0) wrapper.addInList(KaiaConstantsNbt.entitiesCantKill, text);
                    else wrapper.removeFromList(KaiaConstantsNbt.entitiesCantKill, text);
                }
                case KaiaConstantsNbt.bannedGuis -> wrapper.banGui(text);
                // --- Block mode toggles (J/F keys) ---
                case KaiaConstantsNbt.kaiaBlockSpectator -> player.getCapability(
                        com.omnipotent.common.capability.ModCapabilities.BLOCK_MODE).ifPresent(m ->
                        m.setBlockNoEditMode(!m.getBlockNoEditMode()));
                case KaiaConstantsNbt.kaiaBlockCreative -> player.getCapability(
                        com.omnipotent.common.capability.ModCapabilities.BLOCK_MODE).ifPresent(m ->
                        m.setBlockCreativeMode(!m.getBlockCreativeMode()));
                // --- KaiaEntity summon / attack ---
                case "kaiasummonswords" -> com.omnipotent.util.KaiaUtil.summonKaiaEntities(player, 5);
                case "kaiaattackshow" -> com.omnipotent.util.KaiaUtil.kaiaAttackShow(
                        player, Integer.parseInt(text.isEmpty() ? "-1" : text), boolValue);
                case "getKaiaBetweenSaves" -> recoverKaiaFromSaves(player);
                case KaiaConstantsNbt.kaiaDimension -> handleDimensionTeleport(player);
                // --- Everything else (booleans, integers, strings) ---
                default -> handleGeneric(wrapper);
            }
        });
        ctx.get().setPacketHandled(true);
    }

    private void handleEnchantment(KaiaWrapper wrapper, ItemStack stack) {
        Enchantment ench = ForgeRegistries.ENCHANTMENTS.getValue(
                net.minecraft.resources.ResourceLocation.tryParse(text));
        if (ench == null) {
            LOG.warn("handleEnchantment: unknown enchantment '{}'", text);
            return;
        }

        Map<Enchantment, Integer> enchants = new HashMap<>(EnchantmentHelper.getEnchantments(stack));
        if (intValue <= 0) {
            enchants.remove(ench);
            LOG.info("handleEnchantment: removed {} (now {} enchants on Kaia)", text, enchants.size());
        } else {
            enchants.put(ench, Math.min(intValue, 32767)); // Short max for NBT
            LOG.info("handleEnchantment: set {} to level {} ({} enchants on Kaia)", text, intValue, enchants.size());
        }
        EnchantmentHelper.setEnchantments(enchants, stack);
    }

    private void handlePotion(ServerPlayer player) {
        MobEffect effect = ForgeRegistries.MOB_EFFECTS.getValue(
                net.minecraft.resources.ResourceLocation.tryParse(text));
        if (effect == null) return;

        // Apply/remove the effect on the player
        if (intValue == 0) {
            player.removeEffect(effect);
        } else {
            int level = Math.min(Math.max(intValue, 1), 255);
            player.addEffect(new MobEffectInstance(effect, Integer.MAX_VALUE / 15, level - 1, false, false));
        }

        // Persist as Compound NBT: key=effectId, value=level (as int)
        com.omnipotent.util.KaiaUtil.findKaiaInInventory(player).ifPresent(wrapper -> {
            var nbt = wrapper.getNbt();
            var potions = nbt.getCompound("potionData");
            if (intValue <= 0) {
                potions.remove(text);                        // removal
            } else {
                potions.putInt(text, intValue);              // set
            }
            nbt.put("potionData", potions);                  // write back
        });
    }

    private void handleGeneric(KaiaWrapper wrapper) {
        // Boolean
        for (NbtBooleanValues flag : NbtBooleanValues.values()) {
            if (type.equals(flag.getValue())) {
                wrapper.setBoolean(flag.getValue(), boolValue);
                return;
            }
        }

        // Integer
        for (NbtNumberValues num : NbtNumberValues.values()) {
            if (type.equals(num.getValue())) {
                int val = intValue;
                // Block area must be odd
                if (num == NbtNumberValues.blockBreakArea && val % 2 == 0) val--;
                // Color must be 0-3
                if (num == NbtNumberValues.optionOfColor && (val < 0 || val > 3)) val = 0;
                wrapper.setInteger(num.getValue(), val);
                return;
            }
        }

        // String
        for (NbtStringValues str : NbtStringValues.values()) {
            if (type.equals(str.getValue())) {
                wrapper.setString(str.getValue(), text);
                return;
            }
        }
    }

    /**
     * Parse "dimensionId|x,y,z" from text, find dimension by ResourceLocation, and teleport.
     * Uses the dimension ID string (not registry index) so order doesn't matter.
     */
    private void handleDimensionTeleport(ServerPlayer player) {
        try {
            // Format: "dimensionId|x,y,z"
            String[] topParts = text.split("\\|", 2);
            if (topParts.length < 2) return;
            String dimId = topParts[0];
            String[] coords = topParts[1].split(",");
            if (coords.length < 3) return;
            double x = Double.parseDouble(coords[0]);
            double y = Double.parseDouble(coords[1]);
            double z = Double.parseDouble(coords[2]);

            var loc = net.minecraft.resources.ResourceLocation.tryParse(dimId);
            if (loc == null) return;
            var key = net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.DIMENSION, loc);
            var targetLevel = player.getServer().getLevel(key);
            if (targetLevel != null) {
                player.getServer().execute(() ->
                        player.teleportTo(targetLevel, x, y, z, player.getYRot(), player.getXRot()));
            }
        } catch (NumberFormatException ignored) {}
    }

    /**
     * Search all world save files for lost Kaias belonging to this player and
     * restore the most recent one to their inventory.
     * Port of 1.12.2 functionManageKaiaBetweenSaves.
     */
    private static void recoverKaiaFromSaves(ServerPlayer player) {
        // Only run if player has no Kaia and no branded Kaias
        if (com.omnipotent.util.KaiaUtil.hasInInventoryKaia(player)) return;
        if (player.getCapability(com.omnipotent.common.capability.ModCapabilities.KAIA_BRAND)
                .map(cap -> !cap.peekKaias().isEmpty()).orElse(false)) return;

        try {
            var savesDir = player.getServer().getServerDirectory().toPath()
                    .resolve("..").resolve("saves").normalize();
            if (!java.nio.file.Files.exists(savesDir)) return;

            java.util.HashMap<Long, net.minecraft.world.item.ItemStack> kaias = new java.util.HashMap<>();
            var currentWorld = player.getServer().getWorldData().getLevelName();

            java.nio.file.Files.list(savesDir)
                    .filter(java.nio.file.Files::isDirectory)
                    .filter(d -> !d.getFileName().toString().equals(currentWorld))
                    .forEach(worldDir -> {
                        var playerDataDir = worldDir.resolve("playerdata");
                        if (!java.nio.file.Files.exists(playerDataDir)) return;
                        var playerFile = playerDataDir.resolve(player.getStringUUID() + ".dat");
                        if (!java.nio.file.Files.exists(playerFile)) return;
                        try {
                            var nbt = net.minecraft.nbt.NbtIo.readCompressed(
                                    java.nio.file.Files.newInputStream(playerFile));
                            var opt = findKaiaInPlayerNbt(nbt);
                            if (opt.isPresent()) {
                                kaias.put(playerFile.toFile().lastModified(), opt.get());
                                removeKaiaFromNbt(nbt);
                                net.minecraft.nbt.NbtIo.writeCompressed(nbt,
                                        java.nio.file.Files.newOutputStream(playerFile));
                            }
                        } catch (java.io.IOException ignored) {}
                    });

            if (!kaias.isEmpty()) {
                var kaia = kaias.get(java.util.Collections.max(kaias.keySet()));
                player.getInventory().add(kaia);
            }
        } catch (Exception ignored) {}
    }

    private static java.util.Optional<net.minecraft.world.item.ItemStack> findKaiaInPlayerNbt(
            net.minecraft.nbt.CompoundTag nbt) {
        var inv = nbt.getList("Inventory", 10);
        for (int i = 0; i < inv.size(); i++) {
            var slot = inv.getCompound(i);
            if ("omnipotent:kaia".equals(slot.getString("id"))) {
                var stack = net.minecraft.world.item.ItemStack.of(slot);
                inv.remove(i);
                return java.util.Optional.of(stack);
            }
        }
        return java.util.Optional.empty();
    }

    private static void removeKaiaFromNbt(net.minecraft.nbt.CompoundTag nbt) {
        var inv = nbt.getList("Inventory", 10);
        inv.removeIf(tag -> tag instanceof net.minecraft.nbt.CompoundTag ct
                && "omnipotent:kaia".equals(ct.getString("id")));
    }
}
