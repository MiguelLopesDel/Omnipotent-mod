package com.omnipotent.common.capability.kaiacap;

import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * Player capability that tracks Kaia items "branded" to this player.
 * Used to recover Kaias placed in containers if the container is destroyed,
 * and to locate the player's Kaia when it has been separated from their inventory.
 */
public interface IKaiaBrand {
    /** Register (or update) a list of Kaia stacks as belonging to this player. */
    void brandKaias(List<ItemStack> kaias);

    /** Return and clear the full list (used when returning Kaias to the player). */
    List<ItemStack> popAllKaias();

    /** Read-only view of the branded list. */
    List<ItemStack> peekKaias();

    /** Track a summoned KaiaEntity UUID. */
    void addSummonedUUID(String uuid);

    List<String> getSummonedUUIDs();
}
