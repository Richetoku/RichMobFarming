package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichChamberRenderer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;

public final class RichMobFarmingClient {
    private RichMobFarmingClient() {}
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(RichMobFarming.RICH_MOB_CATCHER_PROJECTILE.get(), RichMobCatcherProjectileRenderer::new);
        event.registerBlockEntityRenderer(RichMobFarming.RICH_MOB_CHAMBER_ENTITY.get(), RichChamberRenderer::new);
        event.registerBlockEntityRenderer(RichMobFarming.MULTIBLOCK_MOB_CHAMBER_ENTITY.get(), MultiblockMobChamberRenderer::new);
    }
    public static void registerClientExtensions(RegisterClientExtensionsEvent event) {
        event.registerItem(new IClientItemExtensions() {
            private RichMobCatcherItemRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new RichMobCatcherItemRenderer();
                return renderer;
            }
        }, RichMobFarming.RICH_MOB_CATCHER.get());
        event.registerItem(new IClientItemExtensions() {
            private RichMobChamberItemRenderer renderer;
            @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
                if (renderer == null) renderer = new RichMobChamberItemRenderer();
                return renderer;
            }
        }, RichMobFarming.RICH_MOB_CHAMBER_ITEM.get());
    }
    public static void registerMenuScreens(RegisterMenuScreensEvent event) {
        event.register(RichMobFarming.MULTIBLOCK_MOB_CHAMBER_MENU.get(), MultiblockMobChamberScreen::new);
    }
}
