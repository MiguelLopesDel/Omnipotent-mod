package com.omnipotent.common.capability;

import java.util.List;

/**
 * Per-world spawn control — merges the former IAntiEntitySpawn and IUnbanEntities
 * into a single capability attached to server-side Level instances.
 *
 * Deny list:    entity types that cannot spawn (managed by Kaia's banEntitiesAttacked
 *               or via /omni blockEntity).
 * Protect list: entity types exempt from being banned by Kaia holders, even if a
 *               player tries — admin-only via /omni protectEntity.
 */
public interface ISpawnControl {

    // ---- deny list ----
    void deny(String entityTypeKey);
    void allow(String entityTypeKey);
    List<String> deniedEntityKeys();

    // ---- protect list (admin — cannot be modified by Kaia holders) ----
    void protect(String entityTypeKey);
    void unprotect(String entityTypeKey);
    List<String> protectedEntityKeys();

    // ---- combined check ----
    default boolean shouldDenySpawn(String entityTypeKey) {
        return deniedEntityKeys().contains(entityTypeKey)
                && !protectedEntityKeys().contains(entityTypeKey);
    }
}
