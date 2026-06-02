package com.omnipotent.common.entity;

import com.omnipotent.util.KaiaUtil;
import com.omnipotent.util.KaiaWrapper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.Optional;
import java.util.UUID;

/**
 * KaiaEntity — companion entity that orbits the owner player.
 *
 * Modes:
 *   - Normal:       orbits the owner at a fixed radius; does not attack
 *   - Attack mode:  flies toward attack target and deals absolute damage on collision
 *   - Limited live: same as attack mode but despawns after hitting the target
 */
public class KaiaEntity extends Entity {

    private static final EntityDataAccessor<Optional<UUID>> PLAYER_OWNER =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.OPTIONAL_UUID);
    private static final EntityDataAccessor<Boolean>  ATTACK_MODE  =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean>  LIMITED_LIVE =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer>  ATTACK_TARGET =
            SynchedEntityData.defineId(KaiaEntity.class, EntityDataSerializers.INT);

    /** Index controls angular offset so multiple Kaias don't overlap. */
    private int index;
    private long time;
    private double permSpeed;
    private long lastTime;

    // Orbital parameters matching original
    private static final double ORBIT_RADIUS  = 1.5;
    private static final double ORBIT_PERIOD  = 40.0;

    public KaiaEntity(EntityType<? extends KaiaEntity> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    // ---- Data ----

    @Override
    protected void defineSynchedData() {
        this.entityData.define(PLAYER_OWNER,   Optional.empty());
        this.entityData.define(ATTACK_MODE,    false);
        this.entityData.define(LIMITED_LIVE,   false);
        this.entityData.define(ATTACK_TARGET,  -121212);
    }

    public void setOwnerId(UUID uuid)     { entityData.set(PLAYER_OWNER, Optional.of(uuid)); }
    @Nullable public UUID getOwnerId()    { return entityData.get(PLAYER_OWNER).orElse(null); }

    public void setAttackMode(boolean v)  { entityData.set(ATTACK_MODE, v); }
    public boolean isAttackMode()         { return entityData.get(ATTACK_MODE); }

    public void setLimitedLive(boolean v) { entityData.set(LIMITED_LIVE, v); }
    public boolean hasLimitedLive()       { return entityData.get(LIMITED_LIVE); }

    public void setAttackTargetId(int id) { entityData.set(ATTACK_TARGET, id); }
    public int  getAttackTargetId()       { return entityData.get(ATTACK_TARGET); }

    // ---- Tick ----

    @Override
    public void tick() {
        super.tick();
        if (this.level().isClientSide) return;
        time = time == Long.MAX_VALUE ? 0 : ++time;

        Player owner = getOwnerPlayer();
        if (owner == null) { discard(); return; }

        LivingEntity target = getAttackTarget();
        if (target != null && target.isAlive()) {
            if (!hasLimitedLive() || time >= 140)
                moveToTarget(target, owner);
        } else {
            orbitalMove(owner);
            this.setPos(this.getX(), owner.getY() + 0.5, this.getZ());
            setAttackMode(false);
            setAttackTargetId(-121212);
            if (hasLimitedLive()) discard();
        }
    }

    /** Orbit around the owner player using a parametric circle. */
    private void orbitalMove(Player owner) {
        double portion     = (time % ORBIT_PERIOD) / ORBIT_PERIOD;
        double angleOffset = (2 * Math.PI / 5) * index;
        double angle       = portion * 2 * Math.PI + angleOffset;

        double targetX = owner.getX() + ORBIT_RADIUS * Math.cos(angle);
        double targetZ = owner.getZ() + ORBIT_RADIUS * Math.sin(angle);

        double dx = targetX - this.getX();
        double dz = targetZ - this.getZ();
        double dist = Math.sqrt(dx * dx + dz * dz);

        double baseSpeed = 0.3;
        double speed = dist > 2.0 ? baseSpeed * (dist / 2.0) : baseSpeed;

        double mx = dx * speed;
        double mz = dz * speed;
        this.setPos(this.getX() + mx, this.getY(), this.getZ() + mz);

        double yawDeg  = Math.toDegrees(Math.atan2(mz, mx));
        float yawDiff  = (float)((yawDeg - this.getYRot() + 180) % 360 - 180);
        this.setYRot(this.getYRot() + yawDiff * 0.3f);
    }

    /** Fly toward the attack target and deal absolute damage on collision. */
    private void moveToTarget(LivingEntity target, Player owner) {
        double dx = target.getX() - this.getX();
        double dy = (target.getY() + target.getEyeHeight() / 2.0) - this.getY();
        double dz = target.getZ() - this.getZ();
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        double speed = calcSpeed(dist);

        if (dist > 0.001)
            this.setPos(this.getX() + (dx / dist) * speed,
                        this.getY() + (dy / dist) * speed,
                        this.getZ() + (dz / dist) * speed);

        if (isColliding(target, dist)) {
            // Port of 1.12.2: unconditional absolute kill — bypasses killChoice conditions.
            // Uses absoluteAttackEntityFrom + onAbsoluteDeath directly, same as original.
            var dmgSource = com.omnipotent.common.damage.AbsoluteOfCreatorDamage.of(owner);
            var iLiving = (com.omnipotent.acessor.IEntityLivingBase) target;
            iLiving.absoluteAttackEntityFrom(dmgSource, Float.MAX_VALUE);
            iLiving.onAbsoluteDeath(dmgSource);
            if (hasLimitedLive()) discard();
        }
    }

    private double calcSpeed(double distance) {
        if (!hasLimitedLive()) return 3.0;
        double speed = Math.max(distance / 300.0, 0.5);
        if (time >= 500) {
            lastTime = Math.max(600 - time, 1);
            speed = distance / lastTime;
            permSpeed = Math.max(speed, permSpeed);
        }
        return permSpeed != 0 ? permSpeed : speed;
    }

    private boolean isColliding(LivingEntity target, double dist) {
        AABB targetBox = target.getBoundingBox();
        AABB selfBox   = this.getBoundingBox();
        return selfBox.intersects(targetBox) || dist < 0.1;
    }

    // ---- Owner lookup ----

    @Nullable
    public Player getOwnerPlayer() {
        UUID id = getOwnerId();
        if (id == null) return null;
        if (this.level() instanceof ServerLevel sl)
            return sl.getPlayerByUUID(id);
        return null;
    }

    @Nullable
    public LivingEntity getAttackTarget() {
        int id = getAttackTargetId();
        if (id == -121212) return null;
        Entity e = this.level().getEntity(id);
        return e instanceof LivingEntity le ? le : null;
    }

    // ---- Misc overrides ----

    @Override
    public boolean isPickable() { return false; }

    @Override
    public boolean isPushable() { return false; }

    @Override
    public void remove(RemovalReason reason) {
        // When discarded, remove from owner's summoned list
        Player owner = getOwnerPlayer();
        if (owner != null) {
            owner.getCapability(com.omnipotent.common.capability.ModCapabilities.KAIA_BRAND)
                    .ifPresent(cap -> cap.getSummonedUUIDs()
                            .remove(this.getStringUUID()));
        }
        super.remove(reason);
    }

    // ---- NBT ----

    @Override
    protected void readAdditionalSaveData(CompoundTag tag) {
        if (tag.hasUUID("Owner")) setOwnerId(tag.getUUID("Owner"));
        index = tag.getInt("Index");
        setAttackMode(tag.getBoolean("AttackMode"));
        setLimitedLive(tag.getBoolean("LimitedLive"));
        setAttackTargetId(tag.getInt("AttackTarget"));
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag tag) {
        if (getOwnerId() != null) tag.putUUID("Owner", getOwnerId());
        tag.putInt("Index", index);
        tag.putBoolean("AttackMode", isAttackMode());
        tag.putBoolean("LimitedLive", hasLimitedLive());
        tag.putInt("AttackTarget", getAttackTargetId());
    }
}
