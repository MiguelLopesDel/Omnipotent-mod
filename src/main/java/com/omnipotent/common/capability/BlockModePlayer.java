package com.omnipotent.common.capability;

public class BlockModePlayer implements IBlockMode {

    private boolean blockCreativeMode;
    private boolean blockNoEditMode;

    @Override public void setBlockCreativeMode(boolean v) { blockCreativeMode = v; }
    @Override public void setBlockNoEditMode(boolean v)   { blockNoEditMode   = v; }
    @Override public boolean getBlockCreativeMode()       { return blockCreativeMode; }
    @Override public boolean getBlockNoEditMode()         { return blockNoEditMode;   }
}
