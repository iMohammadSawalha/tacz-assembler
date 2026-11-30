package com.taczassembler.item;

import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.registry.ModContent;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.fml.loading.FMLEnvironment;

public final class BlueprintItem extends Item {
    private static final String AMMO_ID = "AmmoId";

    public BlueprintItem() {
        super(new Properties().stacksTo(1));
    }

    public static boolean isBlank(ItemStack stack) {
        return stack.is(ModContent.BLUEPRINT.get())
                && (stack.getTag() == null || !stack.getTag().contains(AMMO_ID));
    }

    @Nullable
    public static ResourceLocation ammoId(ItemStack stack) {
        if (!stack.is(ModContent.BLUEPRINT.get()) || stack.getTag() == null
                || !stack.getTag().contains(AMMO_ID, Tag.TAG_STRING)) {
            return null;
        }
        return ResourceLocation.tryParse(stack.getTag().getString(AMMO_ID));
    }

    public static ItemStack imprinted(ResourceLocation id) {
        ItemStack stack = new ItemStack(ModContent.BLUEPRINT.get());
        imprint(stack, id);
        return stack;
    }

    public static void imprint(ItemStack stack, ResourceLocation id) {
        stack.getOrCreateTag().putString(AMMO_ID, id.toString());
    }

    @Override
    public Component getName(ItemStack stack) {
        ResourceLocation id = ammoId(stack);
        if (id == null) {
            return super.getName(stack);
        }
        // TACZ resolves ammo names from its client index; a dedicated server only knows the id.
        Component ammo = FMLEnvironment.dist.isClient() ? AmmoRecipes.sample(id).getHoverName() : Component.literal(id.toString());
        return Component.translatable("item.tacz_assembler.ammo_blueprint_imprinted.named", ammo);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        ResourceLocation id = ammoId(stack);
        if (id == null) {
            tooltip.add(Component.translatable("tooltip.tacz_assembler.template.blank").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.tacz_assembler.template.blank_how").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        GunSmithTableRecipe recipe = level == null ? null : AmmoRecipes.find(level.getRecipeManager(), id);
        if (recipe == null) {
            tooltip.add(Component.translatable("tooltip.tacz_assembler.template.no_recipe").withStyle(ChatFormatting.RED));
        } else {
            tooltip.add(Component.translatable("tooltip.tacz_assembler.template.yield", recipe.getOutput().getCount())
                    .withStyle(ChatFormatting.GRAY));
            for (GunSmithTableIngredient ingredient : recipe.getInputs()) {
                ItemStack[] options = ingredient.getIngredient().getItems();
                Component name = options.length == 0 ? Component.literal("?") : options[0].getHoverName();
                tooltip.add(Component.translatable("tooltip.tacz_assembler.template.ingredient", ingredient.getCount(), name)
                        .withStyle(ChatFormatting.DARK_AQUA));
            }
        }
        tooltip.add(Component.literal(id.toString()).withStyle(ChatFormatting.DARK_GRAY));
    }
}
