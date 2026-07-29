package com.richetoku.richmobfarming;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.richetoku.richcore.RichMobCaptureData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Distributes all 27 animated captured mobs into distinct cells inside the formed 3x3x3 cage. */
public final class MultiblockMobChamberRenderer implements BlockEntityRenderer<MultiblockMobChamberBlockEntity> {
    private static final double CELL_FLOOR = 0.14D;
    private static final double CELL_CEILING = 0.84D;
    private final Map<MultiblockMobChamberBlockEntity, Map<Integer, CachedMob>> cache = new WeakHashMap<>();

    public MultiblockMobChamberRenderer(BlockEntityRendererProvider.Context context) {}

    @Override public void render(MultiblockMobChamberBlockEntity chamber, float partialTick, PoseStack pose,
                                 MultiBufferSource buffer, int light, int overlay) {
        if (!chamber.isFormed() || chamber.getLevel() == null) return;
        Map<Integer, CachedMob> chamberCache = cache.computeIfAbsent(chamber, ignored -> new HashMap<>());
        Direction facing = chamber.getBlockState().getValue(MultiblockMobChamberControllerBlock.FACING);
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        float time = chamber.getLevel().getGameTime() + partialTick;
        float controllerRotation = switch (facing) {
            case EAST -> 90.0F;
            case SOUTH -> 180.0F;
            case WEST -> 270.0F;
            default -> 0.0F;
        };
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();

        for (int slot = 0; slot < MultiblockMobChamberBlockEntity.MOB_SLOTS; slot++) {
            ItemStack catcher = chamber.getItem(slot);
            if (!RichMobCaptureData.isFilled(catcher)) {
                chamberCache.remove(slot);
                continue;
            }
            CachedMob cached = chamberCache.get(slot);
            if (cached == null || !ItemStack.isSameItemSameComponents(cached.source, catcher)) {
                Entity created = RichMobCaptureData.create(catcher, chamber.getLevel());
                if (created == null) continue;
                cached = new CachedMob(catcher.copyWithCount(1), created);
                chamberCache.put(slot, cached);
            }

            Entity entity = cached.entity;
            entity.tickCount = (int) time;
            RichMobCatcherRenderUtil.prepareFacing(entity);
            if (entity instanceof LivingEntity living) {
                living.deathTime = chamber.slotDeathTicks(slot) > 0
                        ? Math.min(20, 21 - chamber.slotDeathTicks(slot)) : 0;
            }

            int cellX = slot % 3;
            int cellZ = (slot / 3) % 3;
            int cellY = slot / 9;
            float scale = RichMobCatcherRenderUtil.fitScale(entity, 0.56F, 0.62F, 0.48F);
            ResourceLocation mobId = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
            if (mobId != null && mobId.getPath().contains("phantom")) scale *= 0.55F;
            if (mobId != null && mobId.getPath().contains("ghast")) scale *= 0.46F;

            double renderedHeight = Math.max(0.01D, entity.getBbHeight() * scale);
            double cellBottom = cellY - 1.0D;
            double baseY = RichMobCatcherRenderUtil.isFlying(entity)
                    ? cellBottom + Math.max(CELL_FLOOR - (mobId != null && mobId.getPath().contains("ghast") ? 0.08D : 0.0D),
                    CELL_CEILING - renderedHeight)
                    : cellBottom + CELL_FLOOR;
            double centerX = 0.5D + right.getStepX() * (cellX - 1) + back.getStepX() * cellZ;
            double centerZ = 0.5D + right.getStepZ() * (cellX - 1) + back.getStepZ() * cellZ;

            pose.pushPose();
            pose.translate(centerX, baseY, centerZ);
            pose.mulPose(Axis.YP.rotationDegrees(controllerRotation + 180.0F));
            pose.scale(scale, scale, scale);
            boolean invisible = entity.isInvisible();
            boolean noCulling = entity.noCulling;
            entity.noCulling = true;
            entity.setInvisible(false);
            dispatcher.setRenderShadow(false);
            try {
                dispatcher.render(entity, 0.0D, 0.0D, 0.0D, 0.0F, partialTick, pose, buffer, light);
            } finally {
                dispatcher.setRenderShadow(true);
                entity.setInvisible(invisible);
                entity.noCulling = noCulling;
            }
            pose.popPose();

            if (chamber.slotDeathTicks(slot) > 0) {
                double effectY = baseY + Math.max(0.11D, renderedHeight * 0.52D);
                spawnFrameLightningEffect(chamber, centerX, effectY, centerZ, time, slot, cellX, cellY, cellZ);
            }
        }
    }

