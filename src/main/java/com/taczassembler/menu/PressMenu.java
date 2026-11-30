package com.taczassembler.menu;

import com.taczassembler.block.PressBlock;
import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressControls.Face;
import com.taczassembler.blockentity.PressControls.Mode;
import com.taczassembler.blockentity.PressControls.Redstone;
import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.crafting.AmmoBoxes;
import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.inventory.PressInventory;
import com.taczassembler.inventory.PressPorts;
import com.taczassembler.item.BlueprintItem;
import com.taczassembler.registry.ModContent;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.items.SlotItemHandler;

import static com.taczassembler.inventory.PressInventory.*;

public final class PressMenu extends AbstractContainerMenu {
    public static final int IMPRINT = 0;
    public static final int AUTO_PUSH = 1;
    public static final int AUTO_PULL = 2;
    public static final int REDSTONE = 3;
    public static final int FIRST_FACE = 4;
    public static final int FIRST_REVERSE_FACE = FIRST_FACE + 6;
    public static final int FIRST_TAB = FIRST_REVERSE_FACE + 6;
    /** Sets a specific redstone mode: FIRST_REDSTONE + Redstone.ordinal(). */
    public static final int FIRST_REDSTONE = FIRST_TAB + 5;
    /** Stock limit steps: one stack down/up, or ten stacks with Shift. */
    public static final int STOCK_DOWN = FIRST_REDSTONE + 3;
    public static final int STOCK_UP = STOCK_DOWN + 1;
    public static final int STOCK_DOWN_BIG = STOCK_DOWN + 2;
    public static final int STOCK_UP_BIG = STOCK_DOWN + 3;

    // Slot frame corners (top-left of the 18x18 frame), shared with PressScreen and the GUI texture.
    public static final int TEMPLATE_X = 21;
    public static final int TEMPLATE_Y = 17;
    public static final int INPUT_X = 21;
    public static final int INPUT_Y = 40;
    public static final int OUTPUT_X = 151;
    public static final int OUTPUT_Y = 40;
    // Upgrade slots live inside the right-hand Upgrades tab (second tab, opened while the Sides tab is collapsed).
    public static final int TAB_TOP = 4;
    public static final int TAB_HANDLE = 22;
    public static final int TAB_GAP = 2;
    /** The console panel is 198 px wide: the usual 176 plus the ammo box column. */
    public static final int PANEL_WIDTH = 198;
    public static final int BOX_X = 174;
    public static final int BOX_IN_Y = 17;
    public static final int BOX_OUT_Y = 58;
    public static final int UPGRADE_X = PANEL_WIDTH + 7;
    public static final int SPEED_Y = TAB_TOP + TAB_HANDLE + TAB_GAP + 22;
    public static final int EFFICIENCY_Y = SPEED_Y + 18;
    public static final int PARALLEL_Y = EFFICIENCY_Y + 18;
    public static final int MUFFLER_Y = PARALLEL_Y + 18;

    public enum Tab { NONE, SIDES, UPGRADES, REDSTONE, STOCK }

    public enum Field {
        ENERGY, CAPACITY, PROGRESS, TICKS, COST, DRAW, STATUS, MISSING_INGREDIENT, MISSING_COUNT,
        SIDES, REDSTONE, TRANSFER, CAN_IMPRINT,
        BATCHES, MAX_BATCHES, STOCK_LIMIT, STOCK_COUNT, BOX_FILL
    }

    private final PressInventory items;
    private final ContainerData data;
    private final Level level;
    private final BlockPos pos;
    @Nullable
    private final PressBlockEntity machine;
    private Tab tab = Tab.NONE;
    private boolean upgradesVisible;

    public PressMenu(int id, Inventory player, FriendlyByteBuf buffer) {
        this(id, player, buffer.readBlockPos(), null,
                new PressInventory(() -> {}, () -> player.player.level().getRecipeManager()));
    }

    public PressMenu(int id, Inventory player, PressBlockEntity machine) {
        this(id, player, machine.getBlockPos(), machine, machine.inventory());
    }

