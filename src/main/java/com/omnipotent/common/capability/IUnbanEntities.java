package com.omnipotent.common.capability;

import java.util.List;

/** Per-world list of entity types exempt from the anti-spawn ban list. */
public interface IUnbanEntities {
    void unban(String entityTypeKey);
    void ban(String entityTypeKey);
    List<String> unbannedEntityKeys();
}
