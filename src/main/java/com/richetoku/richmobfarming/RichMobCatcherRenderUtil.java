package com.richetoku.richmobfarming;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRenderDispatcher;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.FlyingMob;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.FlyingAnimal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** Shared glass-orb cage geometry and miniature mob rendering for catcher items and projectiles. */
final class RichMobCatcherRenderUtil {
    private RichMobCatcherRenderUtil() {}

    static boolean isFlying(Entity entity) {
        if (entity instanceof FlyingMob || entity instanceof FlyingAnimal) return true;
        ResourceLocation id = BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType());
        String path = id == null ? "" : id.getPath();
        return path.contains("ghast") || path.contains("phantom") || path.contains("vex")
                || path.contains("allay") || path.contains("bat") || path.contains("bee")
                || path.contains("parrot") || path.contains("ender_dragon");
    }

    static void prepareFacing(Entity entity) {
        entity.setYRot(0.0F);
        entity.yRotO = 0.0F;
        if (entity instanceof LivingEntity living) {
            living.yBodyRot = living.yBodyRotO = 0.0F;
            living.yHeadRot = living.yHeadRotO = 0.0F;
            living.removeAllEffects();
            living.clearFire();
            living.hurtTime = 0;
            living.invulnerableTime = 0;
        }
    }

    static float fitScale(Entity entity, float maxWidth, float maxHeight, float cap) {
        float width = Math.max(0.25F, entity.getBbWidth());
        float height = Math.max(0.25F, entity.getBbHeight());
        float scale = Math.min(maxWidth / width, maxHeight / height);
        if (width > 2.5F || height > 2.5F) scale *= 0.78F;
        return Math.min(scale, cap);
    }

    static void renderMiniMob(Entity entity, PoseStack pose, MultiBufferSource buffer, int light,
                              float partialTick, float scale, double yOffset) {
        prepareFacing(entity);
        pose.pushPose();
        pose.translate(0.5D, 0.27D + yOffset, 0.5D);
        pose.mulPose(Axis.YP.rotationDegrees(180.0F));
        pose.scale(scale, scale, scale);
        EntityRenderDispatcher dispatcher = Minecraft.getInstance().getEntityRenderDispatcher();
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
    }

    /** Renders the catcher as a chamber-like dark cage with a one-pixel platform. */
    static void renderShell(PoseStack pose, MultiBufferSource buffer, int light, int overlay) {
        BlockState metal = Blocks.POLISHED_BLACKSTONE.defaultBlockState();
        BlockState platform = Blocks.BLACKSTONE.defaultBlockState();
        renderMiniBlock(platform, 0.10D, 0.08D, 0.10D, 0.80F, 0.08F, 0.80F, pose, buffer, light, overlay);
        float rod = 0.045F, low = 0.16F, high = 0.88F - rod, left = 0.13F, span = 0.74F, right = 0.87F - rod;
        for (double x : new double[]{left, right}) for (double z : new double[]{left, right})
            renderMiniBlock(metal, x, low, z, rod, high - low, rod, pose, buffer, light, overlay);
        for (float y : new float[]{low, high}) {
            renderMiniBlock(metal, left, y, left, span, rod, rod, pose, buffer, light, overlay);
            renderMiniBlock(metal, left, y, right, span, rod, rod, pose, buffer, light, overlay);
            renderMiniBlock(metal, left, y, left, rod, rod, span, pose, buffer, light, overlay);
            renderMiniBlock(metal, right, y, left, rod, rod, span, pose, buffer, light, overlay);
        }
        // Closely spaced bars cover all four faces and the roof, matching the chamber block instead
        // of looking like an open glass orb or an eight-post outline.
        for (float offset : new float[]{0.25F, 0.39F, 0.53F, 0.67F, 0.81F}) {
            renderMiniBlock(metal, offset, low, left, rod, high-low, rod, pose, buffer, light, overlay);
            renderMiniBlock(metal, offset, low, right, rod, high-low, rod, pose, buffer, light, overlay);
            renderMiniBlock(metal, left, low, offset, rod, high-low, rod, pose, buffer, light, overlay);
            renderMiniBlock(metal, right, low, offset, rod, high-low, rod, pose, buffer, light, overlay);
            renderMiniBlock(metal, offset, high, left, rod, rod, span, pose, buffer, light, overlay);
            renderMiniBlock(metal, left, high, offset, span, rod, rod, pose, buffer, light, overlay);
        }
    }

    private static void renderMiniBlock(BlockState state, double x, double y, double z,
                                        float sx, float sy, float sz, PoseStack pose,
                                        MultiBufferSource buffer, int light, int overlay) {
        pose.pushPose();
        pose.translate(x, y, z);
        pose.scale(sx, sy, sz);
        Minecraft.getInstance().getBlockRenderer().renderSingleBlock(state, pose, buffer, light,
                overlay == 0 ? OverlayTexture.NO_OVERLAY : overlay);
        pose.popPose();
    }
}
