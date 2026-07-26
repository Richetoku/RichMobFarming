package com.richetoku.richmobfarming;

import com.mojang.serialization.MapCodec;
import com.richetoku.richcore.api.RichToolApi;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.ItemInteractionResult;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** Exactly one directional output is required in each formed chamber shell. */
public final class MobChamberOutputBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty FORMED = BooleanProperty.create("formed");
    private static final MapCodec<MobChamberOutputBlock> CODEC = simpleCodec(MobChamberOutputBlock::new);
    public MobChamberOutputBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(FORMED, false));
    }
    @Override protected MapCodec<? extends BaseEntityBlock> codec() { return CODEC; }
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> builder) { builder.add(FACING, FORMED); }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState state) { return new MobChamberOutputBlockEntity(pos, state); }
    @Nullable @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        return level.isClientSide() ? null : createTickerHelper(type, RichMobFarming.MOB_CHAMBER_OUTPUT_ENTITY.get(), MobChamberOutputBlockEntity::serverTick);
    }
    @Override protected ItemInteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                                         Player player, InteractionHand hand, BlockHitResult hit) {
        if (RichToolApi.isWrench(stack)) {
            if (!level.isClientSide()) {
                level.setBlock(pos, state.cycle(FACING), 3);
                if (level.getBlockEntity(pos) instanceof MobChamberOutputBlockEntity output) output.invalidateController();
            }
            return ItemInteractionResult.sidedSuccess(level.isClientSide());
        }
        if (!level.isClientSide() && player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof MobChamberOutputBlockEntity output) output.openController(server);
        return ItemInteractionResult.sidedSuccess(level.isClientSide());
    }
    @Override protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                                          Player player, BlockHitResult hit) {
        if (!level.isClientSide() && player instanceof ServerPlayer server
                && level.getBlockEntity(pos) instanceof MobChamberOutputBlockEntity output) {
            MultiblockMobChamberBlockEntity chamber = output.controller();
            if (chamber == null) chamber = MultiblockMobChamberBlockEntity.findController(level, pos);
            if (chamber != null) chamber.open(server);
            else server.displayClientMessage(net.minecraft.network.chat.Component.translatable(
                    "message.richmobfarming.multiblock.not_formed"), true);
        }
        return InteractionResult.sidedSuccess(level.isClientSide());
    }
    @Override protected RenderShape getRenderShape(BlockState state) { return RenderShape.MODEL; }
}
