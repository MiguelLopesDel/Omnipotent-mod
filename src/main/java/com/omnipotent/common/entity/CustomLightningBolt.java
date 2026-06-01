package com.omnipotent.common.entity;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;

/**
 * Custom cosmetic lightning bolt used for summonLightBoltsInKill.
 * Visual-only (no damage, no fire) with a rainbow-coloured renderer.
 * Port of 1.12.2 CustomLightningBolt.
 */
public class CustomLightningBolt extends LightningBolt {

    public CustomLightningBolt(EntityType<? extends LightningBolt> type, Level level) {
        super(type, level);
        this.setVisualOnly(true); // cosmetic — no damage, no fire
    }
}
