package com.omnipotent.util;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.constant.NbtBooleanValues;
import com.omnipotent.constant.NbtNumberValues;
import com.omnipotent.constant.NbtStringValues;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.Item;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.server.ServerLifecycleHooks;

import java.util.*;

import static com.omnipotent.util.KaiaConstantsNbt.*;

/**
 * Wrapper around the Kaia ItemStack that provides typed access to all NBT data.
 * Ported from 1.12.2 — replaces direct CompoundTag manipulation in Kaia.java.
 */
public final class KaiaWrapper {

    private final ItemStack kaia;
    private final CompoundTag nbt;

    // --- Factory ---

    public static Optional<KaiaWrapper> wrapIfKaia(ItemStack stack) {
        return stack.getItem() instanceof Kaia ? Optional.of(new KaiaWrapper(stack)) : Optional.empty();
    }

    public KaiaWrapper(ItemStack stack) {
        if (!(stack.getItem() instanceof Kaia))
            throw new IllegalArgumentException("ItemStack is not a Kaia");
        this.kaia = stack;
        if (!stack.hasTag()) stack.setTag(new CompoundTag());
        this.nbt = stack.getOrCreateTag();
        fixOwnerIfNecessary();
    }

    private void fixOwnerIfNecessary() {
        try {
            if (nbt.contains(ownerID))
                UUID.fromString(nbt.getString(ownerID));
        } catch (IllegalArgumentException e) {
            nbt.remove(ownerID);
            nbt.remove(ownerName);
        }
    }

    // --- Owner ---

    public boolean hasOwner() {
        return getOwnerUUID().isPresent() && getOwnerName().isPresent();
    }

    public boolean isOwner(Player player) {
        if (!hasOwner()) return true;
        return nbt.getString(ownerName).equals(profileName(player))
                && nbt.getString(ownerID).equals(player.getUUID().toString());
    }

    public void createOwnerIfNecessary(Entity entity) {
        if (!nbt.contains(ownerName))
            nbt.putString(ownerName, profileName(entity));
        if (!nbt.contains(ownerID))
            nbt.putString(ownerID, entity.getUUID().toString());
    }

    /**
     * Returns the stable game-profile username rather than the display name.
     * Entity.getName() returns the custom name when one is set (e.g. activeCustomPlayerName),
     * which breaks owner checks.  GameProfile.getName() is always the real account name.
     */
    private static String profileName(Entity entity) {
        if (entity instanceof net.minecraft.server.level.ServerPlayer sp)
            return sp.getGameProfile().getName();
        if (entity instanceof net.minecraft.world.entity.player.Player p)
            return p.getGameProfile().getName();
        return entity.getName().getString();
    }

    public Optional<UUID> getOwnerUUID() {
        try {
            String raw = nbt.getString(ownerID);
            return raw.isEmpty() ? Optional.empty() : Optional.of(UUID.fromString(raw));
        } catch (IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    public Optional<String> getOwnerName() {
        String name = nbt.getString(ownerName);
        return name.isEmpty() ? Optional.empty() : Optional.of(name);
    }

    public Optional<Player> getOwner() {
        return getOwnerUUID().flatMap(uuid -> {
            MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
            if (server == null) return Optional.empty();
            Player player = server.getPlayerList().getPlayer(uuid);
            if (player == null) return Optional.empty();
            // Compare against the game-profile name, not getName() which may return
            // the custom display name set by activeCustomPlayerName.
            return getOwnerName()
                    .filter(name -> name.equals(profileName(player)))
                    .map(name -> player);
        });
    }

    // --- Boolean flags ---

    public boolean getBoolean(NbtBooleanValues bool) {
        return nbt.getBoolean(bool.getValue());
    }

    public void setBoolean(NbtBooleanValues bool, boolean value) {
        nbt.putBoolean(bool.getValue(), value);
    }

    public void setBoolean(String key, boolean value) {
        nbt.putBoolean(key, value);
    }

    // --- Integer values ---

    public int getInteger(NbtNumberValues number) {
        return nbt.getInt(number.getValue());
    }

    public void setInteger(NbtNumberValues number, int value) {
        nbt.putInt(number.getValue(), value);
    }

    public void setInteger(String key, int value) {
        nbt.putInt(key, value);
    }

    // --- String values ---

    public String getString(NbtStringValues key) {
        return nbt.getString(key.getValue());
    }

    public void setString(String key, String value) {
        nbt.putString(key, value);
    }

    // --- Enchantments ---

    public Map<Enchantment, Integer> getEnchantments() {
        return EnchantmentHelper.getEnchantments(kaia);
    }

    public void setEnchantments(Map<Enchantment, Integer> enchantments) {
        EnchantmentHelper.setEnchantments(enchantments, kaia);
    }

    public int getEnchantmentLevel(Enchantment enchantment) {
        return EnchantmentHelper.getItemEnchantmentLevel(enchantment, kaia);
    }

    // --- String lists ---

    public List<String> getStringList(String key) {
        List<String> result = new ArrayList<>();
        ListTag list = nbt.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++)
            result.add(list.getString(i));
        return result;
    }

    public boolean listContainsElement(String key, String value) {
        ListTag list = nbt.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            if (list.getString(i).equals(value)) return true;
        }
        return false;
    }

