package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichCoreConfig;
import com.richetoku.richcore.RichIds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.EnderDragonPart;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;

import java.util.UUID;

/**
 * Physical thrown Rich Mob Catcher.
 *
 * <p>A valid hit starts a short server-authoritative capture sequence instead of deleting the mob
 * immediately. During that sequence the normal mob is hidden and frozen while the projectile
 * renderer draws a shrinking copy travelling into the glass catcher. The filled catcher is only
 * created after the animation completes, preventing visual desync and duplicated captures.</p>
 */
public final class RichMobCatcherProjectile extends ThrowableItemProjectile {
    public static final int CAPTURE_DURATION = 18;
    public static final int RELEASE_DURATION = 24;

    private static final TagKey<EntityType<?>> BLACKLIST = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(RichIds.LEGACY_CONTENT, "rich_mob_catcher_blacklist"));
    private static final EntityDataAccessor<Integer> TARGET_ID = SynchedEntityData.defineId(
            RichMobCatcherProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CAPTURE_TICKS = SynchedEntityData.defineId(
            RichMobCatcherProjectile.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Boolean> RELEASE_MODE = SynchedEntityData.defineId(
            RichMobCatcherProjectile.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Integer> RELEASE_TICKS = SynchedEntityData.defineId(
            RichMobCatcherProjectile.class, EntityDataSerializers.INT);

    private boolean resolved;
    private boolean captureCompleted;
    private UUID targetUuid;
    private boolean targetWasInvisible;
    private boolean targetWasInvulnerable;
    private boolean targetHadNoAi;
    private boolean targetHadNoGravity;

    public RichMobCatcherProjectile(EntityType<? extends RichMobCatcherProjectile> type, Level level) {
        super(type, level);
    }

    public RichMobCatcherProjectile(Level level, LivingEntity owner, ItemStack stack) {
        super(RichMobFarming.RICH_MOB_CATCHER_PROJECTILE.get(), owner, level);
        setItem(stack.copyWithCount(1));
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(TARGET_ID, -1);
        builder.define(CAPTURE_TICKS, 0);
        builder.define(RELEASE_MODE, false);
        builder.define(RELEASE_TICKS, 0);
    }

    @Override protected Item getDefaultItem() {
        return RichMobFarming.RICH_MOB_CATCHER.get();
    }

    public boolean isCapturing() {
        return !isReleaseMode() && (entityData.get(TARGET_ID) >= 0
                || (!level().isClientSide() && targetUuid != null && !captureCompleted));
    }

    public int capturedTargetId() {
        return entityData.get(TARGET_ID);
    }

    public int captureTicks() {
        return entityData.get(CAPTURE_TICKS);
    }

    public float captureProgress(float partialTick) {
        if (!isCapturing()) return 0.0F;
        return Math.min(1.0F, (captureTicks() + partialTick) / (float) CAPTURE_DURATION);
    }

    public void setReleaseMode(boolean releasing) { entityData.set(RELEASE_MODE, releasing); }
    public boolean isReleaseMode() { return entityData.get(RELEASE_MODE); }
    public boolean isReleasing() {
        return isReleaseMode() && (entityData.get(TARGET_ID) >= 0
                || (!level().isClientSide() && targetUuid != null && !captureCompleted));
    }
    public int releaseTicks() { return entityData.get(RELEASE_TICKS); }
    public float releaseProgress(float partialTick) {
        return Math.min(1.0F, (releaseTicks() + partialTick) / (float) RELEASE_DURATION);
    }

    @Override protected void onHitEntity(EntityHitResult result) {
        super.onHitEntity(result);
        if (isReleaseMode()) return;
        if (level().isClientSide() || resolved || isCapturing()) return;
        Entity hit = result.getEntity();
        Entity target = hit instanceof EnderDragonPart dragonPart ? dragonPart.parentMob : hit;
        boolean debugCapture = RichCoreConfig.debugMode();
        if (!(target instanceof Mob mob) || target instanceof Player || !mob.isAlive()
                || (!debugCapture && (!mob.getType().canSerialize() || mob.getType().is(BLACKLIST)))
                || !MobCaptureRules.canCapture(mob)) {
            returnEmpty();
            return;
        }
        beginCapture(mob);
    }

    private void beginCapture(Mob mob) {
        resolved = true;
        targetUuid = mob.getUUID();
        targetWasInvisible = mob.isInvisible();
        targetWasInvulnerable = mob.isInvulnerable();
        targetHadNoAi = mob.isNoAi();
        targetHadNoGravity = mob.isNoGravity();

        entityData.set(TARGET_ID, mob.getId());
        entityData.set(CAPTURE_TICKS, 0);
        setNoGravity(true);
        noPhysics = true;
        setDeltaMovement(Vec3.ZERO);
        setPos(mob.getX(), mob.getY() + mob.getBbHeight() * 0.55D, mob.getZ());

        mob.setInvisible(true);
        mob.setInvulnerable(true);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);

        level().playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL,
                0.65F, 1.65F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.REVERSE_PORTAL, getX(), getY(), getZ(),
                    24, mob.getBbWidth() * 0.45D, mob.getBbHeight() * 0.35D, mob.getBbWidth() * 0.45D, 0.04D);
        }
    }

    @Override protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result);
        if (level().isClientSide()) return;
        if (isReleaseMode()) {
            if (targetUuid == null) beginRelease(result);
        } else if (!isCapturing()) {
            returnEmpty();
        }
    }

    private void beginRelease(BlockHitResult result) {
        Entity created = RichMobCatcherItem.createCapturedEntity(getItem(), level());
        if (!(created instanceof Mob mob)) {
            returnUnreleased();
            return;
        }
        resolved = true;
        targetUuid = mob.getUUID();
        targetWasInvisible = mob.isInvisible();
        targetWasInvulnerable = mob.isInvulnerable();
        targetHadNoAi = mob.isNoAi();
        targetHadNoGravity = mob.isNoGravity();
        Vec3 normal = Vec3.atLowerCornerOf(result.getDirection().getNormal()).scale(0.18D);
        Vec3 spawn = result.getLocation().add(normal);
        mob.moveTo(spawn.x, spawn.y, spawn.z, getYRot(), 0.0F);
        mob.setInvisible(true);
        mob.setInvulnerable(true);
        mob.setNoAi(true);
        mob.setNoGravity(true);
        mob.setDeltaMovement(Vec3.ZERO);
        level().addFreshEntity(mob);
        entityData.set(TARGET_ID, mob.getId());
        entityData.set(RELEASE_TICKS, 0);
        setNoGravity(true);
        noPhysics = true;
        setDeltaMovement(Vec3.ZERO);
        setPos(mob.getX(), mob.getY() + mob.getBbHeight() * 0.45D, mob.getZ());
        level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL,
                0.75F, 1.75F);
    }

    @Override public void tick() {
        if (isCapturing() || isReleasing()) {
            setDeltaMovement(Vec3.ZERO);
            noPhysics = true;
        }
        super.tick();
        if (level().isClientSide()) return;

        if (isReleasing()) {
            tickRelease();
        } else if (isCapturing()) {
            tickCapture();
        } else if (tickCount > 200) {
            if (isReleaseMode()) returnUnreleased(); else returnEmpty();
        }
    }

    private void tickCapture() {
        Mob mob = findTarget();
        if (mob == null || !mob.isAlive()) {
            returnEmpty();
            return;
        }

        mob.setDeltaMovement(Vec3.ZERO);
        if (entityData.get(TARGET_ID) != mob.getId()) entityData.set(TARGET_ID, mob.getId());
        setPos(mob.getX(), mob.getY() + mob.getBbHeight() * 0.55D, mob.getZ());
        int ticks = captureTicks() + 1;
        entityData.set(CAPTURE_TICKS, ticks);

        if (level() instanceof ServerLevel server && ticks % 2 == 0) {
            float progress = ticks / (float) CAPTURE_DURATION;
            double spread = Math.max(0.04D, (1.0D - progress) * Math.max(mob.getBbWidth(), mob.getBbHeight()) * 0.32D);
            server.sendParticles(ParticleTypes.ENCHANT, getX(), getY(), getZ(), 7,
                    spread, spread, spread, 0.03D);
        }

        if (ticks >= CAPTURE_DURATION) completeCapture(mob);
    }

    private void tickRelease() {
        Mob mob = findTarget();
        if (mob == null || !mob.isAlive()) {
            returnUnreleased();
            return;
        }
        mob.setDeltaMovement(Vec3.ZERO);
        setPos(mob.getX(), mob.getY() + mob.getBbHeight() * 0.45D, mob.getZ());
        int ticks = releaseTicks() + 1;
        entityData.set(RELEASE_TICKS, ticks);
        if (level() instanceof ServerLevel server && ticks % 2 == 0) {
            float progress = ticks / (float) RELEASE_DURATION;
            double spread = 0.05D + progress * Math.max(mob.getBbWidth(), mob.getBbHeight()) * 0.22D;
            server.sendParticles(ParticleTypes.ENCHANT, getX(), getY(), getZ(), 6,
                    spread, spread, spread, 0.025D);
        }
        if (ticks >= RELEASE_DURATION) completeRelease(mob);
    }

    private void completeRelease(Mob mob) {
        captureCompleted = true;
        mob.setInvisible(targetWasInvisible);
        mob.setInvulnerable(targetWasInvulnerable);
        mob.setNoAi(targetHadNoAi);
        mob.setNoGravity(targetHadNoGravity);
        mob.setDeltaMovement(Vec3.ZERO);
        level().playSound(null, blockPosition(), SoundEvents.ENDERMAN_TELEPORT, SoundSource.NEUTRAL,
                0.75F, 1.25F);
        if (level() instanceof ServerLevel server) server.sendParticles(ParticleTypes.POOF,
                mob.getX(), mob.getY() + mob.getBbHeight() * 0.5D, mob.getZ(), 18,
                mob.getBbWidth() * 0.25D, mob.getBbHeight() * 0.25D, mob.getBbWidth() * 0.25D, 0.02D);
        spawnAtLocation(new ItemStack(RichMobFarming.RICH_MOB_CATCHER.get()), 0.1F);
        targetUuid = null;
        entityData.set(TARGET_ID, -1);
        discard();
    }

    private void completeCapture(Mob mob) {
        captureCompleted = true;
        ItemStack filled = RichMobCatcherItem.filled(mob);
        level().playSound(null, blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.NEUTRAL,
                0.9F, 1.4F);
        if (level() instanceof ServerLevel server) {
            server.sendParticles(ParticleTypes.POOF, getX(), getY(), getZ(), 14,
                    0.16D, 0.16D, 0.16D, 0.02D);
        }
        mob.discard();
        spawnAtLocation(filled, 0.1F);
        discard();
    }

    private Mob findTarget() {
        if (targetUuid == null || !(level() instanceof ServerLevel server)) return null;
        Entity entity = server.getEntity(targetUuid);
        return entity instanceof Mob mob ? mob : null;
    }

    private void restoreTarget() {
        Mob mob = findTarget();
        if (mob == null) return;
        mob.setInvisible(targetWasInvisible);
        mob.setInvulnerable(targetWasInvulnerable);
        mob.setNoAi(targetHadNoAi);
        mob.setNoGravity(targetHadNoGravity);
    }

    private void returnUnreleased() {
        if (captureCompleted || !(level() instanceof ServerLevel)) return;
        restoreTarget();
        targetUuid = null;
        ItemStack original = getItem().copyWithCount(1);
        if (!original.isEmpty()) spawnAtLocation(original, 0.1F);
        discard();
    }

    private void returnEmpty() {
        if (captureCompleted || !(level() instanceof ServerLevel)) return;
        boolean hadTarget = targetUuid != null;
        if (hadTarget) restoreTarget();
        if (!resolved || hadTarget) {
            resolved = true;
            targetUuid = null;
            entityData.set(TARGET_ID, -1);
            spawnAtLocation(new ItemStack(RichMobFarming.RICH_MOB_CATCHER.get()), 0.1F);
        }
        discard();
    }

    @Override
    public void remove(Entity.RemovalReason reason) {
        if (!level().isClientSide() && !captureCompleted && targetUuid != null) restoreTarget();
        super.remove(reason);
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (targetUuid != null) tag.putUUID("CaptureTarget", targetUuid);
        tag.putInt("CaptureTicks", captureTicks());
        tag.putBoolean("ReleaseMode", isReleaseMode());
        tag.putInt("ReleaseTicks", releaseTicks());
        tag.putBoolean("Resolved", resolved);
        tag.putBoolean("CaptureCompleted", captureCompleted);
        tag.putBoolean("TargetWasInvisible", targetWasInvisible);
        tag.putBoolean("TargetWasInvulnerable", targetWasInvulnerable);
        tag.putBoolean("TargetHadNoAi", targetHadNoAi);
        tag.putBoolean("TargetHadNoGravity", targetHadNoGravity);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        targetUuid = tag.hasUUID("CaptureTarget") ? tag.getUUID("CaptureTarget") : null;
        entityData.set(CAPTURE_TICKS, tag.getInt("CaptureTicks"));
        entityData.set(RELEASE_MODE, tag.getBoolean("ReleaseMode"));
        entityData.set(RELEASE_TICKS, tag.getInt("ReleaseTicks"));
        resolved = tag.getBoolean("Resolved");
        captureCompleted = tag.getBoolean("CaptureCompleted");
        targetWasInvisible = tag.getBoolean("TargetWasInvisible");
        targetWasInvulnerable = tag.getBoolean("TargetWasInvulnerable");
        targetHadNoAi = tag.getBoolean("TargetHadNoAi");
        targetHadNoGravity = tag.getBoolean("TargetHadNoGravity");
        if (targetUuid != null && level() instanceof ServerLevel server) {
            Entity target = server.getEntity(targetUuid);
            entityData.set(TARGET_ID, target == null ? -1 : target.getId());
        }
    }
}