    /** Jagged visual lightning bolts travel from the dark-iron frame toward the captive mob. */
    private static void spawnFrameLightningEffect(MultiblockMobChamberBlockEntity chamber,
                                                   double x, double y, double z, float time, int seed,
                                                   int cellX, int cellY, int cellZ) {
        if (chamber.getLevel() == null || !chamber.getLevel().isClientSide()) return;
        int tick = (int) time;
        if (((tick + seed) & 1) != 0) return;
        double targetX = chamber.getBlockPos().getX() + x;
        double targetY = chamber.getBlockPos().getY() + y;
        double targetZ = chamber.getBlockPos().getZ() + z;
        double localBottom = cellY - 1.0D;
        double[][] frameOrigins = {
                {x - 0.46D, localBottom + 0.10D, z - 0.46D},
                {x + 0.46D, localBottom + 0.90D, z + 0.46D},
                {(cellX & 1) == 0 ? x + 0.46D : x - 0.46D,
                        localBottom + 0.50D, (cellZ & 1) == 0 ? z + 0.46D : z - 0.46D}
        };
        for (int bolt = 0; bolt < frameOrigins.length; bolt++) {
            double ox = chamber.getBlockPos().getX() + frameOrigins[bolt][0];
            double oy = chamber.getBlockPos().getY() + frameOrigins[bolt][1];
            double oz = chamber.getBlockPos().getZ() + frameOrigins[bolt][2];
            for (int step = 0; step <= 12; step++) {
                double t = step / 12.0D;
                double fade = Math.sin(Math.PI * t);
                double jitterX = Math.sin(seed * 1.71D + bolt * 2.13D + step * 3.77D + time * 0.41D) * 0.045D * fade;
                double jitterY = Math.cos(seed * 0.93D + bolt * 1.31D + step * 2.91D + time * 0.37D) * 0.035D * fade;
                double jitterZ = Math.sin(seed * 1.19D + bolt * 2.73D + step * 2.17D + time * 0.53D) * 0.045D * fade;
                double px = ox + (targetX - ox) * t + jitterX;
                double py = oy + (targetY - oy) * t + jitterY;
                double pz = oz + (targetZ - oz) * t + jitterZ;
                chamber.getLevel().addParticle(ParticleTypes.ELECTRIC_SPARK, px, py, pz, 0.0D, 0.0D, 0.0D);
                if ((step & 3) == 0) chamber.getLevel().addParticle(ParticleTypes.END_ROD, px, py, pz,
                        (targetX - ox) * 0.008D, (targetY - oy) * 0.008D, (targetZ - oz) * 0.008D);
            }
        }
        chamber.getLevel().addParticle(ParticleTypes.FLASH, targetX, targetY, targetZ, 0.0D, 0.0D, 0.0D);
    }

    private static void renderMiniBlock(BlockState state, double x, double y, double z,
                                        float sx, float sy, float sz, PoseStack pose,
                                        MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(sx, sy, sz);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffer, light, overlay);
        pose.popPose();
    }


    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(MultiblockMobChamberBlockEntity chamber) {
        net.minecraft.core.BlockPos pos = chamber.getBlockPos();
        return new net.minecraft.world.phys.AABB(
                pos.getX() - 3.0D, pos.getY() - 3.0D, pos.getZ() - 3.0D,
                pos.getX() + 4.0D, pos.getY() + 4.0D, pos.getZ() + 4.0D);
    }

    @Override public boolean shouldRenderOffScreen(MultiblockMobChamberBlockEntity blockEntity) { return true; }
    @Override public int getViewDistance() { return 128; }
    private record CachedMob(ItemStack source, Entity entity) {}
}
