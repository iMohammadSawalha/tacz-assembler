package com.taczassembler.inventory;

import com.taczassembler.crafting.AmmoBoxes;
import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.item.BlueprintItem;
import com.taczassembler.registry.ModContent;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.util.List;
import java.util.function.Supplier;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.crafting.RecipeManager;
import java.util.stream.IntStream;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.items.ItemStackHandler;

public final class PressInventory extends ItemStackHandler {
    public static final int TEMPLATE = 0;
    public static final int INPUT = 1;
    public static final int INPUT_COUNT = 6;
    public static final int OUTPUT = INPUT + INPUT_COUNT;
    public static final int OUTPUT_COUNT = 3;
    public static final int SPEED = OUTPUT + OUTPUT_COUNT;
    public static final int EFFICIENCY = SPEED + 1;
    public static final int PARALLEL = EFFICIENCY + 1;
    public static final int MUFFLER = PARALLEL + 1;
    /** End (exclusive) of the upgrade slots. */
    public static final int UPGRADE_END = MUFFLER + 1;
    /** Box column: an empty (or filling) TACZ ammo box, and the filled box below it. */
    public static final int BOX_IN = UPGRADE_END;
    public static final int BOX_OUT = BOX_IN + 1;
    public static final int COUNT = BOX_OUT + 1;
    public static final int UPGRADE_LIMIT = 4;
    public static final int PARALLEL_LIMIT = 3;

    private final Runnable changed;
    private final Supplier<RecipeManager> recipes;
    private int version;

    public PressInventory(Runnable changed) {
        this(changed, () -> null);
    }

    /** {@code recipes} lets the input slots refuse items the imprinted recipe doesn't use. */
    public PressInventory(Runnable changed, Supplier<RecipeManager> recipes) {
        super(COUNT);
        this.changed = changed;
        this.recipes = recipes;
    }

    /**
     * Inputs take only the imprinted recipe's ingredients, so pipes and hoppers can't clog the rack with
     * other items. Without an imprinted, known recipe (blank template for imprinting) anything goes.
     */
    public boolean acceptsInput(ItemStack stack) {
        ResourceLocation ammo = BlueprintItem.ammoId(getStackInSlot(TEMPLATE));
        RecipeManager manager = ammo == null ? null : recipes.get();
        GunSmithTableRecipe recipe = manager == null ? null : AmmoRecipes.find(manager, ammo);
        return recipe == null || recipe.getInputs().stream().anyMatch(input -> input.getIngredient().test(stack));
    }

    @Override
    protected void onContentsChanged(int slot) {
        version++;
        changed.run();
    }

    @Override
    protected void onLoad() {
        version++;
    }

    /** For stacks changed in place (vanilla slot merges), which bypass {@link #setStackInSlot}. */
    public void markChanged(int slot) {
        onContentsChanged(slot);
    }

    /** Increments on every content change; used to cache work that depends on the inputs. */
    public int version() {
        return version;
    }

    /** Whether a whole batch could ever fit, i.e. into three empty output slots. */
    public boolean canEverHold(ItemStack output) {
        return fitsEmptyOutput(output);
    }

    /** The same rule without an instance, for recipe listings. Output slots use the default 64 limit. */
    public static boolean fitsEmptyOutput(ItemStack output) {
        return (long) OUTPUT_COUNT * Math.min(64, output.getMaxStackSize()) >= output.getCount();
    }

    /** Removes exactly {@code count} items, even from a stack larger than its item's current max stack size. */
    public void consume(int slot, int count) {
        if (count <= 0) {
            return;
        }
        ItemStack stack = getStackInSlot(slot).copy();
        stack.shrink(count);
        setStackInSlot(slot, stack.isEmpty() ? ItemStack.EMPTY : stack);
    }

    @Override
    public boolean isItemValid(int slot, ItemStack stack) {
        return switch (slot) {
            case TEMPLATE -> stack.is(ModContent.BLUEPRINT.get());
            case SPEED -> stack.is(ModContent.SPEED_UPGRADE.get());
            case EFFICIENCY -> stack.is(ModContent.EFFICIENCY_UPGRADE.get());
            case PARALLEL -> stack.is(ModContent.PARALLEL_UPGRADE.get());
            case MUFFLER -> stack.is(ModContent.MUFFLER_UPGRADE.get());
            case BOX_IN -> AmmoBoxes.fillable(stack, BlueprintItem.ammoId(getStackInSlot(TEMPLATE)));
            case BOX_OUT -> false;
            default -> slot >= INPUT && slot < OUTPUT && acceptsInput(stack);
        };
    }

    @Override
    public int getSlotLimit(int slot) {
        return switch (slot) {
            case TEMPLATE -> 1;
            case SPEED, EFFICIENCY -> UPGRADE_LIMIT;
            case PARALLEL -> PARALLEL_LIMIT;
            case MUFFLER, BOX_IN, BOX_OUT -> 1;
            default -> super.getSlotLimit(slot);
        };
    }

    @Override
    public void setSize(int size) {
        // Preserve the machine's layout even when loading inventory NBT.
        super.setSize(COUNT);
    }

    /** Whether a slot is one of the upgrade slots (kept with the machine when it is broken). */
    public static boolean isUpgrade(int slot) {
        return slot >= SPEED && slot < UPGRADE_END;
    }


    public List<ItemStack> inputs() {
        return IntStream.range(INPUT, OUTPUT).mapToObj(this::getStackInSlot).toList();
    }

    public boolean fitsOutput(ItemStack output) {
        int remaining = output.getCount();
        for (int slot = OUTPUT; slot < SPEED; slot++) {
            remaining -= outputSpace(slot, output);
        }
        return remaining <= 0;
    }

    public void addOutput(ItemStack output) {
        ItemStack remaining = output.copy();
        for (int slot = OUTPUT; slot < SPEED && !remaining.isEmpty(); slot++) {
            int count = Math.min(remaining.getCount(), outputSpace(slot, output));
            if (count > 0) {
                setStackInSlot(slot, output.copyWithCount(getStackInSlot(slot).getCount() + count));
                remaining.shrink(count);
            }
        }
    }

    private int outputSpace(int slot, ItemStack output) {
        ItemStack current = getStackInSlot(slot);
        if (!current.isEmpty() && !ItemStack.isSameItemSameTags(current, output)) {
            return 0;
        }
        return Math.max(0, Math.min(getSlotLimit(slot), output.getMaxStackSize()) - current.getCount());
    }
}