    private PressMenu(int id, Inventory player, BlockPos pos, @Nullable PressBlockEntity machine,
                           PressInventory items) {
        super(ModContent.MENU.get(), id);
        this.pos = pos;
        this.machine = machine;
        this.items = items;
        this.level = player.player.level();
        this.data = machine == null ? new SimpleContainerData(Field.values().length * 2) : new ServerData(machine);
        addDataSlots(data);

        machineSlot(TEMPLATE, TEMPLATE_X, TEMPLATE_Y);
        for (int slot = 0; slot < INPUT_COUNT; slot++) {
            machineSlot(INPUT + slot, INPUT_X + slot * 18, INPUT_Y);
        }
        machineSlot(OUTPUT, OUTPUT_X, OUTPUT_Y);
        machineSlot(OUTPUT + 1, OUTPUT_X, OUTPUT_Y - 18);
        machineSlot(OUTPUT + 2, OUTPUT_X, OUTPUT_Y + 18);
        machineSlot(SPEED, UPGRADE_X, SPEED_Y);
        machineSlot(EFFICIENCY, UPGRADE_X, EFFICIENCY_Y);
        machineSlot(PARALLEL, UPGRADE_X, PARALLEL_Y);
        machineSlot(MUFFLER, UPGRADE_X, MUFFLER_Y);
        machineSlot(BOX_IN, BOX_X, BOX_IN_Y);
        machineSlot(BOX_OUT, BOX_X, BOX_OUT_Y);

        for (int row = 0; row < 3; row++) {
            for (int column = 0; column < 9; column++) {
                addSlot(new Slot(player, 9 + row * 9 + column, 8 + column * 18, 84 + row * 18));
            }
        }
        for (int column = 0; column < 9; column++) {
            addSlot(new Slot(player, column, 8 + column * 18, 142));
        }
    }

    private void machineSlot(int slot, int frameX, int frameY) {
        addSlot(new SlotItemHandler(items, slot, frameX + 1, frameY + 1) {
            @Override
            public boolean isActive() {
                if (slot == BOX_IN || slot == BOX_OUT) {
                    return true;
                }
                return slot < SPEED || tab == Tab.UPGRADES && (machine != null || upgradesVisible);
            }

            @Override
            public void setChanged() {
                super.setChanged();
                // Vanilla merges grow the stored stack in place; report that like any other change.
                items.markChanged(slot);
            }
        });
    }

    @Override
    public boolean stillValid(Player player) {
        return level.getBlockState(pos).is(ModContent.PRESS.get())
                && (machine == null || level.getBlockEntity(pos) == machine)
                && player.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64.0;
    }

    @Override
    public void clicked(int slot, int button, ClickType type, Player player) {
        if (slot >= 0 && slot < COUNT && !slots.get(slot).isActive()) {
            return;
        }
        super.clicked(slot, button, type, player);
    }

    @Override
    public ItemStack quickMoveStack(Player player, int index) {
        if (index < 0 || index >= slots.size()) {
            return ItemStack.EMPTY;
        }
        Slot slot = slots.get(index);
        if (!slot.isActive() || !slot.hasItem() || !slot.mayPickup(player)) {
            return ItemStack.EMPTY;
        }
        ItemStack source = slot.getItem();
        ItemStack original = source.copy();
        boolean moved;
        if (index < COUNT) {
            moved = moveItemStackTo(source, COUNT, slots.size(), true);
        } else if (source.is(ModContent.BLUEPRINT.get())) {
            moved = moveItemStackTo(source, TEMPLATE, TEMPLATE + 1, false);
        } else if (source.is(ModContent.SPEED_UPGRADE.get())) {
            // Upgrade slots only exist while the Upgrades tab is open.
            moved = slots.get(SPEED).isActive() && moveItemStackTo(source, SPEED, SPEED + 1, false);
        } else if (source.is(ModContent.EFFICIENCY_UPGRADE.get())) {
            moved = slots.get(EFFICIENCY).isActive() && moveItemStackTo(source, EFFICIENCY, EFFICIENCY + 1, false);
        } else if (source.is(ModContent.PARALLEL_UPGRADE.get())) {
            moved = slots.get(PARALLEL).isActive() && moveItemStackTo(source, PARALLEL, PARALLEL + 1, false);
        } else if (source.is(ModContent.MUFFLER_UPGRADE.get())) {
            moved = slots.get(MUFFLER).isActive() && moveItemStackTo(source, MUFFLER, MUFFLER + 1, false);
        } else if (AmmoBoxes.isBox(source)) {
            moved = slots.get(BOX_IN).isActive() && moveItemStackTo(source, BOX_IN, BOX_IN + 1, false);
        } else {
            moved = moveItemStackTo(source, INPUT, OUTPUT, false);
        }
        if (!moved) {
            return ItemStack.EMPTY;
        }
        slot.set(source.isEmpty() ? ItemStack.EMPTY : source);
        slot.onTake(player, source);
        return original;
    }

    @Override
    public boolean canDragTo(Slot slot) {
        return slot.isActive() && super.canDragTo(slot);
    }

    @Override
    public boolean canTakeItemForPickAll(ItemStack stack, Slot slot) {
        return slot.isActive() && super.canTakeItemForPickAll(stack, slot);
    }

