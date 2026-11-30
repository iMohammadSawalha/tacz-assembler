package com.taczassembler.crafting;

import com.taczassembler.item.BlueprintItem;
import com.taczassembler.registry.ModContent;
import javax.annotation.Nullable;
import net.minecraft.core.NonNullList;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** Imprinted template + blank template → a second imprinted template; the original is returned. */
public final class BlueprintCopyRecipe extends CustomRecipe {
    public BlueprintCopyRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        return source(grid) != null;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        ResourceLocation id = source(grid);
        return id == null ? ItemStack.EMPTY : BlueprintItem.imprinted(id);
    }

    @Override
    public NonNullList<ItemStack> getRemainingItems(CraftingContainer grid) {
        NonNullList<ItemStack> remaining = NonNullList.withSize(grid.getContainerSize(), ItemStack.EMPTY);
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            ItemStack stack = grid.getItem(slot);
            if (BlueprintItem.ammoId(stack) != null) {
                remaining.set(slot, stack.copyWithCount(1));
            }
        }
        return remaining;
    }

    /** The ammo id to copy, or null unless the grid holds exactly one imprinted and one blank template. */
    @Nullable
    private static ResourceLocation source(CraftingContainer grid) {
        ResourceLocation id = null;
        int imprinted = 0;
        int blank = 0;
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (BlueprintItem.isBlank(stack)) {
                blank++;
            } else if (BlueprintItem.ammoId(stack) != null) {
                imprinted++;
                id = BlueprintItem.ammoId(stack);
            } else {
                return null;
            }
        }
        return imprinted == 1 && blank == 1 ? id : null;
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 2;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModContent.BLUEPRINT_COPY.get();
    }
}
