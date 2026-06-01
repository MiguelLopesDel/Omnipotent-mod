package com.omnipotent.constant;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * All integer NBT keys for the Kaia item, ported from 1.12.2.
 */
public enum NbtNumberValues {

    blockBreakArea("areaBloco", "function.description.areaBloco"),
    rangeAttack("rangeAttack", "function.description.rangeAttack"),
    maxCountSlot("maxcountslot", "function.description.maxcountslot"),
    blockReachDistance("blockReachDistance", "function.description.blockReachDistance"),
    rangeAutoKill("rangeautokill", ""),
    chargeEnergyInBlocksAround("chargeEnergyInBlocksAround", "function.description.chargeEnergyInBlocksAround"),
    chargeManaInBlocksAround("chargeManaInBlocksAround", "function.description.chargeManaInBlocksAround"),
    optionOfColor("optionOfColor", "function.description.optionOfColor"),
    teleportAllItemsToBackpack("teleportAllItemsToBackpack", "function.description.teleportAllItemsToBackpack"),
    playerDontKillInDirectAttackCount("playerdontkillindirectAttack", "");

    private final String value;
    private final String description;

    NbtNumberValues(String value, String description) {
        this.value = value;
        this.description = description;
    }

    public String getValue() { return value; }
    public String getDescription() { return description; }

    public static final List<String> valuesNbt = Arrays.stream(values())
            .map(NbtNumberValues::getValue)
            .collect(Collectors.toList());
}
