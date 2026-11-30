package com.taczassembler.blockentity;

import com.taczassembler.block.PressBlock;
import com.taczassembler.blockentity.PressControls.Face;
import com.taczassembler.blockentity.PressControls.Mode;
import com.taczassembler.blockentity.PressControls.Redstone;
import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.client.sound.PressSounds;
import com.taczassembler.config.CommonConfig;
import com.taczassembler.crafting.AmmoBoxes;
import com.taczassembler.crafting.AmmoCosts;
import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.crafting.BatchSettings;
import com.taczassembler.crafting.InputAllocation;
import com.taczassembler.energy.PressEnergy;
import com.taczassembler.inventory.PressInventory;
import com.taczassembler.inventory.PressPorts;
import com.taczassembler.item.BlueprintItem;
import com.taczassembler.menu.PressMenu;
import com.taczassembler.registry.ModContent;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.util.Mth;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;
import software.bernie.geckolib.animatable.GeoBlockEntity;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

import static com.taczassembler.inventory.PressInventory.*;

public final class PressBlockEntity extends BlockEntity implements MenuProvider, GeoBlockEntity, Clearable {
    public static final int STOCK_STEP = 64;
    public static final int STOCK_MAX = 100_000;
    private static final int DEFAULT_MODES = new PressPorts(new PressInventory(() -> {})).packedModes();
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);
    private final AABB renderBounds;
    private final PressEnergy buffer = new PressEnergy(
            () -> level == null ? 0L : level.getGameTime(), this::setChanged);
    private LazyOptional<IEnergyStorage> energy = LazyOptional.of(() -> buffer);
    private final PressInventory inventory = new PressInventory(this::setChanged,
            () -> level == null ? null : level.getRecipeManager());
    private final PressPorts ports = new PressPorts(inventory);
    private Redstone redstone = Redstone.ALWAYS;
    private boolean autoPush = true;
    private boolean autoPull;
    private boolean missingReceiver;
    private int stockLimit;
    private int stockCount;
    private int lastSignal = -1;
    private long keepForDropTick = Long.MIN_VALUE;
    private boolean keptItemsTransferred;
    private boolean stockStale = true;
    private ItemStack stockTarget = ItemStack.EMPTY;

    private Status status = Status.IDLE;
    private int missingIngredient = -1;
    private int missingCount;
    private ItemStack recipeOutput = ItemStack.EMPTY;
    private int progress;
    private ResourceLocation batchAmmo;
    private ResourceLocation batchRecipe;
    private BatchSettings batchSettings;
    private int batchSignature;
    private boolean unsignedBatch;
    private int currentDraw;
    private int plannedBatches = 1;
    private int cachedChoice = 1;
    @Nullable
    private ChoiceKey cachedChoiceKey;

    /** Everything a Parallel run choice depends on besides the inputs themselves. */
    private record ChoiceKey(int version, int signature, int generation, int most, int capacity,
                             int baseTicks, int baseEnergy, int speedPercent, int efficiencyPercent, int speed,
                             int efficiency) {}
    @Nullable
    private InputAllocation cachedAllocation;
    private int cachedVersion = -1;
    private int cachedSignature;
    private int cachedGeneration;
    private int cachedBatches;
    private boolean powered;
    private boolean lastSentPowered;
    private boolean lastSentMuffled;
    private boolean muffled;
    /** Batches finished since load; the client plays the done sound when the synced count rises. */
    private int completedBatches;
    private int seenCompleted = -1;
    private Status lastSentStatus;
    private int lastSentProgress;
    private int lastSentTicks;
    private int lastSentCycle;
    private int lastSentFill;
    private int batchCycle;
    private int lastSentModes;
    private ItemStack lastSentOutput = ItemStack.EMPTY;
    private int syncedProgress;
    private int syncedTicks = 40;
    private int syncedFill;
    private long visualUpdateTime;
    private ItemStack chamberItem = ItemStack.EMPTY;

    public PressBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.MASTER.get(), pos, state);
        renderBounds = new AABB(pos, pos.offset(1, 2, 1));
    }

    @Override
    public AABB getRenderBoundingBox() {
        return renderBounds;
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {
        PressAnimation.register(this, controllers);
    }

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animations;
    }

    @Override
    public double getBoneResetTime() {
        return 0;
    }

    /** Client side only: machine sounds. */
    public static void clientTick(PressBlockEntity machine) {
        PressSounds.tick(machine);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PressBlockEntity machine) {
        if ((machine.autoPush || machine.autoPull) && level.getGameTime() % CommonConfig.TRANSFER_INTERVAL.get() == 0) {
            machine.missingReceiver = machine.ports.transfer(level, pos, machine.facing(), machine.autoPush, machine.autoPull,
                    machine::pullBatches);
        }
        Status previous = machine.status;
        machine.status = machine.processBatch();
        machine.fillBoxes();
        if (previous != machine.status || machine.status != Status.WORKING
                || level.getGameTime() % 4 == 0 || machine.progress == 0) {
            machine.syncRenderer();
        }
        int signal = machine.comparatorSignal();
        if (signal != machine.lastSignal) {
            machine.lastSignal = signal;
            level.updateNeighbourForOutputSignal(pos, state.getBlock());
            level.updateNeighbourForOutputSignal(pos.above(), state.getBlock());
        }
    }

    private Status processBatch() {
        currentDraw = 0;
        missingIngredient = -1;
        missingCount = 0;
        plannedBatches = 1;
        ItemStack template = inventory.getStackInSlot(TEMPLATE);
        ResourceLocation id = BlueprintItem.ammoId(template);
        GunSmithTableRecipe recipe = AmmoRecipes.find(level.getRecipeManager(), id);
        int signature = recipe == null ? 0 : AmmoRecipes.signature(level.getRecipeManager(), recipe);
        if (unsignedBatch) {
            // Saved by an older build: keep the progress if the same recipe is still selected.
            batchSignature = signature;
            unsignedBatch = false;
        }
        if (batchSettings != null && (!batchAmmo.equals(id) || recipe == null || !batchRecipe.equals(recipe.getId())
                || batchSignature != signature)) {
            clearBatch();
        }
        recipeOutput = recipe == null ? ItemStack.EMPTY : recipe.getOutput();
        // Recount after loading, a limit change or a new target, and otherwise every scan interval.
        if (stockLimit > 0 && (stockStale || !ItemStack.isSameItemSameTags(stockTarget, recipeOutput)
                || level.getGameTime() % CommonConfig.STOCK_SCAN_INTERVAL.get() == 0)) {
            stockCount = countStock();
            stockTarget = recipeOutput.copyWithCount(1);
            stockStale = false;
        }
        if (template.isEmpty()) {
            return Status.NO_TEMPLATE;
        }
        if (BlueprintItem.isBlank(template)) {
            return imprintSlot() < 0 && hasOversizedSample() ? Status.BATCH_TOO_LARGE : Status.BLUEPRINT;
        }
        if (recipe == null) {
            return Status.UNKNOWN_AMMO;
        }
        if (redstone != Redstone.ALWAYS
                && !redstone.allows(level.hasNeighborSignal(worldPosition) || level.hasNeighborSignal(worldPosition.above()))) {
            return Status.REDSTONE_PAUSED;
        }
        if (!inventory.canEverHold(recipeOutput)) {
            return Status.BATCH_TOO_LARGE;
        }
        // A parallel run in progress needs every one of its batches' inputs and output room.
        int batches = batchSettings == null ? 1 : batchSettings.batches();
        InputAllocation allocation = allocation(recipe, signature, batches);
        missingIngredient = allocation.firstMissing();
        if (missingIngredient >= 0) {
            missingCount = allocation.missing()[missingIngredient];
            return Status.MISSING_INPUTS;
        }
        if (!inventory.fitsOutput(times(recipeOutput, batches))) {
            return Status.OUTPUT_FULL;
        }
        if (batchSettings == null) {
            if (stockLimit > 0 && stockCount >= stockLimit) {
                return Status.STOCK_FULL;
            }
            batches = chooseBatches(recipe, signature);
        }
        plannedBatches = batches;
        BatchSettings settings = settings();
        if (settings.maxTickCost() > buffer.getMaxEnergyStored()) {
            return Status.BUFFER_TOO_SMALL;
        }
        // Verify against the live inventory before the final debit, so a stale plan can't drain FE.
        InputAllocation finalPlan = null;
        if (progress + 1 >= settings.ticks()) {
            finalPlan = InputAllocation.plan(inventory.inputs(), recipe.getInputs(), batches);
            if (finalPlan.firstMissing() >= 0) {
                cachedAllocation = null;
                missingIngredient = finalPlan.firstMissing();
                missingCount = finalPlan.missing()[missingIngredient];
                return Status.MISSING_INPUTS;
            }
        }
        int cost = settings.costAt(progress);
        if (buffer.getEnergyStored() == 0 || !buffer.spend(cost)) {
            return Status.NO_POWER;
        }
        currentDraw = cost;
        if (batchSettings == null) {
            batchSettings = settings;
            batchAmmo = id;
            batchRecipe = recipe.getId();
            batchSignature = signature;
        }
        if (++progress >= settings.ticks() && finalPlan != null) {
            for (int slot = INPUT; slot < OUTPUT; slot++) {
                inventory.consume(slot, finalPlan.consumed()[slot - INPUT]);
            }
            inventory.addOutput(times(recipeOutput, batches));
            stockCount += recipeOutput.getCount() * batches;
            completedBatches++;
            clearBatch();
        }
        setChanged();
        return Status.WORKING;
    }

    /** The ingredient plan for the current inputs, recomputed only when the inputs or the recipe change. */
    private InputAllocation allocation(GunSmithTableRecipe recipe, int signature, int batches) {
        int generation = AmmoRecipes.generation();
        if (cachedAllocation == null || cachedVersion != inventory.version() || cachedSignature != signature
                || cachedGeneration != generation || cachedBatches != batches) {
            cachedAllocation = InputAllocation.plan(inventory.inputs(), recipe.getInputs(), batches);
            cachedVersion = inventory.version();
            cachedSignature = signature;
            cachedGeneration = generation;
            cachedBatches = batches;
        }
        return cachedAllocation;
    }

    /**
     * How many batches the next run makes: as many as the Parallel upgrades allow, the inputs cover and the
     * output slots can hold, without overshooting the stock limit by more than one batch.
     */
    private int chooseBatches(GunSmithTableRecipe recipe, int signature) {
        int most = 1 + inventory.getStackInSlot(PARALLEL).getCount();
        if (most <= 1) {
            return 1;
        }
        int yield = Math.max(1, recipe.getOutput().getCount());
        if (stockLimit > 0) {
            most = Math.min(most, Math.max(1, Mth.positiveCeilDiv(stockLimit - stockCount, yield)));
        }
        int capacity = buffer.getMaxEnergyStored();
        BatchSettings base = AmmoCosts.base(recipe);
        int speed = inventory.getStackInSlot(SPEED).getCount();
        int efficiency = inventory.getStackInSlot(EFFICIENCY).getCount();
        ChoiceKey key = new ChoiceKey(inventory.version(), signature, AmmoRecipes.generation(), most, capacity,
                base.ticks(), base.energy(), CommonConfig.SPEED_REDUCTION.get(), CommonConfig.EFFICIENCY_REDUCTION.get(),
                speed, efficiency);
        if (key.equals(cachedChoiceKey)) {
            return cachedChoice;
        }
        int choice = 1;
        for (int batches = most; batches > 1; batches--) {
            // Skip runs the buffer can't feed per tick, or whose exact total FE doesn't fit an int.
            if (BatchSettings.totalEnergy(base, efficiency, batches) > Integer.MAX_VALUE
                    || BatchSettings.configured(base, speed, efficiency, batches).maxTickCost() > capacity) {
                continue;
            }
            if (inventory.fitsOutput(times(recipe.getOutput(), batches))
                    && InputAllocation.plan(inventory.inputs(), recipe.getInputs(), batches).firstMissing() < 0) {
                choice = batches;
                break;
            }
        }
        cachedChoiceKey = key;
        cachedChoice = choice;
        return choice;
    }

    private static ItemStack times(ItemStack output, int batches) {
        return batches == 1 ? output : output.copyWithCount(output.getCount() * batches);
    }

    /** Matching ammo in the output slots and in every inventory on an Out or Both face. */
    private int countStock() {
        if (recipeOutput.isEmpty()) {
            return 0;
        }
        long count = 0;
        for (int slot : new int[] {OUTPUT, OUTPUT + 1, OUTPUT + 2, BOX_IN, BOX_OUT}) {
            count += AmmoBoxes.rounds(inventory.getStackInSlot(slot), recipeOutput);
        }
        count += ports.countStored(level, worldPosition, facing(), recipeOutput);
        return (int) Math.min(Integer.MAX_VALUE, count);
    }

    /** 0 with an empty output buffer, otherwise 1-15 by how full the three output slots are. */
    public int comparatorSignal() {
        float used = 0;
        boolean any = false;
        for (int slot = OUTPUT; slot < SPEED; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                any = true;
                used += (float) stack.getCount() / Math.min(inventory.getSlotLimit(slot), stack.getMaxStackSize());
            }
        }
        return any ? 1 + Mth.floor(14 * Math.min(1, used / OUTPUT_COUNT)) : 0;
    }

    /**
     * Auto-input: tops the rack up to one, then two, complete batches. Each pass takes everything a batch
     * is missing or nothing at all, so two machines sharing a chest can't each grab half a batch, and
     * ingredient variants are counted through the same allocation the crafting uses.
     */
    private void pullBatches(List<IItemHandler> sources) {
        pullBox(sources);
        GunSmithTableRecipe recipe = level == null ? null
                : AmmoRecipes.find(level.getRecipeManager(), BlueprintItem.ammoId(inventory.getStackInSlot(TEMPLATE)));
        if (recipe == null) {
            return;
        }
        int perRun = 1 + inventory.getStackInSlot(PARALLEL).getCount();
        for (int batches = 1; batches <= 2 * perRun; batches++) {
            int[] missing = InputAllocation.plan(inventory.inputs(), recipe.getInputs(), batches).missing();
            if (Arrays.stream(missing).anyMatch(count -> count > 0)) {
                pullAll(sources, recipe.getInputs(), missing);
                return;
            }
        }
    }

    /** With an empty box slot, auto-input fetches one box the machine can fill. */
    private void pullBox(List<IItemHandler> sources) {
        if (!inventory.getStackInSlot(BOX_IN).isEmpty()) {
            return;
        }
        for (IItemHandler source : sources) {
            for (int slot = 0; slot < source.getSlots(); slot++) {
                ItemStack stored = source.getStackInSlot(slot);
                if (inventory.isItemValid(BOX_IN, stored) && !AmmoBoxes.full(stored)) {
                    ItemStack box = source.extractItem(slot, 1, false);
                    if (!box.isEmpty()) {
                        inventory.setStackInSlot(BOX_IN, box);
                        return;
                    }
                }
            }
        }
    }

    /**
     * Box column: moves finished rounds from the output slots into the box in the box slot, and a full box
     * down to the filled-box slot once it is free. Rounds that don't fit stay in the output slots.
     */
    private void fillBoxes() {
        ItemStack box = inventory.getStackInSlot(BOX_IN);
        if (!AmmoBoxes.isBox(box)) {
            return;
        }
        if (!AmmoBoxes.full(box)) {
            ItemStack filling = box.copy();
            boolean moved = false;
            for (int slot = OUTPUT; slot < OUTPUT + OUTPUT_COUNT; slot++) {
                ItemStack rounds = inventory.getStackInSlot(slot);
                ResourceLocation ammo = AmmoRecipes.ammoId(rounds);
                int taken = ammo == null ? 0 : AmmoBoxes.fill(filling, ammo, rounds.getCount());
                if (taken > 0) {
                    inventory.consume(slot, taken);
                    moved = true;
                }
            }
            if (moved) {
                inventory.setStackInSlot(BOX_IN, filling);
                box = filling;
            }
        }
        if (AmmoBoxes.full(box) && inventory.getStackInSlot(BOX_OUT).isEmpty()) {
            inventory.setStackInSlot(BOX_OUT, box);
            inventory.setStackInSlot(BOX_IN, ItemStack.EMPTY);
        }
    }

    /** How full the box being filled is, in thousandths (for the console's down arrow). */
    public int boxFill() {
        ItemStack box = inventory.getStackInSlot(BOX_IN);
        ResourceLocation ammo = AmmoBoxes.ammo(box);
        if (ammo == null) {
            return 0;
        }
        int capacity = AmmoBoxes.capacity(box, ammo);
        return capacity <= 0 ? 0 : (int) Math.min(1000, 1000L * AmmoBoxes.count(box) / capacity);
    }

    private record Take(IItemHandler source, int slot, int count) {}

    private void pullAll(List<IItemHandler> sources, List<GunSmithTableIngredient> ingredients, int[] missing) {
        List<Take> takes = new ArrayList<>();
        Map<IItemHandler, Map<Integer, Integer>> reserved = new IdentityHashMap<>();
        List<ItemStack> rack = new ArrayList<>();
        for (ItemStack held : inventory.inputs()) {
            rack.add(held.copy());
        }
        for (int ingredient = 0; ingredient < ingredients.size(); ingredient++) {
            int need = missing[ingredient];
            var matcher = ingredients.get(ingredient).getIngredient();
            for (IItemHandler source : sources) {
                Map<Integer, Integer> used = reserved.computeIfAbsent(source, ignored -> new HashMap<>());
                for (int slot = 0; slot < source.getSlots() && need > 0; slot++) {
                    ItemStack stored = source.getStackInSlot(slot);
                    if (stored.isEmpty() || !matcher.test(stored)) {
                        continue;
                    }
                    int already = used.getOrDefault(slot, 0);
                    int available = source.extractItem(slot, already + need, true).getCount() - already;
                    int take = fitIntoRack(rack, stored, Math.min(need, available));
                    if (take > 0) {
                        takes.add(new Take(source, slot, take));
                        used.put(slot, already + take);
                        need -= take;
                    }
                }
            }
            if (need > 0) {
                return;                          // can't complete the batch: take nothing
            }
        }
        for (Take take : takes) {
            ItemStack moved = take.source().extractItem(take.slot(), take.count(), false);
            for (int slot = INPUT; slot < OUTPUT && !moved.isEmpty(); slot++) {
                moved = inventory.insertItem(slot, moved, false);
            }
            if (!moved.isEmpty()) {
                moved = ItemHandlerHelper.insertItemStacked(take.source(), moved, false);
                if (!moved.isEmpty()) {
                    Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY() + 1, worldPosition.getZ(), moved);
                }
            }
        }
    }

    /** Simulates adding up to {@code count} of {@code stack} to a copy of the rack; returns how many fit. */
    private static int fitIntoRack(List<ItemStack> rack, ItemStack stack, int count) {
        int left = count;
        for (int slot = 0; slot < rack.size() && left > 0; slot++) {
            ItemStack held = rack.get(slot);
            if (!held.isEmpty() && ItemStack.isSameItemSameTags(held, stack)) {
                int room = Math.max(0, Math.min(64, held.getMaxStackSize()) - held.getCount());
                int added = Math.min(room, left);
                held.grow(added);
                left -= added;
            }
        }
        for (int slot = 0; slot < rack.size() && left > 0; slot++) {
            if (rack.get(slot).isEmpty()) {
                int added = Math.min(Math.min(64, stack.getMaxStackSize()), left);
                rack.set(slot, stack.copyWithCount(added));
                left -= added;
            }
        }
        return count - left;
    }

    private void clearBatch() {
        progress = 0;
        batchCycle++;
        batchSettings = null;
        batchAmmo = null;
        batchRecipe = null;
        setChanged();
    }

    public boolean canImprint() {
        return imprintSlot() >= 0;
    }

    private int imprintSlot() {
        if (level == null || level.isClientSide || !BlueprintItem.isBlank(inventory.getStackInSlot(TEMPLATE))) {
            return -1;
        }
        for (int slot = INPUT; slot < OUTPUT; slot++) {
            ResourceLocation id = AmmoRecipes.ammoId(inventory.getStackInSlot(slot));
            GunSmithTableRecipe recipe = AmmoRecipes.find(level.getRecipeManager(), id);
            // Don't spend a sample on ammo whose batch can never fit in the output slots.
            if (recipe != null && inventory.canEverHold(recipe.getOutput())) {
                return slot;
            }
        }
        return -1;
    }

    private boolean hasOversizedSample() {
        for (int slot = INPUT; slot < OUTPUT; slot++) {
            GunSmithTableRecipe recipe = AmmoRecipes.find(level.getRecipeManager(),
                    AmmoRecipes.ammoId(inventory.getStackInSlot(slot)));
            if (recipe != null && !inventory.canEverHold(recipe.getOutput())) {
                return true;
            }
        }
        return false;
    }

    public boolean imprint() {
        int slot = imprintSlot();
        if (slot < 0) {
            return false;
        }
        ResourceLocation id = AmmoRecipes.ammoId(inventory.extractItem(slot, 1, false));
        ItemStack template = inventory.getStackInSlot(TEMPLATE).copy();
        BlueprintItem.imprint(template, id);
        inventory.setStackInSlot(TEMPLATE, template);
        return true;
    }

    public void dropInventory() {
        // A player harvest rolled the cabinet's loot just before this removal. If that cabinet took the
        // template and upgrades, they stay out of the spill; otherwise (no cabinet, doTileDrops off) they drop.
        boolean kept = harvesting() && keptItemsTransferred;
        for (int slot = 0; slot < COUNT; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
            if (!(kept && keptWithMachine(slot))) {
                Containers.dropItemStack(level, worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), stack);
            }
        }
    }

    private boolean harvesting() {
        return level != null && level.getGameTime() == keepForDropTick;
    }

    private static boolean keptWithMachine(int slot) {
        return slot == TEMPLATE || PressInventory.isUpgrade(slot);
    }

    /** Called when a player harvests either half, just before the block is removed. */
    public void keepForDrop() {
        keepForDropTick = level == null ? Long.MIN_VALUE : level.getGameTime();
    }

    /**
     * Stores the charge and settings in a dropped Ammunition Press item, plus the template and upgrades when a player
     * harvested the machine and the item will actually spawn ({@code spawns}). Only one item ever takes the
     * template and upgrades. A machine with nothing worth keeping drops a plain, stackable item.
     */
    public void saveToItem(ItemStack stack, boolean spawns) {
        boolean withItems = harvesting() && spawns && !keptItemsTransferred;
        CompoundTag tag = new CompoundTag();
        PressInventory kept = new PressInventory(() -> {});
        boolean hasItems = false;
        if (withItems) {
            for (int slot = 0; slot < COUNT; slot++) {
                if (keptWithMachine(slot) && !inventory.getStackInSlot(slot).isEmpty()) {
                    kept.setStackInSlot(slot, inventory.getStackInSlot(slot).copy());
                    hasItems = true;
                }
            }
            keptItemsTransferred = true;
        }
        boolean defaults = buffer.getEnergyStored() == 0 && !hasItems && sideModes() == DEFAULT_MODES
                && redstone == Redstone.ALWAYS && autoPush && !autoPull && stockLimit == 0;
        if (defaults) {
            return;
        }
        tag.putInt("Energy", buffer.getEnergyStored());
        tag.putInt("SideModes", sideModes());
        tag.putInt("Redstone", redstone.ordinal());
        tag.putBoolean("AutoPush", autoPush);
        tag.putBoolean("AutoPull", autoPull);
        tag.putInt("StockLimit", stockLimit);
        if (hasItems) {
            tag.put("Inventory", kept.serializeNBT());
        }
        BlockItem.setBlockEntityData(stack, ModContent.MASTER.get(), tag);
    }

    /** Called by commands that move or replace the block; empties the machine without dropping anything. */
    @Override
    public void clearContent() {
        for (int slot = 0; slot < COUNT; slot++) {
            inventory.setStackInSlot(slot, ItemStack.EMPTY);
        }
    }

    public PressInventory inventory() {
        return inventory;
    }

    public int energyStored() {
        return buffer.getEnergyStored();
    }

    public int energyCapacity() {
        return buffer.getMaxEnergyStored();
    }

    /** The run in progress, or what the next run would cost with the current recipe and upgrades. */
    public BatchSettings settings() {
        if (batchSettings != null) {
            return batchSettings;
        }
        GunSmithTableRecipe recipe = level == null ? null
                : AmmoRecipes.find(level.getRecipeManager(), BlueprintItem.ammoId(inventory.getStackInSlot(TEMPLATE)));
        return BatchSettings.configured(AmmoCosts.base(recipe),
                inventory.getStackInSlot(SPEED).getCount(), inventory.getStackInSlot(EFFICIENCY).getCount(),
                plannedBatches);
    }

    public int maxBatches() {
        return 1 + inventory.getStackInSlot(PARALLEL).getCount();
    }

    public int stockLimit() {
        return stockLimit;
    }

    public int stockCount() {
        return stockCount;
    }

    public void adjustStockLimit(int delta) {
        int next = (int) Math.max(0, Math.min(STOCK_MAX, (long) stockLimit + delta));
        if (next == stockLimit) {
            return;                               // already at the bound: no recount
        }
        stockLimit = next;
        stockStale = true;                        // recounted once on the next tick, however many clicks arrive
        if (stockLimit == 0) {
            stockCount = 0;
        }
        setChanged();
    }

    public ItemStack recipeOutput() {
        return recipeOutput;
    }

    /** Client side: whether a Muffler Upgrade silences the stamping sounds. */
    public boolean muffled() {
        return muffled;
    }

    public Status status() {
        return status;
    }

    public int progress() {
        return progress;
    }

    public int missingIngredient() {
        return missingIngredient;
    }

    public int missingCount() {
        return missingCount;
    }

    public int currentDraw() {
        return currentDraw;
    }

    public Mode mode(Face face) {
        return ports.mode(face);
    }

    public int animationCycle() {
        return batchCycle;
    }

    public int animationTicks() {
        return syncedTicks;
    }

    public boolean hasHeldProgress() {
        return syncedProgress > 0;
    }

    public float animationProgress(float partialTick) {
        float elapsed = status == Status.WORKING && level != null
                ? Math.max(0, Math.min(4, level.getGameTime() - visualUpdateTime + partialTick)) : 0;
        return Math.min((syncedProgress + elapsed) / syncedTicks, 0.9999F);
    }

    /** Client side: whether the machine has any stored energy (lamps stay dark without it). */
    public boolean powered() {
        return powered;
    }

    public ItemStack chamberItem() {
        return chamberItem;
    }

    public int visibleOutputRows() {
        return syncedFill;
    }

    private int outputRows() {
        float usedSlots = 0;
        for (int slot = OUTPUT; slot < SPEED; slot++) {
            ItemStack stack = inventory.getStackInSlot(slot);
            if (!stack.isEmpty()) {
                usedSlots += (float) stack.getCount() / Math.min(inventory.getSlotLimit(slot), stack.getMaxStackSize());
            }
        }
        return Math.min(5, (int) Math.ceil(5 * usedSlots / OUTPUT_COUNT));
    }

    public Direction facing() {
        return getBlockState().getValue(PressBlock.FACING);
    }

    public int sideModes() {
        return ports.packedModes();
    }

    public Redstone redstone() {
        return redstone;
    }

    public boolean autoPush() {
        return autoPush;
    }

    public boolean autoPull() {
        return autoPull;
    }

    public boolean missingReceiver() {
        return missingReceiver;
    }

    /** The settings a Settings Card copies: sides, redstone, auto input/output and the stock limit. */
    public CompoundTag writeSettings() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("SideModes", sideModes());
        tag.putInt("Redstone", redstone.ordinal());
        tag.putBoolean("AutoPush", autoPush);
        tag.putBoolean("AutoPull", autoPull);
        tag.putInt("StockLimit", stockLimit);
        return tag;
    }

    public void applySettings(CompoundTag tag) {
        ports.loadModes(tag.getInt("SideModes"));
        redstone = Redstone.values()[Math.floorMod(tag.getInt("Redstone"), Redstone.values().length)];
        autoPush = tag.getBoolean("AutoPush");
        autoPull = tag.getBoolean("AutoPull");
        stockLimit = Mth.clamp(tag.getInt("StockLimit"), 0, STOCK_MAX);
        stockStale = true;
        missingReceiver = false;
        setChanged();
        syncRenderer();
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighborsAt(worldPosition.above(), getBlockState().getBlock());
    }

    /** How many of this upgrade are installed. */
    public int upgradeCount(ItemStack upgrade) {
        for (int slot = SPEED; slot < UPGRADE_END; slot++) {
            if (inventory.isItemValid(slot, upgrade)) {
                return inventory.getStackInSlot(slot).getCount();
            }
        }
        return 0;
    }

    /** Puts up to {@code max} of an upgrade stack into its slot; returns how many went in. */
    public int installUpgrade(ItemStack upgrade, int max) {
        for (int slot = SPEED; slot < UPGRADE_END; slot++) {
            if (inventory.isItemValid(slot, upgrade)) {
                ItemStack offered = upgrade.copyWithCount(Math.min(max, upgrade.getCount()));
                return offered.getCount() - inventory.insertItem(slot, offered, false).getCount();
            }
        }
        return 0;
    }

    public void cycleMode(Face face) {
        cycleMode(face, 1);
    }

    public void cycleMode(Face face, int direction) {
        Mode[] modes = Mode.values();
        ports.setMode(face, modes[Math.floorMod(ports.mode(face).ordinal() + direction, modes.length)]);
        missingReceiver = false;
        stockStale = true;                        // a face may have gained or lost access to stocked ammo
        setChanged();
        syncRenderer();
        level.updateNeighborsAt(worldPosition, getBlockState().getBlock());
        level.updateNeighborsAt(worldPosition.above(), getBlockState().getBlock());
    }

    public void cycleRedstone() {
        Redstone[] modes = Redstone.values();
        setRedstone(modes[(redstone.ordinal() + 1) % modes.length]);
    }

    public void setRedstone(Redstone mode) {
        redstone = mode;
        setChanged();
    }

    public void toggleAutoPush() {
        autoPush = !autoPush;
        missingReceiver = false;
        setChanged();
    }

    public void toggleAutoPull() {
        autoPull = !autoPull;
        setChanged();
    }

    @Override
    public Component getDisplayName() {
        return Component.translatable("block.tacz_assembler.ammunition_press");
    }

    @Override
    public PressMenu createMenu(int id, Inventory playerInventory, Player player) {
        return new PressMenu(id, playerInventory, this);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (!isRemoved()) {
            if (capability == ForgeCapabilities.ENERGY) {
                return energy.cast();
            }
            if (capability == ForgeCapabilities.ITEM_HANDLER) {
                return itemCapability(side, false).cast();
            }
        }
        return super.getCapability(capability, side);
    }

    public LazyOptional<IItemHandler> itemCapability(@Nullable Direction side, boolean upper) {
        return isRemoved() ? LazyOptional.empty() : ports.capability(facing(), side, upper);
    }

    @Override
    public void setBlockState(BlockState state) {
        Direction oldFacing = facing();
        super.setBlockState(state);
        if (oldFacing != facing()) {
            ports.invalidate();
        }
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        energy.invalidate();
        ports.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        energy = LazyOptional.of(() -> buffer);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        tag.putInt("Energy", buffer.getEnergyStored());
        tag.put("Inventory", inventory.serializeNBT());
        tag.putInt("SideModes", sideModes());
        tag.putInt("Redstone", redstone.ordinal());
        tag.putBoolean("AutoPush", autoPush);
        tag.putBoolean("AutoPull", autoPull);
        tag.putInt("StockLimit", stockLimit);
        if (batchSettings != null) {
            tag.putString("BatchAmmo", batchAmmo.toString());
            tag.putString("BatchRecipe", batchRecipe.toString());
            tag.putInt("Progress", progress);
            tag.putInt("BatchTicks", batchSettings.ticks());
            tag.putInt("BatchEnergy", batchSettings.energy());
            tag.putInt("BatchSignature", batchSignature);
            tag.putInt("BatchCount", batchSettings.batches());
        }
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        buffer.load(tag.getInt("Energy"));
        inventory.deserializeNBT(tag.getCompound("Inventory"));
        if (tag.contains("SideModes")) {
            ports.loadModes(tag.getInt("SideModes"));
        }
        int redstoneId = tag.getInt("Redstone");
        redstone = Redstone.values()[Math.floorMod(redstoneId, Redstone.values().length)];
        autoPush = !tag.contains("AutoPush") || tag.getBoolean("AutoPush");
        autoPull = tag.getBoolean("AutoPull");
        stockLimit = Mth.clamp(tag.getInt("StockLimit"), 0, STOCK_MAX);
        stockStale = true;
        progress = 0;
        batchSettings = null;
        batchAmmo = ResourceLocation.tryParse(tag.getString("BatchAmmo"));
        batchRecipe = ResourceLocation.tryParse(tag.getString("BatchRecipe"));
        int savedProgress = tag.getInt("Progress");
        int ticks = tag.getInt("BatchTicks");
        if (batchAmmo != null && batchRecipe != null && savedProgress > 0 && savedProgress < ticks && ticks >= 5) {
            batchSettings = new BatchSettings(ticks, Math.max(1, tag.getInt("BatchEnergy")),
                    Math.max(1, tag.getInt("BatchCount")));
            batchSignature = tag.getInt("BatchSignature");
            unsignedBatch = !tag.contains("BatchSignature");
            progress = savedProgress;
        }
    }

    @Override
    public CompoundTag getUpdateTag() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Status", status.ordinal());
        int ticks = settings().ticks();
        tag.putFloat("Progress", (float) progress / ticks);
        tag.putInt("ProgressTicks", progress);
        tag.putInt("Duration", ticks);
        tag.putInt("Cycle", batchCycle);
        tag.putInt("OutputRows", outputRows());
        tag.putBoolean("Working", status == Status.WORKING);
        tag.putInt("SideModes", sideModes());
        // One item is enough for the chamber; a full batch count would overflow the saved byte count above 127.
        tag.put("Output", recipeOutput.copyWithCount(1).save(new CompoundTag()));
        tag.putBoolean("Powered", buffer.getEnergyStored() > 0);
        tag.putBoolean("Muffled", !inventory.getStackInSlot(MUFFLER).isEmpty());
        tag.putInt("Completed", completedBatches);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag) {
        status = Status.values()[tag.getInt("Status")];
        syncedProgress = tag.getInt("ProgressTicks");
        syncedTicks = Math.max(1, tag.getInt("Duration"));
        syncedFill = tag.getInt("OutputRows");
        batchCycle = tag.getInt("Cycle");
        visualUpdateTime = level == null ? 0 : level.getGameTime();
        ports.loadModes(tag.getInt("SideModes"));
        powered = !tag.contains("Powered") || tag.getBoolean("Powered");
        muffled = tag.getBoolean("Muffled");
        int completed = tag.getInt("Completed");
        if (seenCompleted >= 0 && completed > seenCompleted && level != null && level.isClientSide) {
            PressSounds.batchDone(this);
        }
        seenCompleted = completed;
        ItemStack output = ItemStack.of(tag.getCompound("Output"));
        if (!ItemStack.isSameItemSameTags(output, recipeOutput)) {
            chamberItem = output.copyWithCount(1);
        }
        recipeOutput = output;
    }

    @Override
    public ClientboundBlockEntityDataPacket getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet) {
        handleUpdateTag(packet.getTag());
    }

    private void syncRenderer() {
        int ticks = batchSettings == null ? 0 : batchSettings.ticks();
        int modes = sideModes();
        int fill = outputRows();
        boolean outputChanged = !ItemStack.matches(recipeOutput, lastSentOutput);
        boolean hasPower = buffer.getEnergyStored() > 0;
        boolean isMuffled = !inventory.getStackInSlot(MUFFLER).isEmpty();
        if (hasPower != lastSentPowered || isMuffled != lastSentMuffled || status != lastSentStatus || progress != lastSentProgress || ticks != lastSentTicks
                || modes != lastSentModes || fill != lastSentFill || batchCycle != lastSentCycle
                || outputChanged) {
            lastSentStatus = status;
            lastSentPowered = hasPower;
            lastSentMuffled = isMuffled;
            lastSentProgress = progress;
            lastSentTicks = ticks;
            lastSentModes = modes;
            lastSentFill = fill;
            lastSentCycle = batchCycle;
            if (outputChanged) {
                lastSentOutput = recipeOutput.copy();
            }
            BlockState state = getBlockState();
            level.sendBlockUpdated(worldPosition, state, state, Block.UPDATE_CLIENTS);
        }
    }
}
