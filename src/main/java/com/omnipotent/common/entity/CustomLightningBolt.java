package com.omnipotent.common.entity;

import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.Level;

/**
 * Custom cosmetic lightning bolt used for summonLightBoltsInKill.
 * Visual-only (no damage, no fire) with a rainbow-coloured renderer.
 * Port of 1.12.2 CustomLightningBolt.
 *
 * solidRender — true: uniform solid quads (default); false: fade-to-transparent glow (1.12.2 style).
 * Set by the spawner (KaiaUtil) based on the Kaia's lightningBoltSolid NBT flag.
 */
public class CustomLightningBolt extends LightningBolt {

    private static final EntityDataAccessor<Boolean> SOLID_RENDER =
            SynchedEntityData.defineId(CustomLightningBolt.class, EntityDataSerializers.BOOLEAN);

    public CustomLightningBolt(EntityType<? extends LightningBolt> type, Level level) {
        super(type, level);
        this.setVisualOnly(true);
    }

    @Override
    protected void defineSynchedData() {
        super.defineSynchedData();
        this.entityData.define(SOLID_RENDER, true);
    }

    public boolean isSolidRender() { return this.entityData.get(SOLID_RENDER); }
    public void setSolidRender(boolean solid) { this.entityData.set(SOLID_RENDER, solid); }
}
