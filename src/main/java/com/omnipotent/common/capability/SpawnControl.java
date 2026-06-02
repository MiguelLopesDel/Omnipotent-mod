package com.omnipotent.common.capability;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraftforge.common.util.INBTSerializable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class SpawnControl implements ISpawnControl, INBTSerializable<CompoundTag> {

    private final List<String> denied    = new ArrayList<>();
    private final List<String> protected_ = new ArrayList<>();

    @Override public void deny(String key)      { if (!denied.contains(key))     denied.add(key); }
    @Override public void allow(String key)     { denied.remove(key); }
    @Override public List<String> deniedEntityKeys()    { return Collections.unmodifiableList(denied); }

    @Override public void protect(String key)   { if (!protected_.contains(key)) protected_.add(key); }
    @Override public void unprotect(String key) { protected_.remove(key); }
    @Override public List<String> protectedEntityKeys() { return Collections.unmodifiableList(protected_); }

    @Override
    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        ListTag deniedList = new ListTag();
        denied.forEach(k -> deniedList.add(StringTag.valueOf(k)));
        tag.put("denied", deniedList);
        ListTag protectedList = new ListTag();
        protected_.forEach(k -> protectedList.add(StringTag.valueOf(k)));
        tag.put("protected", protectedList);
        return tag;
    }

    @Override
    public void deserializeNBT(CompoundTag tag) {
        denied.clear();
        ListTag dl = tag.getList("denied", Tag.TAG_STRING);
        for (int i = 0; i < dl.size(); i++) denied.add(dl.getString(i));
        protected_.clear();
        ListTag pl = tag.getList("protected", Tag.TAG_STRING);
        for (int i = 0; i < pl.size(); i++) protected_.add(pl.getString(i));
    }
}
