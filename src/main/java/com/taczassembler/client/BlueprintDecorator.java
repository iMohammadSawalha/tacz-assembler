package com.taczassembler.client;

import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.item.BlueprintItem;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.client.IItemDecorator;

/** Draws the imprinted ammo's own icon in the bottom-right corner of an Ammo Template, in every slot. */
public final class BlueprintDecorator implements IItemDecorator {
    private final Map<ResourceLocation, ItemStack> icons = new HashMap<>();

    @Override
    public boolean render(GuiGraphics graphics, Font font, ItemStack stack, int x, int y) {
        ResourceLocation id = BlueprintItem.ammoId(stack);
        if (id == null) {
            return false;
        }
        ItemStack icon = icons.computeIfAbsent(id, AmmoRecipes::sample);
        graphics.pose().pushPose();
        graphics.pose().translate(x + 8, y + 8, 100);
        graphics.pose().scale(0.5F, 0.5F, 0.5F);
        graphics.renderItem(icon, 0, 0);
        graphics.pose().popPose();
        return true;
    }
}
