package com.taczassembler;

import com.taczassembler.config.CommonConfig;
import com.taczassembler.config.ClientConfig;
import com.taczassembler.registry.ModContent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;

@Mod(TaczAssemblerMod.ID)
public final class TaczAssemblerMod {
    public static final String ID = "tacz_assembler";

    public TaczAssemblerMod(FMLJavaModLoadingContext context) {
        ModContent.register(context.getModEventBus());
        context.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);
        context.registerConfig(ModConfig.Type.COMMON, CommonConfig.SPEC);
        context.registerConfig(ModConfig.Type.SERVER, CommonConfig.SERVER_SPEC);
    }
}
