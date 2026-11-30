package com.taczassembler.config;

import com.taczassembler.crafting.AmmoCosts;
import java.util.List;
import net.minecraftforge.common.ForgeConfigSpec;

public final class CommonConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec SERVER_SPEC;
    public static final ForgeConfigSpec.IntValue CAPACITY;
    public static final ForgeConfigSpec.IntValue MAX_RECEIVE;

    public static final ForgeConfigSpec.IntValue FE_BASE;
    public static final ForgeConfigSpec.IntValue FE_PER_INGREDIENT;
    public static final ForgeConfigSpec.IntValue TICKS_BASE;
    public static final ForgeConfigSpec.IntValue TICKS_PER_INGREDIENT;
    public static final ForgeConfigSpec.ConfigValue<List<? extends String>> COST_OVERRIDES;
    public static final ForgeConfigSpec.IntValue SPEED_REDUCTION;
    public static final ForgeConfigSpec.IntValue EFFICIENCY_REDUCTION;
    public static final ForgeConfigSpec.IntValue TRANSFER_INTERVAL;
    public static final ForgeConfigSpec.IntValue STOCK_SCAN_INTERVAL;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        builder.push("energy");
        CAPACITY = builder.comment("Maximum Forge Energy stored by one Ammunition Press.")
                .defineInRange("capacity", 100_000, 1, Integer.MAX_VALUE);
        MAX_RECEIVE = builder.comment("Total FE one Ammunition Press can receive per game tick across all connections.")
                .defineInRange("maxReceivePerTick", 1_000, 0, Integer.MAX_VALUE);
        builder.pop();
        SPEC = builder.build();

        builder = new ForgeConfigSpec.Builder();
        builder.push("production");
        builder.comment("A batch costs feBase + fePerIngredient x (items in the recipe) FE and takes",
                "ticksBase + ticksPerIngredient x (items in the recipe) ticks, so bigger rounds cost more.",
                "With the defaults a 9 mm batch (12 items) costs 1,000 FE over 40 ticks.");
        FE_BASE = builder.comment("FE every batch costs before its ingredients are counted.")
                .defineInRange("feBase", 400, 0, Integer.MAX_VALUE);
        FE_PER_INGREDIENT = builder.comment("FE added per ingredient item in the recipe.")
                .defineInRange("fePerIngredient", 50, 0, Integer.MAX_VALUE);
        TICKS_BASE = builder.comment("Ticks every batch takes before its ingredients are counted.")
                .defineInRange("ticksBase", 28, 0, Integer.MAX_VALUE);
        TICKS_PER_INGREDIENT = builder.comment("Ticks added per ingredient item in the recipe.")
                .defineInRange("ticksPerIngredient", 1, 0, Integer.MAX_VALUE);
        COST_OVERRIDES = builder.comment("Exact costs for specific ammo, as \"ammo_id=FE,ticks\".",
                        "Example: [\"tacz:9mm=800,30\", \"tacz:50bmg=12000,200\"]")
                .defineListAllowEmpty(List.of("costOverrides"), List::of, CommonConfig::validOverride);
        SPEED_REDUCTION = builder.comment("Percentage of base ticks removed per speed upgrade, down to 5 ticks.")
                .defineInRange("speedReductionPercent", 20, 0, 100);
        EFFICIENCY_REDUCTION = builder.comment("Percentage of base FE removed per efficiency upgrade, down to 25 percent.")
                .defineInRange("efficiencyReductionPercent", 15, 0, 100);
        STOCK_SCAN_INTERVAL = builder.comment("Ticks between counts of stocked ammo for the stock limit.")
                .defineInRange("stockScanInterval", 20, 1, Integer.MAX_VALUE);
        builder.pop();
        builder.push("automation");
        TRANSFER_INTERVAL = builder.comment("Ticks between active item transfers.")
                .defineInRange("transferInterval", 10, 1, Integer.MAX_VALUE);
        builder.pop();
        SERVER_SPEC = builder.build();
    }

    private static boolean validOverride(Object entry) {
        return entry instanceof String text && AmmoCosts.parse(text) != null;
    }

    private CommonConfig() {}
}
