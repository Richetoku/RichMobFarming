package com.richetoku.richmobfarming;

import com.richetoku.richcore.RichMobCaptureData;
import com.richetoku.richcore.api.RichFluxStorage;
import com.richetoku.richcore.api.RichKineticApi;
import com.richetoku.richcore.api.RichPowerMode;
import com.richetoku.richcore.api.RichPowerSource;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.WorldlyContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** 27-lane, server-authoritative processing core for the fixed 3x3x3 Mob Chamber. */
public final class MultiblockMobChamberBlockEntity extends BlockEntity implements WorldlyContainer, net.minecraft.world.MenuProvider {
    private static final String ITEM_DATA_KEY = "BigMobChamber";
    public static final int MOB_SLOTS = 27;
    public static final int OUTPUT_SLOTS = 27;
    public static final int OUTPUT_START = MOB_SLOTS;
    public static final int SIZE = MOB_SLOTS + OUTPUT_SLOTS;

    private final NonNullList<ItemStack> items = NonNullList.withSize(SIZE, ItemStack.EMPTY);
    private final int[] progress = new int[MOB_SLOTS];
    private final int[] costs = new int[MOB_SLOTS];
    private final boolean[] processing = new boolean[MOB_SLOTS];
    private final int[] deathTicks = new int[MOB_SLOTS];
    private final List<List<ItemStack>> pendingDrops = new ArrayList<>(MOB_SLOTS);
    private final RichFluxStorage flux = new RichFluxStorage(128_000, 8_192, 0, this::sync);
    private RichPowerMode powerMode = RichPowerMode.AUTO;
    private RichPowerSource powerSource = RichPowerSource.NONE;
    private boolean formed;
    private BlockPos outputPos;
    private int validationCode;
    private BlockPos validationPos;
    private int availableRpm;
    private int totalRequiredRpm;
    private int currentStress;
    private int currentFePerTick;
    private int activeSlots;
    private int pausedSlots;
    private int cycles;
    private long nextValidationTick;

    private final ContainerData data = new ContainerData() {
        @Override public int get(int index) {
            return switch (index) {
                case 0 -> formed ? 1 : 0;
                case 1 -> powerMode.ordinal();
                case 2 -> powerSource.ordinal();
                case 3 -> availableRpm;
                case 4 -> totalRequiredRpm;
                case 5 -> currentStress;
                case 6 -> currentFePerTick;
                case 7 -> activeSlots;
                case 8 -> pausedSlots;
                case 9 -> cycles;
                case 10 -> flux.getEnergyStored();
                case 11 -> flux.getMaxEnergyStored();
                case 12 -> validationCode;
                case 13 -> RichMobFarmingConfig.MOB_CHAMBER_TICKS.get();
                default -> 0;
            };
        }
        @Override public void set(int index, int value) { if (index == 1) setPowerMode(RichPowerMode.byOrdinal(value)); }
        @Override public int getCount() { return 14; }
    };

    public MultiblockMobChamberBlockEntity(BlockPos pos, BlockState state) {
        super(RichMobFarming.MULTIBLOCK_MOB_CHAMBER_ENTITY.get(), pos, state);
        for (int slot = 0; slot < MOB_SLOTS; slot++) pendingDrops.add(null);
    }

    public RichFluxStorage fluxStorage() { return flux; }
    public ContainerData dataAccess() { return data; }
    public boolean isFormed() { return formed; }
    public BlockPos outputPos() { return outputPos; }
    public int slotCost(int slot) { return slot >= 0 && slot < MOB_SLOTS ? costs[slot] : 0; }
    public int slotProgress(int slot) { return slot >= 0 && slot < MOB_SLOTS ? progress[slot] : 0; }
    public boolean slotProcessing(int slot) { return slot >= 0 && slot < MOB_SLOTS && processing[slot]; }
    public int slotDeathTicks(int slot) { return slot >= 0 && slot < MOB_SLOTS ? deathTicks[slot] : 0; }
    public RichPowerMode powerMode() { return powerMode; }
    public RichPowerSource powerSource() { return powerSource; }
    public int validationCode() { return validationCode; }

