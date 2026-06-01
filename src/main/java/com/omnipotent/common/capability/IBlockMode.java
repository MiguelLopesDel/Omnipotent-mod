package com.omnipotent.common.capability;

/** Per-player block-interaction mode flags. */
public interface IBlockMode {
    void setBlockNoEditMode(boolean block);
    void setBlockCreativeMode(boolean block);
    boolean getBlockNoEditMode();
    boolean getBlockCreativeMode();
}
