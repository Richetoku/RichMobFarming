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
    private static final double CELL_FLOOR = 0.10D;
    private static final double CELL_CEILING = 0.92D;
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

            double renderedHeight = Math.max(0.01D, entity.getBbHeight() * scale);
            double cellBottom = cellY - 1.0D;
            double baseY = RichMobCatcherRenderUtil.isFlying(entity)
                    ? cellBottom + Math.max(CELL_FLOOR, CELL_CEILING - renderedHeight)
                    : cellBottom + CELL_FLOOR;
            double centerX = 0.5D + right.getStepX() * (cellX - 1) + back.getStepX() * cellZ;
            double centerZ = 0.5D + right.getStepZ() * (cellX - 1) + back.getStepZ() * cellZ;

            pose.pushPose();
            pose.translate(centerX, baseY, centerZ);
            pose.mulPose(Axis.YP.rotationDegrees(controllerRotation + 180.0F));
            pose.scale(scale, scale, scale);
            boolean invisible = entity.isInvisible();
            entity.setInvisible(false);
            dispatcher.setRenderShadow(false);
            try {
                dispatcher.render(entity, 0.0D, 0.0D, 0.0D, 0.0F, partialTick, pose, buffer, light);
            } finally {
                dispatcher.setRenderShadow(true);
                entity.setInvisible(invisible);
            }
            pose.popPose();

            if (chamber.slotDeathTicks(slot) > 0) {
                double effectY = baseY + Math.max(0.11D, renderedHeight * 0.52D);
                renderElectricalDeathEffect(pose, buffer, centerX, effectY, centerZ, time, slot, scale, overlay);
            }
        }
    }

    /** Full-bright plasma core and animated jagged arcs contained inside a mob's assigned cell. */
    private static void renderElectricalDeathEffect(PoseStack pose, MultiBufferSource buffer,
                                                    double x, double y, double z, float time, int seed,
                                                    float mobScale, int overlay) {
        int fullBright = 0x00F000F0;
        float pulse = 0.055F + 0.018F * (0.5F + 0.5F * (float) Math.sin(time * 0.76F + seed));
        renderMiniBlock(Blocks.SEA_LANTERN.defaultBlockState(), x - pulse / 2.0D, y - pulse / 2.0D,
                z - pulse / 2.0D, pulse, pulse, pulse, pose, buffer, fullBright, overlay);

        float radius = Math.max(0.16F, Math.min(0.38F, 0.18F + mobScale * 0.40F));
        BlockState arc = Blocks.LIGHT_BLUE_STAINED_GLASS.defaultBlockState();
        for (int spoke = 0; spoke < 6; spoke++) {
            float phase = time * (7.5F + (spoke % 2) * 2.0F) + seed * 23.0F + spoke * 61.0F;
            pose.pushPose();
            pose.translate(x, y, z);
            pose.mulPose(Axis.YP.rotationDegrees(phase));
            pose.mulPose(Axis.ZP.rotationDegrees(-54.0F + (spoke % 3) * 54.0F));
            for (int segment = 0; segment < 3; segment++) {
                float length = radius / 3.0F;
                pose.pushPose();
                pose.translate(0.0D, segment * length, 0.0D);
                pose.mulPose(Axis.XP.rotationDegrees(((spoke + segment) & 1) == 0 ? 16.0F : -20.0F));
                pose.translate(-0.009D, 0.0D, -0.009D);
                pose.scale(0.018F, length * 1.18F, 0.018F);
                Minecraft.getInstance().getBlockRenderer().renderSingleBlock(arc, pose, buffer,
                        fullBright, overlay);
                pose.popPose();
            }
            pose.popPose();
        }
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

    @Override public boolean shouldRenderOffScreen(MultiblockMobChamberBlockEntity blockEntity) { return true; }
    @Override public int getViewDistance() { return 128; }
    private record CachedMob(ItemStack source, Entity entity) {}
}
