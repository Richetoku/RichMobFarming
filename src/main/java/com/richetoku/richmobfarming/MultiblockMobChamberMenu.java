package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichMobCaptureData;
import com.richetoku.richcore.api.RichPowerMode;
import com.richetoku.richcore.api.RichPowerSource;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;

/** Controller menu exposing 27 catcher lanes, 27 buffered outputs and live power state. */
public final class MultiblockMobChamberMenu extends AbstractContainerMenu {
    public static final int WIDTH = 356;
    public static final int HEIGHT = 320;
    private final MultiblockMobChamberBlockEntity chamber;
    private final ContainerData data;

    public MultiblockMobChamberMenu(int id, Inventory inventory, RegistryFriendlyByteBuf buffer) {
        this(id, inventory, find(inventory, buffer.readBlockPos()));
    }
    private static MultiblockMobChamberBlockEntity find(Inventory inventory, BlockPos pos) {
        if (inventory.player.level().getBlockEntity(pos) instanceof MultiblockMobChamberBlockEntity chamber) return chamber;
        throw new IllegalStateException("Big Mob Chamber at " + pos + " was not found");
    }
    public MultiblockMobChamberMenu(int id, Inventory inventory, MultiblockMobChamberBlockEntity chamber) {
        super(RichMobFarming.MULTIBLOCK_MOB_CHAMBER_MENU.get(), id);
        this.chamber = chamber;
        this.data = chamber.dataAccess();
        checkContainerSize(chamber, MultiblockMobChamberBlockEntity.SIZE);
        checkContainerDataCount(data, 14);
        chamber.startOpen(inventory.player);
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) {
            int index = col + row * 9;
            addSlot(new MobSlot(chamber, index, 14 + col * 18, 92 + row * 18));
        }
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) {
            int index = col + row * 9;
            addSlot(new OutputSlot(chamber, MultiblockMobChamberBlockEntity.OUTPUT_START + index, 14 + col * 18, 163 + row * 18));
        }
        int px = 14, py = 236;
        for (int row = 0; row < 3; row++) for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col + row * 9 + 9, px + col * 18, py + row * 18));
        for (int col = 0; col < 9; col++) addSlot(new Slot(inventory, col, px + col * 18, 294));
        addDataSlots(data);
    }

    public MultiblockMobChamberBlockEntity chamber() { return chamber; }
    public boolean formed() { return data.get(0) != 0; }
    public RichPowerMode powerMode() { return RichPowerMode.byOrdinal(data.get(1)); }
    public RichPowerSource powerSource() { return RichPowerSource.byOrdinal(data.get(2)); }
    public int availableRpm() { return data.get(3); }
    public int requiredRpm() { return data.get(4); }
    public int stress() { return data.get(5); }
    public int fePerTick() { return data.get(6); }
    public int activeSlots() { return data.get(7); }
    public int pausedSlots() { return data.get(8); }
    public int cycles() { return data.get(9); }
    public int flux() { return data.get(10); }
    public int fluxCapacity() { return data.get(11); }
    public int validationCode() { return data.get(12); }
    public int cycleTicks() { return Math.max(1, data.get(13)); }

    @Override public boolean clickMenuButton(Player player, int id) {
        if (id == 0) { chamber.cyclePowerMode(); return true; }
        return false;
    }
    @Override public boolean stillValid(Player player) { return chamber.stillValid(player); }
    @Override public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) return ItemStack.EMPTY;
        Slot slot = slots.get(index); if (!slot.hasItem()) return ItemStack.EMPTY;
        ItemStack source = slot.getItem(), result = source.copy();
        int internal = MultiblockMobChamberBlockEntity.SIZE;
        if (index < internal) {
            if (!moveItemStackTo(source, internal, slots.size(), true)) return ItemStack.EMPTY;
        } else if (RichMobCaptureData.isFilled(source)) {
            if (!moveItemStackTo(source, 0, MultiblockMobChamberBlockEntity.MOB_SLOTS, false)) return ItemStack.EMPTY;
        } else return ItemStack.EMPTY;
        if (source.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return result;
    }
    @Override public void removed(Player player) { super.removed(player); chamber.stopOpen(player); }

    private final class MobSlot extends Slot {
        MobSlot(Container container, int index, int x, int y) { super(container, index, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return chamber.canPlaceItem(getSlotIndex(), stack); }
        @Override public int getMaxStackSize() { return 1; }
    }
    private static final class OutputSlot extends Slot {
        OutputSlot(Container container, int index, int x, int y) { super(container, index, x, y); }
        @Override public boolean mayPlace(ItemStack stack) { return false; }
    }
}
