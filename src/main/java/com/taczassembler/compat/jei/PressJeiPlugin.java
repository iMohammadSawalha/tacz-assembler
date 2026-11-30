package com.taczassembler.compat.jei;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.client.PressScreen;
import com.taczassembler.crafting.AmmoCosts;
import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.crafting.BatchSettings;
import com.taczassembler.inventory.PressInventory;
import com.taczassembler.item.BlueprintItem;
import com.taczassembler.registry.ModContent;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.constants.RecipeTypes;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.handlers.IGuiClickableArea;
import mezz.jei.api.gui.handlers.IGuiContainerHandler;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.ingredients.subtypes.IIngredientSubtypeInterpreter;
import mezz.jei.api.recipe.IFocusFactory;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.registration.IGuiHandlerRegistration;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import mezz.jei.api.registration.ISubtypeRegistration;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.core.NonNullList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingBookCategory;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.ShapelessRecipe;
import net.minecraftforge.common.crafting.StrictNBTIngredient;

@JeiPlugin
public final class PressJeiPlugin implements IModPlugin {
    private static final ResourceLocation ID = ResourceLocation.parse(TaczAssemblerMod.ID + ":ammunition_press");
    private static final RecipeType<GunSmithTableRecipe> TYPE = new RecipeType<>(ID, GunSmithTableRecipe.class);
    private static Category category;

    @Override
    public ResourceLocation getPluginUid() {
        return ID;
    }

    @Override
    public void registerItemSubtypes(ISubtypeRegistration registration) {
        registration.registerSubtypeInterpreter(ModContent.BLUEPRINT.get(), (stack, context) -> {
            ResourceLocation ammo = BlueprintItem.ammoId(stack);
            return ammo == null ? IIngredientSubtypeInterpreter.NONE : ammo.toString();
        });
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        category = new Category(registration.getJeiHelpers().getGuiHelper());
        registration.addRecipeCategories(category);
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        // JEI re-runs plugin registration when the client receives new recipes and tags.
        registration.addRecipes(TYPE, currentRecipes());
        registration.addRecipes(RecipeTypes.CRAFTING, templateCraftingExamples());
        registration.addIngredientInfo(ModContent.BLUEPRINT.get(),
                Component.translatable("jei.tacz_assembler.imprinting"),
                Component.translatable("jei.tacz_assembler.blueprint_copy"),
                Component.translatable("jei.tacz_assembler.blueprint_wipe"));
    }

    /** Display-only copies of the special copy/wipe recipes, one pair per imprintable ammo. */
    private static List<CraftingRecipe> templateCraftingExamples() {
        List<CraftingRecipe> examples = new ArrayList<>();
        ItemStack blank = new ItemStack(ModContent.BLUEPRINT.get());
        for (GunSmithTableRecipe recipe : currentRecipes()) {
            ResourceLocation ammo = AmmoRecipes.ammoId(recipe.getOutput());
            if (ammo == null) {
                continue;
            }
            ItemStack imprinted = BlueprintItem.imprinted(ammo);
            String suffix = ammo.getNamespace() + "_" + ammo.getPath();
            examples.add(new ShapelessRecipe(ResourceLocation.parse(TaczAssemblerMod.ID + ":jei/copy/" + suffix), "",
                    CraftingBookCategory.MISC, imprinted.copy(),
                    NonNullList.of(Ingredient.EMPTY, StrictNBTIngredient.of(imprinted), StrictNBTIngredient.of(blank))));
            examples.add(new ShapelessRecipe(ResourceLocation.parse(TaczAssemblerMod.ID + ":jei/wipe/" + suffix), "",
                    CraftingBookCategory.MISC, blank.copy(), NonNullList.of(Ingredient.EMPTY, StrictNBTIngredient.of(imprinted))));
        }
        return examples;
    }

    private static List<GunSmithTableRecipe> currentRecipes() {
        var level = Minecraft.getInstance().level;
        return level == null ? List.of() : AmmoRecipes.all(level.getRecipeManager()).stream()
                .filter(recipe -> PressInventory.fitsEmptyOutput(recipe.getOutput()))
                .toList();
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addRecipeCatalyst(ModContent.PRESS_ITEM.get(), TYPE);
    }

