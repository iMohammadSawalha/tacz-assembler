package com.taczassembler.crafting;

import com.tacz.guns.api.DefaultAssets;
import com.tacz.guns.api.TimelessAPI;
import com.tacz.guns.api.item.IAmmoBox;
import com.tacz.guns.config.sync.SyncConfig;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** TACZ ammo boxes, using TACZ's own capacity rule: stack size x AmmoBoxStackSize x (box level + 1). */
public final class AmmoBoxes {
    public static boolean isBox(ItemStack stack) {
        return !stack.isEmpty() && stack.getItem() instanceof IAmmoBox;
    }

    private static IAmmoBox api(ItemStack stack) {
        return (IAmmoBox) stack.getItem();
    }

    /** The ammo a box holds, or null when it's empty. */
    @Nullable
    public static ResourceLocation ammo(ItemStack box) {
        if (!isBox(box)) {
            return null;
        }
        ResourceLocation id = api(box).getAmmoId(box);
        return id == null || id.equals(DefaultAssets.EMPTY_AMMO_ID) || api(box).getAmmoCount(box) <= 0 ? null : id;
    }

    public static int count(ItemStack box) {
        return ammo(box) == null ? 0 : api(box).getAmmoCount(box);
    }

    /** A box the machine may fill with {@code ammo}: not creative, and empty or already holding that ammo. */
    public static boolean fillable(ItemStack box, @Nullable ResourceLocation ammo) {
        if (!isBox(box) || api(box).isCreative(box) || api(box).isAllTypeCreative(box)) {
            return false;
        }
        ResourceLocation held = ammo(box);
        return held == null || held.equals(ammo);
    }

    public static int capacity(ItemStack box, ResourceLocation ammo) {
        int stack = TimelessAPI.getCommonAmmoIndex(ammo).map(index -> index.getStackSize()).orElse(0);
        return (int) Math.min(Integer.MAX_VALUE, (long) stack * SyncConfig.AMMO_BOX_STACK_SIZE.get() * (api(box).getAmmoLevel(box) + 1));
    }

    public static boolean full(ItemStack box) {
        ResourceLocation held = ammo(box);
        return held != null && count(box) >= capacity(box, held);
    }

    /** Adds up to {@code rounds} of {@code ammo} to the box; returns how many fit. */
    public static int fill(ItemStack box, ResourceLocation ammo, int rounds) {
        if (!fillable(box, ammo)) {
            return 0;
        }
        int moved = Math.max(0, Math.min(rounds, capacity(box, ammo) - count(box)));
        if (moved > 0) {
            api(box).setAmmoId(box, ammo);
            api(box).setAmmoCount(box, count(box) + moved);
        }
        return moved;
    }

    /** Rounds of {@code target}'s ammo in a stack: loose rounds, or the contents of a box of that ammo. */
    public static long rounds(ItemStack stack, ItemStack target) {
        if (stack.isEmpty() || target.isEmpty()) {
            return 0;
        }
        if (ItemStack.isSameItemSameTags(stack, target)) {
            return stack.getCount();
        }
        ResourceLocation ammo = AmmoRecipes.ammoId(target);
        return ammo != null && ammo.equals(ammo(stack)) ? count(stack) : 0;
    }

    private AmmoBoxes() {}
}
