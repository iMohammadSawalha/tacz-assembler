package com.taczassembler.config;

import net.minecraftforge.common.ForgeConfigSpec;

public final class ClientConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue MACHINE_SOUNDS;
    public static final ForgeConfigSpec.BooleanValue SHOW_SIDE_OVERLAYS;

    static {
        ForgeConfigSpec.Builder builder = new ForgeConfigSpec.Builder();
        MACHINE_SOUNDS = builder.comment("Play the press's quiet stamping sounds.")
                .define("machineSounds", true);
        SHOW_SIDE_OVERLAYS = builder.comment("Show the current item I/O modes on the cabinet's exterior.")
                .define("showSideOverlays", true);
        SPEC = builder.build();
    }

    private ClientConfig() {}
}
