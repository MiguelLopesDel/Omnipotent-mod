package com.omnipotent.common.capability;

import java.util.List;

/** Per-world list of entity types that are not allowed to spawn. */
public interface IAntiEntitySpawn {
    void denySpawn(String entityTypeKey);
    void allowSpawn(String entityTypeKey);
    List<String> deniedEntityKeys();
}