    public void setPowerMode(RichPowerMode mode) { powerMode = mode == null ? RichPowerMode.AUTO : mode; sync(); }
    public void cyclePowerMode() { setPowerMode(powerMode.next()); }

    /** Writes the complete formed-controller state into the dropped controller item. */
    public void saveControllerItem(ItemStack stack) {
        if (level == null || stack.isEmpty()) return;
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        CompoundTag payload = new CompoundTag();
        saveAdditional(payload, level.registryAccess());
        root.put(ITEM_DATA_KEY, payload);
        stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
    }

    /** Restores controller contents, progress, energy, and settings from its placed item. */
    public void loadControllerItem(ItemStack stack) {
        if (level == null || stack.isEmpty()) return;
        CompoundTag root = stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
        if (!root.contains(ITEM_DATA_KEY)) return;
        loadAdditional(root.getCompound(ITEM_DATA_KEY), level.registryAccess());
        // Formation is always recalculated against the blocks currently in the world.
        formed = false;
        outputPos = null;
        validationCode = 1;
        sync();
    }

    public boolean open(ServerPlayer player) {
        validateNow();
        if (!formed) {
            player.displayClientMessage(validationMessage(), true);
            return false;
        }
        player.openMenu(this, buffer -> buffer.writeBlockPos(worldPosition));
        return true;
    }

