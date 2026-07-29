package com.richetoku.richmobfarming;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.items.IItemHandler;

/** Capability bridge and belt/funnel auto-output for a multiblock chamber. */
public final class MobChamberOutputBlockEntity extends BlockEntity {
    private BlockPos controllerPos;
    private long nextSearch;
    private final IItemHandler handler = new OutputHandler();

    public MobChamberOutputBlockEntity(BlockPos pos, BlockState state) {
        super(RichMobFarming.MOB_CHAMBER_OUTPUT_ENTITY.get(), pos, state);
    }

    public IItemHandler handler() { return handler; }
    public void invalidateController() { controllerPos = null; nextSearch = 0L; setChanged(); }

    public MultiblockMobChamberBlockEntity controller() {
        if (level == null) return null;
        if (controllerPos != null && level.getBlockEntity(controllerPos) instanceof MultiblockMobChamberBlockEntity chamber
                && chamber.isFormed() && worldPosition.equals(chamber.outputPos())) return chamber;
        if (level.getGameTime() < nextSearch) return null;
        nextSearch = level.getGameTime() + 20L;
        for (BlockPos pos : BlockPos.betweenClosed(worldPosition.offset(-2, -2, -2), worldPosition.offset(2, 2, 2))) {
            if (level.getBlockEntity(pos) instanceof MultiblockMobChamberBlockEntity chamber) {
                chamber.validateNow();
                if (chamber.isFormed() && worldPosition.equals(chamber.outputPos())) {
                    controllerPos = pos.immutable();
                    return chamber;
                }
            }
        }
        return null;
    }

    public void openController(ServerPlayer player) {
        MultiblockMobChamberBlockEntity chamber = controller();
        if (chamber != null) chamber.open(player);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MobChamberOutputBlockEntity output) {
        if (!(level instanceof ServerLevel server) || (level.getGameTime() & 1L) != 0L) return;
        MultiblockMobChamberBlockEntity chamber = output.controller();
        if (chamber == null) return;
        Direction facing = state.getValue(MobChamberOutputBlock.FACING);
        IItemHandler target = server.getCapability(Capabilities.ItemHandler.BLOCK, pos.relative(facing), facing.getOpposite());
        if (target == null) return;
        for (int slot = 0; slot < MultiblockMobChamberBlockEntity.OUTPUT_SLOTS; slot++) {
            ItemStack available = chamber.outputStack(slot);
            if (available.isEmpty()) continue;

            // The controller inventory is authoritative. Push one legal internal stack at a time
            // through the output block; custom handlers such as Rich Tier Barrels may merge it into
            // extended logical stacks without influencing chamber processing or drop generation.
            ItemStack moving = available.copyWithCount(Math.min(available.getCount(), available.getMaxStackSize()));
            ItemStack remainder = moving;
            for (int targetSlot = 0; targetSlot < target.getSlots() && !remainder.isEmpty(); targetSlot++) {
                remainder = target.insertItem(targetSlot, remainder, false);
            }
            int inserted = moving.getCount() - remainder.getCount();
            if (inserted > 0) chamber.extractOutput(slot, inserted, false);
            break;
        }
    }

    private final class OutputHandler implements IItemHandler {
        @Override public int getSlots() { return MultiblockMobChamberBlockEntity.OUTPUT_SLOTS; }
        @Override public ItemStack getStackInSlot(int slot) {
            MultiblockMobChamberBlockEntity chamber = controller();
            return chamber == null ? ItemStack.EMPTY : chamber.outputStack(slot);
        }
        @Override public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) { return stack; }
        @Override public ItemStack extractItem(int slot, int amount, boolean simulate) {
            MultiblockMobChamberBlockEntity chamber = controller();
            return chamber == null ? ItemStack.EMPTY : chamber.extractOutput(slot, amount, simulate);
        }
        @Override public int getSlotLimit(int slot) { return 64; }
        @Override public boolean isItemValid(int slot, ItemStack stack) { return false; }
    }
}
