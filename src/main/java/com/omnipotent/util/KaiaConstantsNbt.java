package com.omnipotent.util;

/**
 * NBT key constants for Kaia, ported from 1.12.2.
 */
public class KaiaConstantsNbt {

    // Owner
    public static final String ownerName = "ownerName";
    public static final String ownerID = "ownerID";

    // Separator for "UUID::name" entries in playersDontKill list (port of 1.12.2 NbtListUtil.divisionUUIDAndName)
    public static final String PLAYER_SEPARATOR = "::";

    // Lists
    public static final String playersDontKill = "playersdontkill";
    public static final String entitiesCantKill = "entitiescantkill";
    public static final String effectsBlockeds = "effectsBlocked";
    public static final String bannedGuis = "bannedGuis";
    public static final String bannedItems = "bannedItems";

    // Arrays
    public static final String listOfCoordenatesKaia = "listOfCoordenatesKaia";

    // Misc
    public static final String kaiaEnchant = "enchantKaia";
    public static final String kaiaBlockSpectator = "kaiablockspectator";
    public static final String kaiaBlockCreative = "kaiablockcreative";
    public static final String kaiaDimension = "enchantdimension";
    public static final String kaiaPotion = "enchantPotion";
}
