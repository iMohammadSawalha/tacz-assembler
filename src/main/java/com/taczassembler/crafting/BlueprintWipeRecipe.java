package com.taczassembler.crafting;

import com.taczassembler.item.BlueprintItem;
import com.taczassembler.registry.ModContent;
import net.minecraft.core.RegistryAccess;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.level.Level;

/** A single imprinted template on its own → a blank template. */
public final class BlueprintWipeRecipe extends CustomRecipe {
    public BlueprintWipeRecipe(ResourceLocation id, CraftingBookCategory category) {
        super(id, category);
    }

    @Override
    public boolean matches(CraftingContainer grid, Level level) {
        int imprinted = 0;
        for (int slot = 0; slot < grid.getContainerSize(); slot++) {
            ItemStack stack = grid.getItem(slot);
            if (stack.isEmpty()) {
                continue;
            }
            if (BlueprintItem.ammoId(stack) == null) {
                return false;
            }
            imprinted++;
        }
        return imprinted == 1;
    }

    @Override
    public ItemStack assemble(CraftingContainer grid, RegistryAccess access) {
        return new ItemStack(ModContent.BLUEPRINT.get());
    }

    @Override
    public boolean canCraftInDimensions(int width, int height) {
        return width * height >= 1;
    }

    @Override
    public RecipeSerializer<?> getSerializer() {
        return ModContent.BLUEPRINT_WIPE.get();
    }
}
