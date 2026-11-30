package com.taczassembler.crafting;

import com.taczassembler.config.CommonConfig;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import javax.annotation.Nullable;
import net.minecraft.resources.ResourceLocation;

/**
 * The base cost of one batch of each ammo: a configured override, or a price that grows with the number of
 * ingredient items in the recipe. Server config is synced to clients, so the GUI and JEI see the same numbers.
 */
public final class AmmoCosts {
    public record Fixed(ResourceLocation ammo, int energy, int ticks) {}

    private static List<? extends String> cachedSource;
    private static Map<ResourceLocation, Fixed> cachedOverrides = Map.of();

    /** Base settings (no upgrades, one batch) for a recipe; null means the machine has nothing to make. */
    public static BatchSettings base(@Nullable GunSmithTableRecipe recipe) {
        if (recipe != null) {
            Fixed override = overrides().get(AmmoRecipes.ammoId(recipe.getOutput()));
            if (override != null) {
                return new BatchSettings(override.ticks(), override.energy());
            }
        }
        long items = 0;
        if (recipe != null) {
            for (GunSmithTableIngredient input : recipe.getInputs()) {
                items += Math.max(0, input.getCount());
            }
        }
        long energy = CommonConfig.FE_BASE.get() + CommonConfig.FE_PER_INGREDIENT.get() * items;
        long ticks = CommonConfig.TICKS_BASE.get() + CommonConfig.TICKS_PER_INGREDIENT.get() * items;
        return new BatchSettings(clamp(ticks, 5), clamp(energy, 1));
    }

    private static int clamp(long value, int min) {
        return (int) Math.max(min, Math.min(Integer.MAX_VALUE, value));
    }

    /** Parses "namespace:ammo=FE,ticks"; returns null for anything malformed. */
    @Nullable
    public static Fixed parse(String entry) {
        int equals = entry.indexOf('=');
        int comma = entry.indexOf(',', equals + 1);
        if (equals <= 0 || comma < 0) {
            return null;
        }
        ResourceLocation ammo = ResourceLocation.tryParse(entry.substring(0, equals).trim());
        try {
            int energy = Integer.parseInt(entry.substring(equals + 1, comma).trim());
            int ticks = Integer.parseInt(entry.substring(comma + 1).trim());
            return ammo == null || energy < 1 || ticks < 5 ? null : new Fixed(ammo, energy, ticks);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private static synchronized Map<ResourceLocation, Fixed> overrides() {
        List<? extends String> source;
        try {
            source = CommonConfig.COST_OVERRIDES.get();
        } catch (IllegalStateException notLoaded) {
            return Map.of();
        }
        if (source != cachedSource) {
            Map<ResourceLocation, Fixed> parsed = new HashMap<>();
            for (String entry : source) {
                Fixed override = parse(entry);
                if (override != null) {
                    parsed.put(override.ammo(), override);
                }
            }
            cachedSource = source;
            cachedOverrides = Map.copyOf(parsed);
        }
        return cachedOverrides;
    }

    private AmmoCosts() {}
}
