package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichChamberBlock;
import com.richetoku.richcore.RichChamberBlockEntity;
import com.richetoku.richcore.RichChamberKind;
import com.richetoku.richcore.RichIds;
import com.richetoku.richcore.api.RichChamberSettingsApi;
import com.richetoku.richcore.api.RichVisualizationApi;
import com.richetoku.richcore.api.RichMobStrengthApi;

import com.mojang.logging.LogUtils;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.loading.FMLEnvironment;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.items.wrapper.SidedInvWrapper;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import org.slf4j.Logger;

/** Throwable mob capture and Create-powered simulated mob farming module. */
@Mod(RichMobFarming.MODID)
public final class RichMobFarming {
    public static final String MODID = "richmobfarming";
    public static final Logger LOGGER = LogUtils.getLogger();
    public static final DeferredRegister.Blocks BLOCK_REGISTRY = DeferredRegister.createBlocks(RichIds.LEGACY_CONTENT);
    public static final DeferredRegister.Items ITEM_REGISTRY = DeferredRegister.createItems(RichIds.LEGACY_CONTENT);
    public static final DeferredRegister<EntityType<?>> ENTITY_REGISTRY = DeferredRegister.create(Registries.ENTITY_TYPE, RichIds.LEGACY_CONTENT);
    public static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITY_REGISTRY =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, RichIds.LEGACY_CONTENT);
    public static final DeferredRegister<MenuType<?>> MENU_REGISTRY = DeferredRegister.create(Registries.MENU, RichIds.LEGACY_CONTENT);
    public static final DeferredRegister<CreativeModeTab> CREATIVE_TABS =
            DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);

    public static final DeferredBlock<RichChamberBlock> RICH_MOB_CHAMBER = BLOCK_REGISTRY.register(
            "rich_mob_chamber", () -> RichChamberBlock.mob(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(5.0F, 12.0F).sound(SoundType.METAL)
                    .requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> RICH_MOB_CHAMBER_ITEM = ITEM_REGISTRY.register(
            "rich_mob_chamber", () -> new BlockItem(RICH_MOB_CHAMBER.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<RichChamberBlockEntity>> RICH_MOB_CHAMBER_ENTITY =
            BLOCK_ENTITY_REGISTRY.register("rich_mob_chamber", () -> BlockEntityType.Builder.of(
                    RichChamberBlockEntity::new, RICH_MOB_CHAMBER.get()).build(null));

    public static final DeferredBlock<MultiblockMobChamberControllerBlock> MULTIBLOCK_MOB_CHAMBER = BLOCK_REGISTRY.register(
            "multiblock_mob_chamber", () -> new MultiblockMobChamberControllerBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(8.0F, 24.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> MULTIBLOCK_MOB_CHAMBER_ITEM = ITEM_REGISTRY.register(
            "multiblock_mob_chamber", () -> new BlockItem(MULTIBLOCK_MOB_CHAMBER.get(), new Item.Properties().stacksTo(1)));
    public static final DeferredBlock<MobChamberCasingBlock> MULTIBLOCK_MOB_CHAMBER_CASING = BLOCK_REGISTRY.register(
            "multiblock_mob_chamber_casing", () -> new MobChamberCasingBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(8.0F, 24.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> MULTIBLOCK_MOB_CHAMBER_CASING_ITEM = ITEM_REGISTRY.register(
            "multiblock_mob_chamber_casing", () -> new BlockItem(MULTIBLOCK_MOB_CHAMBER_CASING.get(), new Item.Properties()));
    public static final DeferredBlock<MobChamberCageBlock> MULTIBLOCK_MOB_CHAMBER_CAGE = BLOCK_REGISTRY.register(
            "multiblock_mob_chamber_cage", () -> new MobChamberCageBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(6.0F, 18.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> MULTIBLOCK_MOB_CHAMBER_CAGE_ITEM = ITEM_REGISTRY.register(
            "multiblock_mob_chamber_cage", () -> new BlockItem(MULTIBLOCK_MOB_CHAMBER_CAGE.get(), new Item.Properties()));
    public static final DeferredBlock<MobChamberOutputBlock> MOB_CHAMBER_OUTPUT = BLOCK_REGISTRY.register(
            "mob_chamber_output", () -> new MobChamberOutputBlock(BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).strength(8.0F, 24.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().noOcclusion()));
    public static final DeferredItem<BlockItem> MOB_CHAMBER_OUTPUT_ITEM = ITEM_REGISTRY.register(
            "mob_chamber_output", () -> new BlockItem(MOB_CHAMBER_OUTPUT.get(), new Item.Properties()));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MultiblockMobChamberBlockEntity>> MULTIBLOCK_MOB_CHAMBER_ENTITY =
            BLOCK_ENTITY_REGISTRY.register("multiblock_mob_chamber", () -> BlockEntityType.Builder.of(
                    MultiblockMobChamberBlockEntity::new, MULTIBLOCK_MOB_CHAMBER.get()).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<MobChamberOutputBlockEntity>> MOB_CHAMBER_OUTPUT_ENTITY =
            BLOCK_ENTITY_REGISTRY.register("mob_chamber_output", () -> BlockEntityType.Builder.of(
                    MobChamberOutputBlockEntity::new, MOB_CHAMBER_OUTPUT.get()).build(null));
    public static final DeferredHolder<MenuType<?>, MenuType<MultiblockMobChamberMenu>> MULTIBLOCK_MOB_CHAMBER_MENU =
            MENU_REGISTRY.register("multiblock_mob_chamber", () -> IMenuTypeExtension.create(MultiblockMobChamberMenu::new));

    public static final DeferredItem<RichXpItem> RICH_XP = ITEM_REGISTRY.register(
            "rich_xp", () -> new RichXpItem(new Item.Properties().stacksTo(64)));
    public static final DeferredBlock<Block> RICH_XP_BLOCK = BLOCK_REGISTRY.register(
            "rich_xp_block", () -> new Block(BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN)
                    .strength(2.0F, 6.0F).sound(SoundType.AMETHYST)));
    public static final DeferredItem<BlockItem> RICH_XP_BLOCK_ITEM = ITEM_REGISTRY.register(
            "rich_xp_block", () -> new BlockItem(RICH_XP_BLOCK.get(), new Item.Properties()));

    public static final DeferredItem<RichMobCatcherItem> RICH_MOB_CATCHER = ITEM_REGISTRY.register(
            "rich_mob_catcher", () -> new RichMobCatcherItem(new Item.Properties().stacksTo(16)));
    public static final DeferredHolder<EntityType<?>, EntityType<RichMobCatcherProjectile>> RICH_MOB_CATCHER_PROJECTILE =
            ENTITY_REGISTRY.register("rich_mob_catcher", () -> EntityType.Builder
                    .<RichMobCatcherProjectile>of(RichMobCatcherProjectile::new, MobCategory.MISC)
                    .sized(0.25F, 0.25F).clientTrackingRange(8).updateInterval(1)
                    .build(ResourceLocation.fromNamespaceAndPath(RichIds.LEGACY_CONTENT, "rich_mob_catcher").toString()));

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> TAB = CREATIVE_TABS.register(
            "richmobfarming", () -> CreativeModeTab.builder()
                    .title(Component.translatable("itemGroup.richmobfarming"))
                    .withTabsBefore(CreativeModeTabs.SPAWN_EGGS)
                    .icon(() -> RICH_MOB_CATCHER.get().getDefaultInstance())
                    .displayItems((parameters, output) -> {
                        output.accept(RICH_MOB_CHAMBER_ITEM.get());
                        output.accept(MULTIBLOCK_MOB_CHAMBER_ITEM.get());
                        output.accept(MULTIBLOCK_MOB_CHAMBER_CASING_ITEM.get());
                        output.accept(MULTIBLOCK_MOB_CHAMBER_CAGE_ITEM.get());
                        output.accept(MOB_CHAMBER_OUTPUT_ITEM.get());
                        output.accept(RICH_MOB_CATCHER.get());
                        output.accept(RICH_XP.get());
                        output.accept(RICH_XP_BLOCK_ITEM.get());
                    }).build());

    public RichMobFarming(IEventBus modBus, ModContainer container) {
        RichChamberSettingsApi.register(RichChamberKind.MOB,
                () -> RichMobFarmingConfig.MOB_CHAMBER_MIN_RPM.get(), () -> RichMobFarmingConfig.MOB_CHAMBER_TICKS.get(), () -> 24);
        RichMobStrengthApi.register(MobStrengthCalculator::requiredRpm);
        RichVisualizationApi.register(ResourceLocation.fromNamespaceAndPath(MODID, "mob_chamber"),
                (player, entity) -> entity instanceof RichChamberBlockEntity chamber && chamber.kind() == RichChamberKind.MOB);
        BLOCK_REGISTRY.register(modBus);
        ITEM_REGISTRY.register(modBus);
        ENTITY_REGISTRY.register(modBus);
        BLOCK_ENTITY_REGISTRY.register(modBus);
        MENU_REGISTRY.register(modBus);
        CREATIVE_TABS.register(modBus);
        container.registerConfig(net.neoforged.fml.config.ModConfig.Type.COMMON, RichMobFarmingConfig.SPEC);
        modBus.addListener(RichMobFarming::registerCapabilities);
        if (FMLEnvironment.dist == Dist.CLIENT) {
            modBus.addListener(RichMobFarmingClient::registerRenderers);
            modBus.addListener(RichMobFarmingClient::registerClientExtensions);
            modBus.addListener(RichMobFarmingClient::registerMenuScreens);
        }
        LOGGER.info("Rich Mob Farming registered the Rich Mob Chamber and throwable Rich Mob Catcher; the shared Rich Visualizer is supplied by Rich Stuff.");
    }

    private static void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, RICH_MOB_CHAMBER_ENTITY.get(),
                (chamber, side) -> new SidedInvWrapper(chamber, side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, RICH_MOB_CHAMBER_ENTITY.get(),
                (chamber, side) -> chamber.fluxStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MULTIBLOCK_MOB_CHAMBER_ENTITY.get(),
                (chamber, side) -> new SidedInvWrapper(chamber, side));
        event.registerBlockEntity(Capabilities.EnergyStorage.BLOCK, MULTIBLOCK_MOB_CHAMBER_ENTITY.get(),
                (chamber, side) -> chamber.fluxStorage());
        event.registerBlockEntity(Capabilities.ItemHandler.BLOCK, MOB_CHAMBER_OUTPUT_ENTITY.get(),
                (output, side) -> output.handler());
    }
}
