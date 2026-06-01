package com.omnipotent.common.capability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class UnbanEntities implements IUnbanEntities {

    private final List<String> unbanned = new ArrayList<>();

    @Override
    public void unban(String key) {
        if (!unbanned.contains(key)) unbanned.add(key);
    }

    @Override
    public void ban(String key) {
        unbanned.remove(key);
    }

    @Override
    public List<String> unbannedEntityKeys() {
        return Collections.unmodifiableList(unbanned);
    }
}
