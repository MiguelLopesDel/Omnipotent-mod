package com.omnipotent.client.render;

/** Shared state for the rainbow enchantment glint on Kaia. */
public final class KaiaGlintColor {
    public static volatile boolean active = false;
    public static volatile float[] color = new float[]{1f, 1f, 1f, 0.8f};

    private KaiaGlintColor() {}
}