    @Override
    public void registerGuiHandlers(IGuiHandlerRegistration registration) {
        registration.addGuiContainerHandler(PressScreen.class, new IGuiContainerHandler<>() {
            @Override
            public List<Rect2i> getGuiExtraAreas(PressScreen screen) {
                return screen.extraAreas();
            }

            @Override
            public Collection<IGuiClickableArea> getGuiClickableAreas(PressScreen screen, double mouseX, double mouseY) {
                return List.of(new IGuiClickableArea() {
                    @Override
                    public Rect2i getArea() {
                        return new Rect2i(PressScreen.PROGRESS_X, PressScreen.PROGRESS_Y,
                                PressScreen.PROGRESS_WIDTH, PressScreen.PROGRESS_HEIGHT);
                    }

                    @Override
                    public boolean isTooltipEnabled() {
                        return false;
                    }

                    @Override
                    public void onClick(IFocusFactory focusFactory, IRecipesGui gui) {
                        var recipe = screen.getMenu().recipe();
                        if (recipe == null || category == null) {
                            gui.showTypes(List.of(TYPE));
                        } else {
                            // Open the press category on the selected recipe, not every use of the template.
                            gui.showRecipes(category, List.of(recipe), List.of());
                        }
                    }
                });
            }
        });
    }

    private static final class Category implements IRecipeCategory<GunSmithTableRecipe> {
        private static final int INGREDIENTS_PER_ROW = 5;
        private final IDrawable icon;
        private final int height;

        private Category(IGuiHelper gui) {
            icon = gui.createDrawableItemLike(ModContent.PRESS_ITEM.get());
            int ingredients = currentRecipes().stream().mapToInt(recipe -> recipe.getInputs().size()).max().orElse(1);
            int rows = Math.max(1, (ingredients + INGREDIENTS_PER_ROW - 1) / INGREDIENTS_PER_ROW);
            height = 18 * rows + 23;
        }

        @Override
        public RecipeType<GunSmithTableRecipe> getRecipeType() {
            return TYPE;
        }

        @Override
        public Component getTitle() {
            return Component.translatable("block.tacz_assembler.ammunition_press");
        }

        @Override
        public int getWidth() {
            return 158;
        }

        @Override
        public int getHeight() {
            return height;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public ResourceLocation getRegistryName(GunSmithTableRecipe recipe) {
            return recipe.getId();
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder layout, GunSmithTableRecipe recipe, IFocusGroup focuses) {
            layout.addSlot(RecipeIngredientRole.INPUT, 2, 3).setStandardSlotBackground()
                    .addItemStack(BlueprintItem.imprinted(AmmoRecipes.ammoId(recipe.getOutput())));
            List<GunSmithTableIngredient> inputs = recipe.getInputs();
            for (int index = 0; index < inputs.size(); index++) {
                GunSmithTableIngredient entry = inputs.get(index);
                layout.addSlot(RecipeIngredientRole.INPUT, 25 + index % INGREDIENTS_PER_ROW * 18,
                                3 + index / INGREDIENTS_PER_ROW * 18)
                        .setStandardSlotBackground()
                        .addItemStacks(Arrays.stream(entry.getIngredient().getItems())
                                .map(stack -> stack.copyWithCount(entry.getCount())).toList());
            }
            layout.addSlot(RecipeIngredientRole.OUTPUT, 137, 3).setOutputSlotBackground()
                    .addItemStack(recipe.getOutput().copy());
        }

        @Override
        public void draw(GunSmithTableRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double x, double y) {
            var font = Minecraft.getInstance().font;
            graphics.drawString(font, "→", 119, 8, 0x5A4B31, false);
            BatchSettings settings = AmmoCosts.base(recipe);
            NumberFormat formatter = NumberFormat.getIntegerInstance();
            graphics.drawString(font, Component.translatable("gui.tacz_assembler.batch_cost",
                            formatter.format(settings.ticks()), formatter.format(settings.energy())),
                    2, height - 11, 0x404040, false);
        }
    }
}
