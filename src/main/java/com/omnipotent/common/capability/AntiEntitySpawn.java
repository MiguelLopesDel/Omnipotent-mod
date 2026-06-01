package com.omnipotent.common.capability;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AntiEntitySpawn implements IAntiEntitySpawn {

    private final List<String> denied = new ArrayList<>();

    @Override
    public void denySpawn(String key) {
        if (!denied.contains(key)) denied.add(key);
    }

    @Override
    public void allowSpawn(String key) {
        denied.remove(key);
    }

    @Override
    public List<String> deniedEntityKeys() {
        return Collections.unmodifiableList(denied);
    }
}
