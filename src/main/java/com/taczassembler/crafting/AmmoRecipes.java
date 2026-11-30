package com.taczassembler.crafting;

import com.tacz.guns.api.item.IAmmo;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.util.ArrayList;
import java.util.Objects;
import com.tacz.guns.init.ModRecipe;
import java.util.Comparator;
import java.util.List;
import java.util.HashMap;
import java.util.Map;
import java.util.WeakHashMap;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraftforge.registries.ForgeRegistries;

public final class AmmoRecipes {
    private static final ResourceLocation AMMO_ITEM = ResourceLocation.parse("tacz:ammo");

    private static final Map<RecipeManager, Index> INDEXES = new WeakHashMap<>();
    private static int generation;

    @Nullable
    public static ResourceLocation ammoId(ItemStack stack) {
        IAmmo ammo = IAmmo.getIAmmoOrNull(stack);
        return ammo == null ? null : ammo.getAmmoId(stack);
    }

    public static ItemStack sample(ResourceLocation id) {
        ItemStack stack = new ItemStack(ForgeRegistries.ITEMS.getValue(AMMO_ITEM));
        ((IAmmo) stack.getItem()).setAmmoId(stack, id);
        return stack;
    }

    /** Changes whenever any recipe index is rebuilt (recipe and tag reloads). */
    public static synchronized int generation() {
        return generation;
    }

    /** The recipe the Ammunition Press uses for each ammo id (the first by recipe id), sorted by recipe id. */
    public static List<GunSmithTableRecipe> all(RecipeManager recipes) {
        return index(recipes).ordered();
    }

    /**
     * A content hash of a recipe's ingredients and output. A batch in progress is dropped when its recipe's
     * signature changes, so a reloaded recipe can't finish with progress made against an older definition.
     */
    public static int signature(RecipeManager recipes, GunSmithTableRecipe recipe) {
        Integer cached = index(recipes).signatures().get(recipe.getId());
        return cached != null ? cached : computeSignature(recipe);
    }

    private static int computeSignature(GunSmithTableRecipe recipe) {
        ItemStack output = recipe.getOutput();
        int hash = Objects.hash(ForgeRegistries.ITEMS.getKey(output.getItem()), output.getCount(), String.valueOf(output.getTag()));
        for (GunSmithTableIngredient input : recipe.getInputs()) {
            hash = 31 * hash + input.getCount();
            hash = 31 * hash + input.getIngredient().toJson().toString().hashCode();
        }
        return hash;
    }

    @Nullable
    public static GunSmithTableRecipe find(RecipeManager recipes, @Nullable ResourceLocation id) {
        return id == null ? null : index(recipes).byAmmo().get(id);
    }

    private static synchronized Index index(RecipeManager recipes) {
        var source = recipes.byType(ModRecipe.GUN_SMITH_TABLE_CRAFTING.get());
        Index index = INDEXES.get(recipes);
        // Both datapack apply and client recipe replacement publish a fresh type map.
        if (index == null || index.source() != source) {
            var candidates = source.values().stream()
                    .filter(recipe -> ammoId(recipe.getOutput()) != null)
                    .sorted(Comparator.comparing(GunSmithTableRecipe::getId))
                    .toList();
            Map<ResourceLocation, GunSmithTableRecipe> byAmmo = new HashMap<>();
            Map<ResourceLocation, Integer> signatures = new HashMap<>();
            List<GunSmithTableRecipe> ordered = new ArrayList<>();
            for (GunSmithTableRecipe recipe : candidates) {
                if (byAmmo.putIfAbsent(ammoId(recipe.getOutput()), recipe) == null) {
                    ordered.add(recipe);
                    signatures.put(recipe.getId(), computeSignature(recipe));
                }
            }
            index = new Index(source, List.copyOf(ordered), byAmmo, signatures);
            generation++;
            INDEXES.put(recipes, index);
        }
        return index;
    }

    private record Index(Map<ResourceLocation, GunSmithTableRecipe> source,
                         List<GunSmithTableRecipe> ordered,
                         Map<ResourceLocation, GunSmithTableRecipe> byAmmo,
                         Map<ResourceLocation, Integer> signatures) {}

    private AmmoRecipes() {}
}
