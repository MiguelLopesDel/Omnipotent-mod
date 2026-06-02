package com.omnipotent.common.capability;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraftforge.common.util.INBTSerializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class UnbanEntities implements IUnbanEntities, INBTSerializable<CompoundTag> {

    private final List<String> unbanned = new ArrayList<>();

    @Override public void unban(String key) { if (!unbanned.contains(key)) unbanned.add(key); }
    @Override public void ban(String key)   { unbanned.remove(key); }
    @Override public List<String> unbannedEntityKeys() { return Collections.unmodifiableList(unbanned); }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        ListTag list = new ListTag();
        unbanned.forEach(k -> list.add(StringTag.valueOf(k)));
        tag.put("unbanned", list);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        unbanned.clear();
        ListTag list = tag.getList("unbanned", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) unbanned.add(list.getString(i));
    }
}
