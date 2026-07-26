package com.richetoku.richmobfarming;

import com.mojang.blaze3d.vertex.PoseStack;
import com.richetoku.richcore.RichChamberBlockEntity;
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

/** Renders a portable Mob Chamber as its complete cage and shows the retained captured mob inside. */
public final class RichMobChamberItemRenderer extends BlockEntityWithoutLevelRenderer {
    private ItemStack cachedCatcher = ItemStack.EMPTY;
    private Entity cachedEntity;
    private Level cachedLevel;

    public RichMobChamberItemRenderer() {
        super(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels());
    }

    @Override public void onResourceManagerReload(@NotNull ResourceManager manager) {
        cachedCatcher = ItemStack.EMPTY;
        cachedEntity = null;
        cachedLevel = null;
    }

    @Override public void renderByItem(@NotNull ItemStack stack, @NotNull ItemDisplayContext context,
                                       @NotNull PoseStack pose, @NotNull MultiBufferSource buffer,
                                       int light, int overlay) {
        float contextScale = switch (context) {
            case GUI -> 0.92F;
            case GROUND -> 0.68F;
            case FIXED -> 0.80F;
            default -> 0.86F;
        };
        pose.pushPose();
        pose.translate((1.0F-contextScale)*0.5F, (1.0F-contextScale)*0.5F, (1.0F-contextScale)*0.5F);
        pose.scale(contextScale, contextScale, contextScale);
        Entity entity = retainedMob(stack);
        if (entity != null) {
            float scale = RichMobCatcherRenderUtil.fitScale(entity, 0.36F, 0.44F, 0.36F);
            if (entity.getBbWidth() > 1.8F) scale *= 0.82F;
            double renderedHeight = entity.getBbHeight() * scale;
            double targetBase = RichMobCatcherRenderUtil.isFlying(entity)
                    ? Math.max(0.16D, 0.84D - renderedHeight) : 0.165D;
            double lift = targetBase - 0.27D;
            RichMobCatcherRenderUtil.renderMiniMob(entity, pose, buffer, light, 0.0F, scale, lift);
        }
        RichMobCatcherRenderUtil.renderShell(pose, buffer, light, overlay);
        pose.popPose();
    }

    private Entity retainedMob(ItemStack chamberItem) {
        Level level = Minecraft.getInstance().level;
        if (level == null) return null;
        ItemStack catcher = RichChamberBlockEntity.storedInput(chamberItem, level.registryAccess());
        if (!RichMobCaptureData.isFilled(catcher)) return null;
        if (cachedEntity == null || cachedLevel != level
                || !ItemStack.isSameItemSameComponents(cachedCatcher, catcher)) {
            cachedLevel = level;
            cachedCatcher = catcher.copyWithCount(1);
            cachedEntity = RichMobCaptureData.create(catcher, level);
        }
        if (cachedEntity != null) cachedEntity.tickCount = (int)level.getGameTime();
        return cachedEntity;
    }
}
