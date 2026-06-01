package com.omnipotent.common.entity;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * KaiaEntity — companion entity that orbits the owner player.
 *
 * Ported from 1.12.2. Key behaviors to migrate:
 * - Orbital movement around owner
 * - Attack modes against targeted entities
 * - Follows owner across dimensions (PlayerSyncPacket)
 * - Stores owner UUID as DataParameter
 * - Limited-live mode and attack-mode toggles
 */
public class KaiaEntity extends Entity {

    private static final EntityDataAccessor<Optional<UUID>> PLAYER_OWNER =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.OPTIONAL_UUID);

    private static final EntityDataAccessor<Boolean> ATTACK_MODE =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Boolean> LIMITED_LIVE =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.BOOLEAN);

    private static final EntityDataAccessor<Integer> ATTACK_TARGET =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.INT);

    private long time;
    private double permSpeed;
    private long lastTime;

    public KaiaEntity(EntityType<? extends KaiaEntity> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData() {
        this.entityData.define(PLAYER_OWNER, Optional.empty());
        this.entityData.define(ATTACK_MODE, false);
        this.entityData.define(LIMITED_LIVE, false);
        this.entityData.define(ATTACK_TARGET, -121212);
    }

    // === Owner management ===

    public void setOwnerId(UUID uuid) {
        this.entityData.set(PLAYER_OWNER, Optional.of(uuid));
    }

    @Nullable
    public UUID getOwnerId() {
        return this.entityData.get(PLAYER_OWNER).orElse(null);
    }

    // === Attack mode ===

    public void setAttackMode(boolean mode) {
        this.entityData.set(ATTACK_MODE, mode);
    }

    public boolean isAttackMode() {
        return this.entityData.get(ATTACK_MODE);
    }

    // === Limited live ===

    public void setLimitedLive(boolean limited) {
        this.entityData.set(LIMITED_LIVE, limited);
    }

    public boolean hasLimitedLive() {
        return this.entityData.get(LIMITED_LIVE);
    }

    // === Attack target ===

    public void setAttackTarget(int targetId) {
        this.entityData.set(ATTACK_TARGET, targetId);
    }

    public int getAttackTargetId() {
        return this.entityData.get(ATTACK_TARGET);
    }

    // === NBT ===

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) {
            this.setOwnerId(tag.getUUID("Owner"));
        }
        this.setAttackMode(tag.getBoolean("AttackMode"));
        this.setLimitedLive(tag.getBoolean("LimitedLive"));
        this.setAttackTarget(tag.getInt("AttackTarget"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (getOwnerId() != null) {
            tag.putUUID("Owner", getOwnerId());
        }
        tag.putBoolean("AttackMode", isAttackMode());
        tag.putBoolean("LimitedLive", hasLimitedLive());
        tag.putInt("AttackTarget", getAttackTargetId());
    }

    // === Tick ===

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;

        time = time == Long.MAX_VALUE ? 0 : ++time;

        // TODO: Port orbital movement and attack logic from 1.12.2
    }
}
