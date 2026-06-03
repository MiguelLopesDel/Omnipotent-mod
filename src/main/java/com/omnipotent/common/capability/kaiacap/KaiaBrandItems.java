package com.omnipotent.common.capability.kaiacap;

import com.omnipotent.common.item.Kaia;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.ItemStack;

import java.util.*;

public class KaiaBrandItems implements IKaiaBrand, net.minecraftforge.common.util.INBTSerializable<CompoundTag> {

    private final List<ItemStack> kaias        = new ArrayList<>();
    private final List<String>    summonedUUIDs = new ArrayList<>();

    @Override
    public void brandKaias(List<ItemStack> incoming) {
        Set<UUID> ids = new HashSet<>();
        for (ItemStack s : incoming) ids.add(new KaiaWrapper(s).getIdentify());
        kaias.removeIf(s -> ids.contains(new KaiaWrapper(s).getIdentify()));
        kaias.addAll(incoming);
    }

    @Override
    public List<ItemStack> popAllKaias() {
        List<ItemStack> out = new ArrayList<>(kaias);
        kaias.clear();
        return out;
    }

    @Override
    public List<ItemStack> peekKaias() {
        return Collections.unmodifiableList(kaias);
    }

    @Override
    public void addSummonedUUID(String uuid) { summonedUUIDs.add(uuid); }

    @Override
    public List<String> getSummonedUUIDs() { return summonedUUIDs; }

    // ---- NBT serialization (used by the capability provider) ----

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        ListTag kaiaList = new ListTag();
        for (ItemStack s : kaias) kaiaList.add(s.serializeNBT());
        tag.put("kaias", kaiaList);

        ListTag uuids = new ListTag();
        for (String u : summonedUUIDs) uuids.add(StringTag.valueOf(u));
        tag.put("summoned", uuids);
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        kaias.clear();
        summonedUUIDs.clear();
        ListTag kaiaList = tag.getList("kaias", Tag.TAG_COMPOUND);
        for (int i = 0; i < kaiaList.size(); i++) {
            ItemStack s = ItemStack.of(kaiaList.getCompound(i));
            if (s.getItem() instanceof Kaia) kaias.add(s);
        }
        ListTag uuids = tag.getList("summoned", Tag.TAG_STRING);
        for (int i = 0; i < uuids.size(); i++)
            summonedUUIDs.add(uuids.getString(i));
    }
}
