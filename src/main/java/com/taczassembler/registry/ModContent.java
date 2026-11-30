package com.taczassembler.registry;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.block.PressBlock;
import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressUpperBlockEntity;
import com.taczassembler.crafting.BlueprintCopyRecipe;
import com.taczassembler.crafting.BlueprintWipeRecipe;
import com.taczassembler.inventory.PressInventory;
import com.taczassembler.item.BlueprintItem;
import com.taczassembler.item.ConfigurationCardItem;
import com.taczassembler.item.UpgradeItem;
import com.taczassembler.item.PressItem;
import com.taczassembler.menu.PressMenu;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeSerializer;
import net.minecraft.world.item.crafting.SimpleCraftingRecipeSerializer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraftforge.common.extensions.IForgeMenuType;
import net.minecraftforge.eventbus.api.IEventBus;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

public final class ModContent {
    private static final DeferredRegister<Block> BLOCKS = DeferredRegister.create(ForgeRegistries.BLOCKS, TaczAssemblerMod.ID);
    private static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, TaczAssemblerMod.ID);
    private static final DeferredRegister<BlockEntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.BLOCK_ENTITY_TYPES, TaczAssemblerMod.ID);
    private static final DeferredRegister<MenuType<?>> MENUS = DeferredRegister.create(ForgeRegistries.MENU_TYPES, TaczAssemblerMod.ID);
    private static final DeferredRegister<RecipeSerializer<?>> SERIALIZERS = DeferredRegister.create(ForgeRegistries.RECIPE_SERIALIZERS, TaczAssemblerMod.ID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, TaczAssemblerMod.ID);
    private static final DeferredRegister<CreativeModeTab> TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, TaczAssemblerMod.ID);

    public static final RegistryObject<Block> PRESS = BLOCKS.register("ammunition_press", PressBlock::new);
    public static final RegistryObject<Item> PRESS_ITEM = ITEMS.register("ammunition_press",
            () -> new PressItem(PRESS.get()));
    public static final RegistryObject<Item> BLUEPRINT = ITEMS.register("ammo_blueprint", BlueprintItem::new);
    public static final RegistryObject<Item> SPEED_UPGRADE = ITEMS.register("speed_upgrade",
            () -> new UpgradeItem(UpgradeItem.Kind.SPEED, PressInventory.UPGRADE_LIMIT));
    public static final RegistryObject<Item> EFFICIENCY_UPGRADE = ITEMS.register("efficiency_upgrade",
            () -> new UpgradeItem(UpgradeItem.Kind.EFFICIENCY, PressInventory.UPGRADE_LIMIT));
    public static final RegistryObject<Item> PARALLEL_UPGRADE = ITEMS.register("parallel_upgrade",
            () -> new UpgradeItem(UpgradeItem.Kind.PARALLEL, PressInventory.PARALLEL_LIMIT));
    public static final RegistryObject<Item> MUFFLER_UPGRADE = ITEMS.register("muffler_upgrade",
            () -> new UpgradeItem(UpgradeItem.Kind.MUFFLER, 1));
    public static final RegistryObject<SoundEvent> WORKING_SOUND = sound("ammunition_press.working");
    public static final RegistryObject<SoundEvent> STAMP_SOUND = sound("ammunition_press.stamp");
    public static final RegistryObject<SoundEvent> DONE_SOUND = sound("ammunition_press.done");
    public static final RegistryObject<Item> CONFIGURATION_CARD = ITEMS.register("configuration_card", ConfigurationCardItem::new);
    public static final RegistryObject<BlockEntityType<PressBlockEntity>> MASTER = ENTITIES.register("ammunition_press",
            () -> BlockEntityType.Builder.of(PressBlockEntity::new, PRESS.get()).build(null));
    public static final RegistryObject<BlockEntityType<PressUpperBlockEntity>> UPPER = ENTITIES.register("ammunition_press_upper",
            () -> BlockEntityType.Builder.of(PressUpperBlockEntity::new, PRESS.get()).build(null));

    public static final RegistryObject<RecipeSerializer<BlueprintCopyRecipe>> BLUEPRINT_COPY = SERIALIZERS.register("blueprint_copy",
            () -> new SimpleCraftingRecipeSerializer<>(BlueprintCopyRecipe::new));
    public static final RegistryObject<RecipeSerializer<BlueprintWipeRecipe>> BLUEPRINT_WIPE = SERIALIZERS.register("blueprint_wipe",
            () -> new SimpleCraftingRecipeSerializer<>(BlueprintWipeRecipe::new));

    public static final RegistryObject<MenuType<PressMenu>> MENU = MENUS.register("ammunition_press",
            () -> IForgeMenuType.create(PressMenu::new));

    static {
        TABS.register("main", () -> CreativeModeTab.builder()
                .title(Component.translatable("itemGroup.tacz_assembler"))
                .icon(() -> new ItemStack(PRESS_ITEM.get()))
                .displayItems((parameters, output) -> {
                    output.accept(PRESS_ITEM.get());
                    output.accept(BLUEPRINT.get());
                    output.accept(SPEED_UPGRADE.get());
                    output.accept(EFFICIENCY_UPGRADE.get());
                    output.accept(PARALLEL_UPGRADE.get());
                    output.accept(MUFFLER_UPGRADE.get());
                    output.accept(CONFIGURATION_CARD.get());
                })
                .build());
    }

    private static RegistryObject<SoundEvent> sound(String name) {
        return SOUNDS.register(name, () -> SoundEvent.createVariableRangeEvent(
                ResourceLocation.fromNamespaceAndPath(TaczAssemblerMod.ID, name)));
    }

    public static void register(IEventBus bus) {
        SOUNDS.register(bus);
        BLOCKS.register(bus);
        ITEMS.register(bus);
        ENTITIES.register(bus);
        MENUS.register(bus);
        SERIALIZERS.register(bus);
        TABS.register(bus);
    }

    private ModContent() {}
}