    /** Returns true only for outer-shell positions belonging to this oriented 3x3x3 structure. */
    public boolean containsStructurePosition(BlockPos candidate) {
        Direction facing = getBlockState().getValue(MultiblockMobChamberControllerBlock.FACING);
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) {
            BlockPos part = worldPosition.relative(right, x - 1).relative(Direction.UP, y - 1).relative(back, z);
            if (part.equals(candidate)) return true;
        }
        return false;
    }

    @Nullable
    public static MultiblockMobChamberBlockEntity findController(Level level, BlockPos partPos) {
        for (BlockPos candidate : BlockPos.betweenClosed(partPos.offset(-2, -2, -2), partPos.offset(2, 2, 2))) {
            if (!(level.getBlockEntity(candidate) instanceof MultiblockMobChamberBlockEntity chamber)) continue;
            if (chamber.containsStructurePosition(partPos) || chamber.worldPosition.equals(partPos)) return chamber;
        }
        return null;
    }

    @Nullable
    public static MultiblockMobChamberBlockEntity findFormedController(Level level, BlockPos partPos) {
        MultiblockMobChamberBlockEntity chamber = findController(level, partPos);
        if (chamber != null && !level.isClientSide()) chamber.validateNow();
        return chamber != null && chamber.formed ? chamber : null;
    }

    public Component validationMessage() {
        return switch (validationCode) {
            case 0 -> Component.translatable("message.richmobfarming.multiblock.formed");
            case 2 -> Component.translatable("message.richmobfarming.multiblock.error.interior", posText(validationPos));
            case 3 -> Component.translatable("message.richmobfarming.multiblock.error.controller");
            case 4 -> Component.translatable("message.richmobfarming.multiblock.error.shell", posText(validationPos));
            case 5 -> Component.translatable("message.richmobfarming.multiblock.error.output_missing");
            case 6 -> Component.translatable("message.richmobfarming.multiblock.error.output_multiple");
            case 7 -> Component.translatable("message.richmobfarming.multiblock.error.output_front", posText(validationPos));
            default -> Component.translatable("message.richmobfarming.multiblock.not_formed");
        };
    }

    private static Component posText(@Nullable BlockPos pos) {
        return pos == null ? Component.literal("?") : Component.literal(pos.getX() + ", " + pos.getY() + ", " + pos.getZ());
    }

    public void validateNow() {
        if (level == null) return;
        Direction facing = getBlockState().getValue(MultiblockMobChamberControllerBlock.FACING);
        Direction right = facing.getClockWise();
        Direction back = facing.getOpposite();
        int outputs = 0;
        BlockPos foundOutput = null;
        int code = 0;
        validationPos = null;
        for (int x = 0; x < 3 && code == 0; x++) for (int y = 0; y < 3 && code == 0; y++) for (int z = 0; z < 3; z++) {
            BlockPos check = worldPosition.relative(right, x - 1).relative(Direction.UP, y - 1).relative(back, z);
            boolean controller = x == 1 && y == 1 && z == 0;
            if (controller) {
                if (!check.equals(worldPosition) || !(level.getBlockState(check).getBlock() instanceof MultiblockMobChamberControllerBlock)) { code = 3; validationPos = check.immutable(); }
                continue;
            }
            Block block = level.getBlockState(check).getBlock();
            if (block == RichMobFarming.MOB_CHAMBER_OUTPUT.get()) {
                if (z == 0) { code = 7; validationPos = check.immutable(); break; }
                outputs++;
                foundOutput = check.immutable();
            } else if (block != RichMobFarming.MULTIBLOCK_MOB_CHAMBER_CASING.get()
                    && block != RichMobFarming.MULTIBLOCK_MOB_CHAMBER_CAGE.get()) {
                code = 4;
                validationPos = check.immutable();
            }
        }
        if (code == 0 && outputs != 1) code = outputs == 0 ? 5 : 6;
        boolean nextFormed = code == 0;
        formed = nextFormed;
        outputPos = nextFormed ? foundOutput : null;
        validationCode = code;
        updateFormedShell(right, back, formed);
        sync();
    }

    /** Clears the formed appearance before the controller block entity is removed. */
    public void clearFormedShell() {
        if (level == null || level.isClientSide()) return;
        Direction facing = getBlockState().getValue(MultiblockMobChamberControllerBlock.FACING);
        updateFormedShell(facing.getClockWise(), facing.getOpposite(), false);
    }

    /** Keeps every shell block visually synchronized so a valid structure becomes one dark-glass cage. */
    private void updateFormedShell(Direction right, Direction back, boolean nextFormed) {
        if (level == null) return;
        for (int x = 0; x < 3; x++) for (int y = 0; y < 3; y++) for (int z = 0; z < 3; z++) {
            BlockPos part = worldPosition.relative(right, x - 1).relative(Direction.UP, y - 1).relative(back, z);
            BlockState partState = level.getBlockState(part);
            BlockState updated = partState;
            if (partState.hasProperty(MultiblockMobChamberControllerBlock.FORMED)) {
                updated = partState.setValue(MultiblockMobChamberControllerBlock.FORMED, nextFormed);
            } else if (partState.hasProperty(MobChamberCasingBlock.FORMED)) {
                updated = partState.setValue(MobChamberCasingBlock.FORMED, nextFormed);
            } else if (partState.hasProperty(MobChamberCageBlock.FORMED)) {
                updated = partState.setValue(MobChamberCageBlock.FORMED, nextFormed);
            } else if (partState.hasProperty(MobChamberOutputBlock.FORMED)) {
                updated = partState.setValue(MobChamberOutputBlock.FORMED, nextFormed);
            }
            if (updated != partState) level.setBlock(part, updated, Block.UPDATE_CLIENTS);
        }
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, MultiblockMobChamberBlockEntity chamber) {
        if (!(level instanceof ServerLevel server)) return;
        if (level.getGameTime() >= chamber.nextValidationTick) {
            chamber.nextValidationTick = level.getGameTime() + 20L;
            chamber.validateNow();
        }
        Arrays.fill(chamber.processing, false);
        chamber.activeSlots = 0;
        chamber.pausedSlots = 0;
        chamber.currentStress = 0;
        chamber.currentFePerTick = 0;
        chamber.totalRequiredRpm = 0;
        chamber.availableRpm = 0;
        chamber.powerSource = RichPowerSource.NONE;
        if (!chamber.formed) {
            chamber.setRunningState(false);
            return;
        }

        boolean[] runnable = new boolean[MOB_SLOTS];
        int[] laneFe = new int[MOB_SLOTS];
        Set<net.minecraft.resources.ResourceLocation> seen = new HashSet<>();
        int aggregateFe = 0;
        int targetTicks = RichMobFarmingConfig.MOB_CHAMBER_TICKS.get();

        // Pass one validates every lane and calculates the aggregate load. No slot is granted
        // priority simply because it appears earlier in the inventory.
        for (int slot = 0; slot < MOB_SLOTS; slot++) {
            chamber.costs[slot] = 0;
            ItemStack catcher = chamber.items.get(slot);
            if (!RichMobCaptureData.isFilled(catcher)) {
                chamber.progress[slot] = 0;
                chamber.deathTicks[slot] = 0;
                chamber.pendingDrops.set(slot, null);
                continue;
            }
            if (chamber.deathTicks[slot] > 0) {
                chamber.deathTicks[slot]--;
                chamber.processing[slot] = true;
                chamber.activeSlots++;
                if (chamber.deathTicks[slot] == 0) chamber.progress[slot] = 0;
                continue;
            }
            Entity entity = RichMobCaptureData.create(catcher, level);
            if (!(entity instanceof LivingEntity living) || !MobCaptureRules.mayInsert(entity)
                    || !MobCaptureRules.mayProcess(entity)) {
                chamber.pausedSlots++;
                continue;
            }
            net.minecraft.resources.ResourceLocation typeId = RichMobCaptureData.entityTypeId(catcher);
            if (!RichMobFarmingConfig.ALLOW_IDENTICAL_MULTIBLOCK_MOBS.get() && typeId != null && !seen.add(typeId)) {
                chamber.pausedSlots++;
                continue;
            }
            // A completed lane does not kill its mob, restart, or consume power until every drop fits.
            if (chamber.progress[slot] >= targetTicks) {
                List<ItemStack> drops = chamber.pendingDrops.get(slot);
                if (drops == null) {
                    drops = generateDrops(server, living, pos);
                    chamber.pendingDrops.set(slot, drops);
                }
                if (!chamber.canFitAll(drops)) {
                    chamber.progress[slot] = targetTicks;
                    chamber.pausedSlots++;
                    continue;
                }
                chamber.pendingDrops.set(slot, null);
                chamber.insertAll(drops);
                chamber.progress[slot] = targetTicks;
                chamber.deathTicks[slot] = 20;
                chamber.processing[slot] = true;
                chamber.activeSlots++;
                chamber.cycles++;
                continue;
            }
            int cost = MobStrengthCalculator.requiredRpm(living);
            int fe = Math.max(1, (cost * RichMobFarmingConfig.FE_PER_RPM.get() + 19) / 20);
            chamber.costs[slot] = cost;
            chamber.totalRequiredRpm += cost;
            aggregateFe += fe;
            laneFe[slot] = fe;
            runnable[slot] = true;
        }

        float create = Math.abs(RichKineticApi.adjacentRpm(level, pos, Direction.DOWN));
        int createBudget = Math.round(create);
        boolean createEnough = chamber.totalRequiredRpm > 0 && createBudget >= chamber.totalRequiredRpm;
        boolean fluxEnough = chamber.totalRequiredRpm > 0 && chamber.flux.getEnergyStored() >= aggregateFe;
        if (chamber.powerMode == RichPowerMode.CREATE_ONLY) {
            if (createEnough) chamber.powerSource = RichPowerSource.CREATE;
        } else if (chamber.powerMode == RichPowerMode.FLUX_ONLY) {
            if (fluxEnough) chamber.powerSource = RichPowerSource.FLUX;
        } else if (createEnough) {
            chamber.powerSource = RichPowerSource.CREATE;
        } else if (fluxEnough) {
            chamber.powerSource = RichPowerSource.FLUX;
        }
        chamber.availableRpm = chamber.powerSource == RichPowerSource.CREATE ? createBudget
                : chamber.powerSource == RichPowerSource.FLUX ? chamber.totalRequiredRpm : 0;

        boolean allLanesPowered = chamber.powerSource != RichPowerSource.NONE;
        if (allLanesPowered && chamber.powerSource == RichPowerSource.FLUX && aggregateFe > 0)
            chamber.flux.extractEnergy(aggregateFe, false);
        int speed = Math.max(1, Math.min(16, chamber.availableRpm / Math.max(1, chamber.totalRequiredRpm)));

        // Pass two advances all runnable lanes together. If the connected power supply cannot carry
        // the full combined load, every lane waits instead of processing a slot-order-dependent subset.
        for (int slot = 0; slot < MOB_SLOTS; slot++) {
            if (!runnable[slot]) continue;
            if (!allLanesPowered) {
                chamber.pausedSlots++;
                continue;
            }
            chamber.processing[slot] = true;
            chamber.activeSlots++;
            chamber.currentStress += chamber.costs[slot];
            if (chamber.powerSource == RichPowerSource.FLUX) chamber.currentFePerTick += laneFe[slot];
            // Reaching the target marks the lane complete. Output capacity is checked on the
            // next tick before any further power is charged, preserving the visible living mob.
            chamber.progress[slot] = Math.min(targetTicks, chamber.progress[slot] + speed);
        }
        chamber.setRunningState(chamber.activeSlots > 0);
        chamber.setChanged();
        if ((level.getGameTime() & 3L) == 0L) chamber.sendClientUpdate();
    }

    private static List<ItemStack> generateDrops(ServerLevel level, LivingEntity living, BlockPos pos) {
        living.setPos(Vec3.atCenterOf(pos));
        LootParams params = new LootParams.Builder(level)
                .withParameter(LootContextParams.THIS_ENTITY, living)
                .withParameter(LootContextParams.ORIGIN, Vec3.atCenterOf(pos))
                .withParameter(LootContextParams.DAMAGE_SOURCE, level.damageSources().generic())
                .create(LootContextParamSets.ENTITY);
        LootTable table = level.getServer().reloadableRegistries().getLootTable(living.getLootTable());
        List<ItemStack> drops = new ArrayList<>(table.getRandomItems(params));
        int xp = Math.max(1, Math.min(64, Math.round(living.getMaxHealth() / 5.0F)));
        drops.add(new ItemStack(RichMobFarming.RICH_XP.get(), xp));
        return drops;
    }

    private void setRunningState(boolean running) {
        BlockState state = getBlockState();
        if (state.hasProperty(MultiblockMobChamberControllerBlock.RUNNING)
                && state.getValue(MultiblockMobChamberControllerBlock.RUNNING) != running && level != null) {
            level.setBlock(worldPosition, state.setValue(MultiblockMobChamberControllerBlock.RUNNING, running), Block.UPDATE_CLIENTS);
        }
    }

    private boolean canFitAll(List<ItemStack> drops) {
        NonNullList<ItemStack> simulation = NonNullList.withSize(OUTPUT_SLOTS, ItemStack.EMPTY);
        for (int i = 0; i < OUTPUT_SLOTS; i++) simulation.set(i, items.get(OUTPUT_START + i).copy());
        return insertInto(simulation, 0, drops, true);
    }
    private void insertAll(List<ItemStack> drops) { insertInto(items, OUTPUT_START, drops, false); sync(); }
    private static boolean insertInto(NonNullList<ItemStack> target, int offset, List<ItemStack> drops, boolean simulation) {
        int count = target.size() - offset;
        for (ItemStack drop : drops) {
            ItemStack remaining = drop.copy();
            for (int i = 0; i < count && !remaining.isEmpty(); i++) {
                ItemStack existing = target.get(offset + i);
                if (!existing.isEmpty() && ItemStack.isSameItemSameComponents(existing, remaining)) {
                    int move = Math.min(remaining.getCount(), existing.getMaxStackSize() - existing.getCount());
                    existing.grow(move); remaining.shrink(move);
                }
            }
            for (int i = 0; i < count && !remaining.isEmpty(); i++) {
                if (target.get(offset + i).isEmpty()) {
                    int move = Math.min(remaining.getCount(), remaining.getMaxStackSize());
                    target.set(offset + i, remaining.copyWithCount(move)); remaining.shrink(move);
                }
            }
            if (!remaining.isEmpty()) return false;
        }
        return true;
    }

    public ItemStack outputStack(int slot) {
        return slot < 0 || slot >= OUTPUT_SLOTS ? ItemStack.EMPTY : items.get(OUTPUT_START + slot);
    }
    public ItemStack extractOutput(int slot, int amount) { return extractOutput(slot, amount, false); }
    public ItemStack extractOutput(int slot, int amount, boolean simulate) {
        if (slot < 0 || slot >= OUTPUT_SLOTS || amount <= 0) return ItemStack.EMPTY;
        ItemStack existing = items.get(OUTPUT_START + slot);
        if (existing.isEmpty()) return ItemStack.EMPTY;
        ItemStack result = existing.copyWithCount(Math.min(amount, existing.getCount()));
        if (!simulate) {
            existing.shrink(result.getCount());
            if (existing.isEmpty()) items.set(OUTPUT_START + slot, ItemStack.EMPTY);
            sync();
        }
        return result;
    }

    private void sync() { setChanged(); sendClientUpdate(); }
    private void sendClientUpdate() { if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }

    @Override public Component getDisplayName() { return Component.translatable("container.richmobfarming.multiblock_mob_chamber"); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        return new MultiblockMobChamberMenu(id, inventory, this);
    }

    @Override public int getContainerSize() { return SIZE; }
    @Override public boolean isEmpty() { return items.stream().allMatch(ItemStack::isEmpty); }
    @Override public ItemStack getItem(int slot) { return items.get(slot); }
    @Override public ItemStack removeItem(int slot, int amount) {
        ItemStack result = ContainerHelper.removeItem(items, slot, amount);
        if (!result.isEmpty()) {
            if (slot < MOB_SLOTS) {
                progress[slot] = 0;
                deathTicks[slot] = 0;
                pendingDrops.set(slot, null);
            }
            sync();
        }
        return result;
    }
    @Override public ItemStack removeItemNoUpdate(int slot) {
        ItemStack result = ContainerHelper.takeItem(items, slot);
        if (slot < MOB_SLOTS) {
            progress[slot] = 0;
            deathTicks[slot] = 0;
            pendingDrops.set(slot, null);
        }
        return result;
    }
    @Override public void setItem(int slot, ItemStack stack) {
        items.set(slot, stack.copyWithCount(Math.min(stack.getCount(), getMaxStackSize())));
        if (slot < MOB_SLOTS) {
            progress[slot] = 0;
            deathTicks[slot] = 0;
            pendingDrops.set(slot, null);
        }
        sync();
    }
    @Override public boolean stillValid(Player player) {
        return formed && level != null && level.getBlockEntity(worldPosition) == this && player.distanceToSqr(worldPosition.getCenter()) <= 256.0D;
    }
    @Override public void clearContent() {
        for (int i = 0; i < items.size(); i++) items.set(i, ItemStack.EMPTY);
        Arrays.fill(progress, 0);
        Arrays.fill(deathTicks, 0);
        for (int slot = 0; slot < MOB_SLOTS; slot++) pendingDrops.set(slot, null);
        sync();
    }
    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= MOB_SLOTS || !RichMobCaptureData.isFilled(stack)) return false;
        Entity entity = level == null ? null : RichMobCaptureData.create(stack, level);
        if (entity == null || !MobCaptureRules.mayInsert(entity)) return false;
        if (!RichMobFarmingConfig.ALLOW_IDENTICAL_MULTIBLOCK_MOBS.get()) {
            var id = RichMobCaptureData.entityTypeId(stack);
            for (int i = 0; i < MOB_SLOTS; i++) if (i != slot && id != null && id.equals(RichMobCaptureData.entityTypeId(items.get(i)))) return false;
        }
        return true;
    }
    @Override public int[] getSlotsForFace(Direction side) {
        if (side == getBlockState().getValue(MultiblockMobChamberControllerBlock.FACING).getOpposite()) {
            int[] result = new int[MOB_SLOTS]; for (int i = 0; i < MOB_SLOTS; i++) result[i] = i; return result;
        }
        return new int[0];
    }
    @Override public boolean canPlaceItemThroughFace(int slot, ItemStack stack, @Nullable Direction side) { return canPlaceItem(slot, stack); }
    @Override public boolean canTakeItemThroughFace(int slot, ItemStack stack, Direction side) { return false; }

    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        ContainerHelper.saveAllItems(tag, items, registries);
        tag.putIntArray("Progress", progress);
        tag.putIntArray("Costs", costs);
        tag.putIntArray("DeathTicks", deathTicks);
        int[] processingData = new int[MOB_SLOTS];
        for (int i = 0; i < MOB_SLOTS; i++) processingData[i] = processing[i] ? 1 : 0;
        tag.putIntArray("Processing", processingData);
        ListTag pendingDropData = new ListTag();
        for (int slot = 0; slot < MOB_SLOTS; slot++) {
            List<ItemStack> drops = pendingDrops.get(slot);
            if (drops == null || drops.isEmpty()) continue;
            CompoundTag lane = new CompoundTag();
            lane.putInt("Slot", slot);
            ListTag stacks = new ListTag();
            for (ItemStack drop : drops) if (!drop.isEmpty()) stacks.add(drop.save(registries));
            if (!stacks.isEmpty()) {
                lane.put("Drops", stacks);
                pendingDropData.add(lane);
            }
        }
        if (!pendingDropData.isEmpty()) tag.put("PendingDrops", pendingDropData);
        tag.putInt("PowerMode", powerMode.ordinal());
        tag.putInt("Flux", flux.getEnergyStored());
        tag.putInt("Cycles", cycles);
        tag.putBoolean("Formed", formed);
        tag.putInt("ValidationCode", validationCode);
        tag.putInt("AvailableRpm", availableRpm);
        tag.putInt("TotalRequiredRpm", totalRequiredRpm);
        tag.putInt("CurrentStress", currentStress);
        tag.putInt("CurrentFePerTick", currentFePerTick);
        tag.putInt("ActiveSlots", activeSlots);
        tag.putInt("PausedSlots", pausedSlots);
        tag.putInt("PowerSource", powerSource.ordinal());
        if (outputPos != null) tag.putLong("OutputPos", outputPos.asLong());
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        ContainerHelper.loadAllItems(tag, items, registries);
        int[] savedProgress = tag.getIntArray("Progress");
        System.arraycopy(savedProgress, 0, progress, 0, Math.min(progress.length, savedProgress.length));
        int[] savedCosts = tag.getIntArray("Costs");
        System.arraycopy(savedCosts, 0, costs, 0, Math.min(costs.length, savedCosts.length));
        int[] savedDeath = tag.getIntArray("DeathTicks");
        System.arraycopy(savedDeath, 0, deathTicks, 0, Math.min(deathTicks.length, savedDeath.length));
        int[] savedProcessing = tag.getIntArray("Processing");
        for (int i = 0; i < Math.min(processing.length, savedProcessing.length); i++) processing[i] = savedProcessing[i] != 0;
        for (int slot = 0; slot < MOB_SLOTS; slot++) pendingDrops.set(slot, null);
        ListTag pendingDropData = tag.getList("PendingDrops", Tag.TAG_COMPOUND);
        for (int i = 0; i < pendingDropData.size(); i++) {
            CompoundTag lane = pendingDropData.getCompound(i);
            int slot = lane.getInt("Slot");
            if (slot < 0 || slot >= MOB_SLOTS) continue;
            ListTag stacks = lane.getList("Drops", Tag.TAG_COMPOUND);
            List<ItemStack> drops = new ArrayList<>();
            for (int j = 0; j < stacks.size(); j++) {
                ItemStack drop = ItemStack.parseOptional(registries, stacks.getCompound(j));
                if (!drop.isEmpty()) drops.add(drop);
            }
            if (!drops.isEmpty()) pendingDrops.set(slot, drops);
        }
        powerMode = RichPowerMode.byOrdinal(tag.getInt("PowerMode"));
        flux.setEnergyStored(tag.getInt("Flux"));
        cycles = tag.getInt("Cycles");
        formed = tag.getBoolean("Formed");
        validationCode = tag.getInt("ValidationCode");
        availableRpm = tag.getInt("AvailableRpm");
        totalRequiredRpm = tag.getInt("TotalRequiredRpm");
        currentStress = tag.getInt("CurrentStress");
        currentFePerTick = tag.getInt("CurrentFePerTick");
        activeSlots = tag.getInt("ActiveSlots");
        pausedSlots = tag.getInt("PausedSlots");
        powerSource = RichPowerSource.byOrdinal(tag.getInt("PowerSource"));
        outputPos = tag.contains("OutputPos") ? BlockPos.of(tag.getLong("OutputPos")) : null;
    }
    @Nullable @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) { return saveWithoutMetadata(registries); }
}
