package com.omnipotent.constant;

/**
 * String NBT keys for the Kaia item, ported from 1.12.2.
 */
public enum NbtStringValues {
    customPlayerName("customPlayerName");

    private final String value;

    NbtStringValues(String value) { this.value = value; }

    public String getValue() { return value; }
}