    public void addInList(String key, String value) {
        if (!listContainsElement(key, value)) {
            ListTag list = nbt.getList(key, Tag.TAG_STRING);
            list.add(StringTag.valueOf(value));
            nbt.put(key, list);
        }
    }

    public void removeFromList(String key, String value) {
        ListTag list = nbt.getList(key, Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            if (list.getString(i).equals(value)) {
                list.remove(i);
                return;
            }
        }
    }

    /** Remove ALL entries whose value starts with the given prefix. */
    public void removeAllFromList(String key, String startsWith) {
        ListTag old = nbt.getList(key, Tag.TAG_STRING);
        ListTag fresh = new ListTag();
        for (int i = 0; i < old.size(); i++) {
            String s = old.getString(i);
            if (!s.startsWith(startsWith))
                fresh.add(old.get(i).copy());
        }
        nbt.put(key, fresh);
    }

    /** Replace an entire string list with the given entries (atomically). */
    public void setStringList(String key, java.util.List<String> values) {
        ListTag list = new ListTag();
        for (String v : values) list.add(StringTag.valueOf(v));
        nbt.put(key, list);
    }

    // --- Player protect list ---

    public List<String> playersNotToKill() {
        return getStringList(playersDontKill);
    }

    public boolean playerIsProtected(String uuid) {
        for (String entry : getStringList(playersDontKill)) {
            if (entry.startsWith(uuid)) return true;
        }
        return false;
    }

    // --- GUI ban ---

    public void banGui(String guiClass) {
        addInList(bannedGuis, guiClass);
    }

    public boolean guiIsBanned(String guiClass) {
        return listContainsElement(bannedGuis, guiClass);
    }

    // --- Item ban ---

    public void banItem(Item item) {
        var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
        if (key == null) return;
        String id = key.toString();
        if (id.startsWith("minecraft:") || id.startsWith("omnipotent:")) return;
        addInList(bannedItems, id);
    }

    public boolean itemIsBanned(Item item) {
        var key = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(item);
        if (key == null) return false;
        return listContainsElement(bannedItems, key.toString());
    }

    // --- Backpack item addition ---

    /**
     * Port of 1.12.2 addItemsInFirstEmptyPage: compact the drop list then place all
     * items into the first completely-empty page. Used by Ctrl+H (MoveAndBanItemsPacket)
     * to keep swept inventory organized on a dedicated page.
     * Falls back to addItems (merge-first) if no empty page exists.
     */
    public void addItemsToFirstEmptyPage(List<ItemStack> drops) {
        if (drops.isEmpty()) return;
        KaiaUtil.compactDrops(drops);
        if (drops.isEmpty()) return;

        com.omnipotent.common.backpack.InventoryKaia inv =
                new com.omnipotent.common.backpack.InventoryKaia(kaia, true);
        inv.loadFromNBT();

        boolean placed = false;
        for (int p = 0; p < inv.getMaxPage(); p++) {
            net.minecraft.core.NonNullList<ItemStack> page = inv.getPage(p);
            boolean pageEmpty = true;
            for (ItemStack s : page) { if (!s.isEmpty()) { pageEmpty = false; break; } }
            if (!pageEmpty) continue;

            for (ItemStack drop : drops) {
                if (drop.isEmpty()) continue;
                for (int s = 0; s < page.size(); s++) {
                    if (page.get(s).isEmpty()) {
                        page.set(s, drop.copy());
                        break;
                    }
                }
            }
            placed = true;
            break;
        }

        if (!placed) inv.addItems(drops); // fallback: all pages occupied
        inv.setChanged();
        inv.saveToNBT();
    }

    /**
     * Add a list of items into the Kaia backpack (InventoryKaia), merging into
     * existing stacks where possible. Saves NBT afterward.
     * Pass the open KaiaContainerMenu if the GUI is currently open so that the
     * live in-memory inventory is used (avoids stale-page issues).
     */
    public void addItemsToBackpack(List<net.minecraft.world.item.ItemStack> drops,
                                   net.minecraft.world.inventory.AbstractContainerMenu openMenu) {
        if (drops.isEmpty()) return;
        // If the Kaia container GUI is open, add through the live in-memory inventory
        if (openMenu instanceof com.omnipotent.common.container.KaiaContainerMenu kaiaMenu) {
            kaiaMenu.addItemsExtern(drops);
        } else {
            com.omnipotent.common.backpack.InventoryKaia inv =
                    new com.omnipotent.common.backpack.InventoryKaia(kaia, true);
            inv.loadFromNBT();
            inv.addItems(drops);
            inv.saveToNBT();
        }
    }

    // --- Identity ---

    public UUID getIdentify() {
        if (!nbt.hasUUID("identify")) {
            UUID id = UUID.randomUUID();
            nbt.putUUID("identify", id);
            return id;
        }
        return nbt.getUUID("identify");
    }

    // --- Direct access ---

    public ItemStack getStack() { return kaia; }
    public CompoundTag getNbt() { return nbt; }

    public boolean isSameItem(ItemStack other) {
        return other == kaia;
    }
}
