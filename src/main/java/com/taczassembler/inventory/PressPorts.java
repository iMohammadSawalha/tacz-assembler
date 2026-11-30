package com.taczassembler.inventory;

import com.taczassembler.blockentity.PressControls.Face;
import com.taczassembler.blockentity.PressControls.Mode;
import com.taczassembler.crafting.AmmoBoxes;
import java.util.EnumMap;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

import static com.taczassembler.inventory.PressInventory.*;

public final class PressPorts {
    private final PressInventory inventory;
    private final EnumMap<Face, Mode> modes = new EnumMap<>(Face.class);
    private final EnumMap<Face, LazyOptional<IItemHandler>> capabilities = new EnumMap<>(Face.class);

    public PressPorts(PressInventory inventory) {
        this.inventory = inventory;
        for (Face face : Face.values()) {
            modes.put(face, Mode.OFF);
        }
        modes.put(Face.TOP, Mode.IN);
        modes.put(Face.RIGHT, Mode.OUT);
    }

    public Mode mode(Face face) {
        return modes.get(face);
    }

    public void setMode(Face face, Mode mode) {
        if (modes.put(face, mode) != mode) {
            LazyOptional<IItemHandler> old = capabilities.remove(face);
            if (old != null) {
                old.invalidate();
            }
        }
    }

    public LazyOptional<IItemHandler> capability(Direction facing, Direction side, boolean upper) {
        if (side == null || side == (upper ? Direction.DOWN : Direction.UP)) {
            return LazyOptional.empty();
        }
        for (Face face : Face.values()) {
            if (side == face.direction(facing) && mode(face) != Mode.OFF) {
                return capabilities.computeIfAbsent(face, this::createCapability);
            }
        }
        return LazyOptional.empty();
    }

    private LazyOptional<IItemHandler> createCapability(Face face) {
        Mode mode = mode(face);
        PortHandler port = new PortHandler(mode);
        LazyOptional<IItemHandler> capability = LazyOptional.of(() -> port);
        capability.addListener(ignored -> port.valid = false);
        return capability;
    }

    public void invalidate() {
        var old = new EnumMap<>(capabilities);
        capabilities.clear();
        old.values().forEach(LazyOptional::invalidate);
    }

    public int packedModes() {
        int packed = 0;
        for (Face face : Face.values()) {
            packed |= mode(face).ordinal() << (face.ordinal() * 2);
        }
        return packed;
    }

    public static Mode unpackMode(int packed, Face face) {
        return Mode.values()[(packed >>> (face.ordinal() * 2)) & 3];
    }

    public void loadModes(int packed) {
        for (Face face : Face.values()) {
            setMode(face, unpackMode(packed, face));
        }
    }

    /**
     * Pushes output to neighbours on Out/Both faces, then hands every inventory next to an In/Both face to
     * {@code puller} at once, so it can take a whole batch or nothing. Returns true when output is waiting
     * but no Out face has a receiver.
     */
    public boolean transfer(Level level, BlockPos base, Direction facing, boolean push, boolean pull,
                            Consumer<List<IItemHandler>> puller) {
        boolean foundReceiver = false;
        List<IItemHandler> sources = new ArrayList<>();
        for (Face face : Face.values()) {
            Mode mode = mode(face);
            boolean send = push && mode.extracts();
            boolean receive = pull && mode.accepts();
            if (!send && !receive) {
                continue;
            }
            Direction direction = face.direction(facing);
            for (BlockPos position : positions(face, base, direction)) {
                IItemHandler handler = neighbor(level, position, direction);
                if (handler == null) {
                    continue;
                }
                if (send) {
                    pushTo(handler);
                    foundReceiver |= handler.getSlots() > 0;
                }
                if (receive && sources.stream().noneMatch(known -> known == handler)) {
                    sources.add(handler);
                }
            }
        }
        if (pull && !sources.isEmpty()) {
            puller.accept(sources);
        }
        return push && !foundReceiver && hasOutput();
    }

    /** The neighbours a face touches: both heights for the four sides, one block for the top and bottom. */
    private static List<BlockPos> positions(Face face, BlockPos base, Direction direction) {
        return face == Face.TOP ? List.of(base.above().relative(direction))
                : face == Face.BOTTOM ? List.of(base.relative(direction))
                : List.of(base.relative(direction), base.above().relative(direction));
    }

