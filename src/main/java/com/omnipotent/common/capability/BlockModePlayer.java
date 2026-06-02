package com.omnipotent.common.capability;

import net.minecraft.nbt.CompoundTag;

public class BlockModePlayer implements IBlockMode, net.minecraftforge.common.util.INBTSerializable<CompoundTag> {

    private boolean blockCreativeMode;
    private boolean blockNoEditMode;

    @Override public void setBlockCreativeMode(boolean v) { blockCreativeMode = v; }
    @Override public void setBlockNoEditMode(boolean v)   { blockNoEditMode   = v; }
    @Override public boolean getBlockCreativeMode()       { return blockCreativeMode; }
    @Override public boolean getBlockNoEditMode()         { return blockNoEditMode;   }

    public CompoundTag serializeNBT() {
        CompoundTag tag = new CompoundTag();
        tag.putBoolean("blockCreative", blockCreativeMode);
        tag.putBoolean("blockNoEdit", blockNoEditMode);
        return tag;
    }

    public void deserializeNBT(CompoundTag tag) {
        blockCreativeMode = tag.getBoolean("blockCreative");
        blockNoEditMode   = tag.getBoolean("blockNoEdit");
    }
}
