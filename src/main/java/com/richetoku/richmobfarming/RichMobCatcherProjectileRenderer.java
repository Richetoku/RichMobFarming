package com.richetoku.richmobfarming;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.ThrownItemRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Draws the hit mob shrinking and travelling into the thrown glass catcher. */
public final class RichMobCatcherProjectileRenderer extends ThrownItemRenderer<RichMobCatcherProjectile> {
    public RichMobCatcherProjectileRenderer(EntityRendererProvider.Context context) {
        super(context);
    }

    @Override public void render(RichMobCatcherProjectile projectile, float yaw, float partialTick,
                                 PoseStack pose, MultiBufferSource buffer, int light) {
        if (projectile.isCapturing() || projectile.isReleasing()) {
            Entity target = projectile.level().getEntity(projectile.capturedTargetId());
            if (target != null) {
                float progress = projectile.isReleasing() ? projectile.releaseProgress(partialTick)
                        : projectile.captureProgress(partialTick);
                float eased = progress * progress * (3.0F - 2.0F * progress);
                Vec3 relative = target.getPosition(partialTick).subtract(projectile.getPosition(partialTick));
                float fit = RichMobCatcherRenderUtil.fitScale(target, 0.72F, 0.86F, 1.0F);
                float scale = projectile.isReleasing() ? 0.12F + fit * 0.88F * eased
                        : fit * (1.0F - eased) + 0.12F * eased;

                pose.pushPose();
                pose.translate(relative.x * (1.0F - eased), relative.y * (1.0F - eased),
                        relative.z * (1.0F - eased));
                // Renderer-local origin is the projectile; offset the shared 0..1 item utility back to center.
                pose.translate(-0.5D, -0.42D, -0.5D);
                double flyingLift = RichMobCatcherRenderUtil.isFlying(target) ? 0.16D : 0.0D;
                RichMobCatcherRenderUtil.renderMiniMob(target, pose, buffer, light, partialTick,
                        scale, flyingLift);
                pose.popPose();
            }
        }
        // The normal item renderer draws the glass cage after the mob, so the miniature appears enclosed.
        super.render(projectile, yaw, partialTick, pose, buffer, light);
    }
}