    /** Counts stacks matching {@code target} in every distinct inventory on an Out or Both face. */
    public long countStored(Level level, BlockPos base, Direction facing, ItemStack target) {
        List<IItemHandler> seen = new ArrayList<>();
        long count = 0;
        for (Face face : Face.values()) {
            if (!mode(face).extracts()) {
                continue;
            }
            Direction direction = face.direction(facing);
            for (BlockPos position : positions(face, base, direction)) {
                IItemHandler handler = neighbor(level, position, direction);
                if (handler == null || seen.stream().anyMatch(known -> known == handler)) {
                    continue;
                }
                seen.add(handler);
                for (int slot = 0; slot < handler.getSlots(); slot++) {
                    count += AmmoBoxes.rounds(handler.getStackInSlot(slot), target);
                }
            }
        }
        return count;
    }

    @Nullable
    private static IItemHandler neighbor(Level level, BlockPos position, Direction direction) {
        BlockEntity neighbor = level.hasChunkAt(position) ? level.getBlockEntity(position) : null;
        return neighbor == null ? null
                : neighbor.getCapability(ForgeCapabilities.ITEM_HANDLER, direction.getOpposite()).orElse(null);
    }

    private boolean hasOutput() {
        for (int slot : OUT_SLOTS) {
            if (!inventory.getStackInSlot(slot).isEmpty()) {
                return true;
            }
        }
        return false;
    }

    private void pushTo(IItemHandler neighbor) {
        for (int slot : OUT_SLOTS) {
            ItemStack available = inventory.extractItem(slot, inventory.getSlotLimit(slot), true);
            if (!available.isEmpty()) {
                ItemStack remainder = ItemHandlerHelper.insertItemStacked(neighbor, available, false);
                inventory.extractItem(slot, available.getCount() - remainder.getCount(), false);
            }
        }
    }

    // Input side: the six ingredient slots and the empty-box slot. Output side: rounds and the filled-box slot.
    private static final int[] IN_SLOTS = {INPUT, INPUT + 1, INPUT + 2, INPUT + 3, INPUT + 4, INPUT + 5, BOX_IN};
    private static final int[] OUT_SLOTS = {OUTPUT, OUTPUT + 1, OUTPUT + 2, BOX_OUT};
    private static final int[] BOTH_SLOTS = {INPUT, INPUT + 1, INPUT + 2, INPUT + 3, INPUT + 4, INPUT + 5, BOX_IN,
            OUTPUT, OUTPUT + 1, OUTPUT + 2, BOX_OUT};

    private static int[] slotsFor(Mode mode) {
        return switch (mode) {
            case IN -> IN_SLOTS;
            case OUT -> OUT_SLOTS;
            case BOTH -> BOTH_SLOTS;
            case OFF -> new int[0];
        };
    }

    private static boolean isInputSide(int slot) {
        return slot >= INPUT && slot < OUTPUT || slot == BOX_IN;
    }

    private final class PortHandler implements IItemHandler {
        private final Mode mode;
        private boolean valid = true;

        private PortHandler(Mode mode) {
            this.mode = mode;
        }

        @Override
        public int getSlots() {
            return slotsFor(mode).length;
        }

        private int realSlot(int slot) {
            if (slot < 0 || slot >= getSlots()) {
                throw new IndexOutOfBoundsException(slot);
            }
            return slotsFor(mode)[slot];
        }

        @Override
        public ItemStack getStackInSlot(int slot) {
            return valid ? inventory.getStackInSlot(realSlot(slot)) : ItemStack.EMPTY;
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return valid && mode.accepts() && isInputSide(realSlot(slot)) && inventory.isItemValid(realSlot(slot), stack);
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return isItemValid(slot, stack) ? inventory.insertItem(realSlot(slot), stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return valid && mode.extracts() && !isInputSide(realSlot(slot))
                    ? inventory.extractItem(realSlot(slot), amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return valid ? inventory.getSlotLimit(realSlot(slot)) : 0;
        }
    }
}
