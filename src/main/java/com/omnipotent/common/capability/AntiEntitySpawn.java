package com.omnipotent.common.capability;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraftforge.common.util.INBTSerializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class AntiEntitySpawn implements IAntiEntitySpawn, INBTSerializable<CompoundTag> {

    private final List<String> denied = new ArrayList<>();

    @Override public void denySpawn(String key)  { if (!denied.contains(key)) denied.add(key); }
    @Override public void allowSpawn(String key) { denied.remove(key); }
    @Override public List<String> deniedEntityKeys() { return Collections.unmodifiableList(denied); }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        denied.forEach(k -> list.add(StringTag.valueOf(k)));
        tag.put("denied", list);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        denied.clear();
        ListTag list = tag.getList("denied", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) denied.add(list.getString(i));
    }
}
