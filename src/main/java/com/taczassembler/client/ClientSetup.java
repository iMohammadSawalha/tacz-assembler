package com.taczassembler.client;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.registry.ModContent;
import com.taczassembler.client.render.PressRenderer;
import com.taczassembler.item.BlueprintItem;
import net.minecraft.client.gui.screens.MenuScreens;
import net.minecraft.client.renderer.item.ItemProperties;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RegisterItemDecorationsEvent;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;

@Mod.EventBusSubscriber(modid = TaczAssemblerMod.ID, bus = Mod.EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
public final class ClientSetup {
    @SubscribeEvent
    public static void registerScreens(FMLClientSetupEvent event) {
        event.enqueueWork(() -> {
            MenuScreens.register(ModContent.MENU.get(), PressScreen::new);
            ItemProperties.register(ModContent.BLUEPRINT.get(),
                    ResourceLocation.fromNamespaceAndPath(TaczAssemblerMod.ID, "imprinted"),
                    (stack, level, entity, seed) -> BlueprintItem.ammoId(stack) != null ? 1F : 0F);
        });
    }

    @SubscribeEvent
    public static void registerDecorators(RegisterItemDecorationsEvent event) {
        event.register(ModContent.BLUEPRINT.get(), new BlueprintDecorator());
    }

    @SubscribeEvent
    public static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ModContent.MASTER.get(), context -> new PressRenderer());
    }

    private ClientSetup() {}
}
