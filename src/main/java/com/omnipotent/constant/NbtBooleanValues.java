package com.omnipotent.constant;

import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;

/**
 * All boolean NBT keys for the Kaia item, ported from 1.12.2.
 * Each entry also holds the translation key for its GUI description.
 */
public enum NbtBooleanValues {

    counterAttack("counterAttack", "function.description.counterAttack"),
    killAllEntities("killAllEntities", "function.description.killAllEntities"),
    killFriendEntities("killFriendEntities", "function.description.killFriendEntities"),
    attackYourWolf("attackYourWolf", "function.description.attackYourWolf"),
    interactLiquid("interactLiquid", "function.description.interactLiquid"),
    noBreakTileEntity("noBreakTileEntity", "function.description.noBreakTileEntity"),
    autoBackPackEntities("autobackpackentities", "function.description.autobackpackentities"),
    chargeEnergyItemsInInventory("chargeEnergyItemsInInventory", "function.description.chargeEnergyItemsInInventory"),
    summonLightBoltsInKill("summonlightboltsinkill", "function.description.summonlightboltsinkill"),
    autoBackPack("autobackpack", "function.description.autobackpack"),
    playersCantRespawn("playerscantresSpawn", "function.description.playersCantRespawn"),
    banEntitiesAttacked("banEntitiesAttacked", "function.description.banEntitiesAttacked"),
    autoKill("autoKill", "function.description.autoKill"),
    showInfo("showinfo", ""),
    chargeManaItemsInInventory("chargeManaItemsInInventory", "function.description.chargeManaItemsInInventory"),
    playersWhoShouldNotBeKilledInCounterAttack("playerdontkillcounter", ""),
    playerDontKillInDirectAttack("playerdontkillindirectAttack", ""),
    ignoreKeepInventory("ignoreKeepInventory", "function.description.ignoreKeepInventory"),
    activeCustomPlayerName("activeCustomPlayerName", "function.description.customPlayerName"),
    fastBreakBlocks("fastBreakBlocks", "function.description.fastBreakBlocks"),
    rgbEnchantmentGlitch("rgbEnchantmentGlitch", "function.description.rgbEnchantmentGlitch"),
    banEntityToSealedDimension("banEntityToSealedDimension", "function.description.banEntityToSealedDimension"),
    maximumObliteration("maximumObliteration", "function.description.maximumObliteration"),
    rescueBeforeDeath("rescueBeforeDeath", "function.description.rescueBeforeDeath"),
    excludeTileEntityDestruction("excludeTileEntityDestruction", "function.description.excludeTileEntityDestruction"),
    automaticSmelting("automaticSmelting", "function.description.automaticSmelting"),
    lightningBoltSolid("lightningBoltSolid", "function.description.lightningBoltSolid");

    private final String value;
    private final String description;

    NbtBooleanValues(String value, String description) {
        this.value = value;
        this.description = description;
    }

    public String getValue() { return value; }
    public String getDescription() { return description; }

    /** All NBT keys, used for bulk initialization. */
    public static final List<String> valuesNbt = Arrays.stream(values())
            .map(NbtBooleanValues::getValue)
            .collect(Collectors.toList());
}
