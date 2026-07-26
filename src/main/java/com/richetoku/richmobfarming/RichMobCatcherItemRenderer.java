package com.richetoku.richmobfarming;

import com.mojang.blaze3d.vertex.PoseStack;
import com.richetoku.richcore.RichMobCaptureData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.NotNull;

/** Renders the catcher as a glass cage containing a live miniature of the captured mob. */
public final class RichMobCatcherItemRenderer extends BlockEntityWithoutLevelRenderer {
    private ItemStack cachedStack = ItemStack.EMPTY;
    private Entity cachedEntity;
    private Level cachedLevel;

    public RichMobCatcherItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override public void onResourceManagerReload(@NotNull ResourceManager resourceManager) {
        cachedStack = ItemStack.EMPTY;
        cachedEntity = null;
        cachedLevel = null;
    }

    @Override public void renderByItem(@NotNull ItemStack stack, @NotNull ItemDisplayContext context,
                                       @NotNull PoseStack pose, @NotNull MultiBufferSource buffer,
                                       int light, int overlay) {
        pose.pushPose();
        float contextScale = switch (context) {
            case GUI -> 0.92F;
            case GROUND -> 0.72F;
            case FIXED -> 0.80F;
            default -> 0.86F;
        };
        pose.translate((1.0F - contextScale) * 0.5F, (1.0F - contextScale) * 0.5F,
                (1.0F - contextScale) * 0.5F);
        pose.scale(contextScale, contextScale, contextScale);

        Entity entity = capturedEntity(stack);
        if (entity != null) {
            float scale = RichMobCatcherRenderUtil.fitScale(entity, 0.32F, 0.40F, 0.34F);
            double lift = RichMobCatcherRenderUtil.isFlying(entity) ? 0.075D : -0.11D;
            RichMobCatcherRenderUtil.renderMiniMob(entity, pose, buffer, light, 0.0F, scale, lift);
        }
        RichMobCatcherRenderUtil.renderShell(pose, buffer, light, overlay);
        pose.popPose();
    }

    private Entity capturedEntity(ItemStack stack) {
        if (!RichMobCaptureData.isFilled(stack)) return null;
        Level level = Minecraft.getInstance().level;
        if (level == null) return null;
        if (cachedEntity == null || cachedLevel != level
                || !ItemStack.isSameItemSameComponents(cachedStack, stack)) {
            cachedLevel = level;
            cachedStack = stack.copyWithCount(1);
            cachedEntity = RichMobCaptureData.create(stack, level);
        }
        if (cachedEntity != null) {
            long time = level.getGameTime();
            cachedEntity.tickCount = (int) time;
        }
        return cachedEntity;
    }
}