    @Override
    public boolean clickMenuButton(Player player, int id) {
        if (machine == null || !stillValid(player)) {
            return false;
        }
        if (id >= FIRST_TAB && id < FIRST_TAB + Tab.values().length) {
            setTab(Tab.values()[id - FIRST_TAB]);
            return true;
        }
        if (id == IMPRINT) {
            return machine.imprint();
        }
        if (tab == Tab.SIDES) {
            return handleSidesButton(id);
        }
        if (tab == Tab.REDSTONE && id == REDSTONE) {
            machine.cycleRedstone();
            return true;
        }
        if (tab == Tab.REDSTONE && id >= FIRST_REDSTONE && id < FIRST_REDSTONE + Redstone.values().length) {
            machine.setRedstone(Redstone.values()[id - FIRST_REDSTONE]);
            return true;
        }
        if (tab == Tab.STOCK && id >= STOCK_DOWN && id <= STOCK_UP_BIG) {
            int step = PressBlockEntity.STOCK_STEP * (id >= STOCK_DOWN_BIG ? 10 : 1);
            machine.adjustStockLimit((id - STOCK_DOWN) % 2 == 0 ? -step : step);
            return true;
        }
        return false;
    }

    private boolean handleSidesButton(int id) {
        if (id == AUTO_PUSH) {
            machine.toggleAutoPush();
        } else if (id == AUTO_PULL) {
            machine.toggleAutoPull();
        } else if (id >= FIRST_FACE && id < FIRST_REVERSE_FACE) {
            machine.cycleMode(Face.values()[id - FIRST_FACE]);
        } else if (id >= FIRST_REVERSE_FACE && id < FIRST_TAB) {
            machine.cycleMode(Face.values()[id - FIRST_REVERSE_FACE], -1);
        } else {
            return false;
        }
        return true;
    }

    public Tab tab() {
        return tab;
    }

    public void setTab(Tab tab) {
        this.tab = tab;
    }

    public void showUpgradeSlots(boolean visible) {
        upgradesVisible = visible;
    }

    public int value(Field field) {
        int index = field.ordinal() * 2;
        return (data.get(index) & 0xFFFF) | ((data.get(index + 1) & 0xFFFF) << 16);
    }

    public Status status() {
        return Status.values()[value(Field.STATUS)];
    }

    public Redstone redstone() {
        return Redstone.values()[value(Field.REDSTONE)];
    }

    public Mode mode(Face face) {
        return PressPorts.unpackMode(value(Field.SIDES), face);
    }

    public Direction facing() {
        var state = level.getBlockState(pos);
        return state.hasProperty(PressBlock.FACING) ? state.getValue(PressBlock.FACING) : Direction.NORTH;
    }

    public boolean autoPush() {
        return (value(Field.TRANSFER) & 1) != 0;
    }

    public boolean autoPull() {
        return (value(Field.TRANSFER) & 2) != 0;
    }

    public boolean missingReceiver() {
        return (value(Field.TRANSFER) & 4) != 0;
    }

    public ItemStack template() {
        return items.getStackInSlot(TEMPLATE);
    }

    public List<ItemStack> inputs() {
        return items.inputs();
    }

    @Nullable
    public GunSmithTableRecipe recipe() {
        return AmmoRecipes.find(level.getRecipeManager(), BlueprintItem.ammoId(template()));
    }

    private record ServerData(PressBlockEntity machine) implements ContainerData {
        @Override
        public int get(int index) {
            int value = switch (Field.values()[index / 2]) {
                case ENERGY -> machine.energyStored();
                case CAPACITY -> machine.energyCapacity();
                case PROGRESS -> machine.progress();
                case TICKS -> machine.settings().ticks();
                case COST -> machine.settings().energy();
                case DRAW -> machine.currentDraw();
                case STATUS -> machine.status().ordinal();
                case MISSING_INGREDIENT -> machine.missingIngredient();
                case MISSING_COUNT -> machine.missingCount();
                case SIDES -> machine.sideModes();
                case REDSTONE -> machine.redstone().ordinal();
                case TRANSFER -> (machine.autoPush() ? 1 : 0) | (machine.autoPull() ? 2 : 0)
                        | (machine.missingReceiver() ? 4 : 0);
                case CAN_IMPRINT -> machine.canImprint() ? 1 : 0;
                case BATCHES -> machine.settings().batches();
                case MAX_BATCHES -> machine.maxBatches();
                case STOCK_LIMIT -> machine.stockLimit();
                case STOCK_COUNT -> machine.stockCount();
                case BOX_FILL -> machine.boxFill();
            };
            return (short) (value >>> ((index & 1) * 16));
        }

        @Override
        public void set(int index, int value) {}

        @Override
        public int getCount() {
            return Field.values().length * 2;
        }
    }
}
