package com.taczassembler.gametest;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressControls.Face;
import com.taczassembler.blockentity.PressControls.Mode;
import com.taczassembler.blockentity.PressControls.Redstone;
import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.config.CommonConfig;
import com.taczassembler.crafting.AmmoBoxes;
import com.taczassembler.crafting.AmmoCosts;
import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.crafting.BatchSettings;
import com.taczassembler.crafting.InputAllocation;
import com.taczassembler.block.PressBlock;
import com.taczassembler.item.ConfigurationCardItem;
import com.taczassembler.item.BlueprintItem;
import com.taczassembler.tools.PressTools;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import com.taczassembler.menu.PressMenu;
import com.taczassembler.registry.ModContent;
import com.mojang.authlib.GameProfile;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;
import net.minecraftforge.items.IItemHandler;

import static com.taczassembler.gametest.PressGameTests.BASE;
import static com.taczassembler.inventory.PressInventory.*;

@GameTestHolder(TaczAssemblerMod.ID)
@PrefixGameTestTemplate(false)
public final class PressProductionGameTests {
    private static final ResourceLocation NINE_MM = ResourceLocation.parse("tacz:9mm");
    private static final ResourceLocation TWELVE_GAUGE = ResourceLocation.parse("tacz:12g");

    @GameTest(template = "empty")
    public static void inventoryConsumesExactlyAndChecksBatchSize(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        var inventory = machine.inventory();
        // A stack above its item's max size (possible after a gunpack changes stack limits) must still lose exactly n.
        inventory.setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 100));
        inventory.consume(INPUT, 70);
        test.assertTrue(inventory.getStackInSlot(INPUT).getCount() == 30, "consume() did not remove the exact count");
        inventory.consume(INPUT, 30);
        test.assertTrue(inventory.getStackInSlot(INPUT).isEmpty(), "consume() left an empty stack behind");
        test.assertTrue(inventory.canEverHold(new ItemStack(Items.COPPER_INGOT, 192))
                && !inventory.canEverHold(new ItemStack(Items.COPPER_INGOT, 193))
                && !inventory.canEverHold(new ItemStack(Items.ENDER_PEARL, 49)),
                "Batch size check ignores the three-slot output buffer");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void autoInputKeepsRoomForEveryIngredient(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        BlockPos supply = BASE.relative(Face.BACK.direction(machine.facing()));
        test.setBlock(supply, Blocks.CHEST);
        ChestBlockEntity supplier = (ChestBlockEntity) test.getBlockEntity(supply);
        for (int slot = 0; slot < 6; slot++) {
            supplier.setItem(slot, new ItemStack(Items.COPPER_INGOT, 64));
        }
        supplier.setItem(6, new ItemStack(Items.GUNPOWDER, 64));
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        machine.cycleMode(Face.BACK);
        machine.toggleAutoPull();
        test.runAfterDelay(41, () -> {
            int copper = 0;
            int gunpowder = 0;
            for (ItemStack held : machine.inventory().inputs()) {
                copper += held.is(Items.COPPER_INGOT) ? held.getCount() : 0;
                gunpowder += held.is(Items.GUNPOWDER) ? held.getCount() : 0;
            }
            // Two 9 mm batches: 20 copper and 4 gunpowder, and never a rack full of copper.
            test.assertTrue(copper == 20 && gunpowder == 4, "Auto-input pulled " + copper + " copper and " + gunpowder + " gunpowder");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void autoInputTakesWholeBatchesOrNothing(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        BlockPos supply = BASE.relative(Face.BACK.direction(machine.facing()));
        test.setBlock(supply, Blocks.CHEST);
        ChestBlockEntity supplier = (ChestBlockEntity) test.getBlockEntity(supply);
        // Half a batch: another machine could finish it, so this one must leave it alone.
        supplier.setItem(0, new ItemStack(Items.COPPER_INGOT, 10));
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        machine.cycleMode(Face.BACK);
        machine.toggleAutoPull();
        test.runAfterDelay(21, () -> {
            test.assertTrue(supplier.getItem(0).getCount() == 10 && machine.inventory().inputs().stream().allMatch(ItemStack::isEmpty),
                    "Auto-input took part of a batch");
            // Renamed copper variants still count toward the same ingredient.
            supplier.setItem(0, ItemStack.EMPTY);
            for (int slot = 0; slot < 6; slot++) {
                ItemStack variant = new ItemStack(Items.COPPER_INGOT, 64);
                variant.setHoverName(net.minecraft.network.chat.Component.literal("Copper " + slot));
                supplier.setItem(slot, variant);
            }
            supplier.setItem(6, new ItemStack(Items.GUNPOWDER, 64));
            test.runAfterDelay(41, () -> {
                int copper = 0;
                int gunpowder = 0;
                for (ItemStack held : machine.inventory().inputs()) {
                    copper += held.is(Items.COPPER_INGOT) ? held.getCount() : 0;
                    gunpowder += held.is(Items.GUNPOWDER) ? held.getCount() : 0;
                }
                test.assertTrue(copper == 20 && gunpowder == 4,
                        "Variants broke the two-batch cap: " + copper + " copper, " + gunpowder + " gunpowder");
                test.succeed();
            });
        });
    }

    @GameTest(template = "empty")
    public static void menuMergesRefreshAndClearingDropsNothing(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        Player player = nearbyPlayer(test, machine);
        PressMenu menu = machine.createMenu(1, player.getInventory(), player);
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 8));
        int before = machine.inventory().version();
        player.getInventory().setItem(9, new ItemStack(Items.COPPER_INGOT, 2));
        menu.quickMoveStack(player, COUNT);
        test.assertTrue(machine.inventory().getStackInSlot(INPUT).getCount() == 10 && machine.inventory().version() != before,
                "An in-place shift-click merge did not refresh the machine");
        machine.clearContent();
        test.assertTrue(machine.inventory().getStackInSlot(INPUT).isEmpty(), "clearContent() kept items");
        test.assertTrue(new com.taczassembler.crafting.BatchSettings(40, 1000).maxTickCost() == 25
                && new com.taczassembler.crafting.BatchSettings(3, 10).maxTickCost() == 4, "maxTickCost is wrong");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void copiesAndWipesTemplates(GameTestHelper test) {
        var level = test.getLevel();
        ResourceLocation nine = ResourceLocation.parse("tacz:9mm");
        ItemStack imprinted = BlueprintItem.imprinted(nine);
        ItemStack blank = new ItemStack(ModContent.BLUEPRINT.get());

        var copyGrid = new net.minecraft.world.inventory.TransientCraftingContainer(new DummyMenu(), 3, 3);
        copyGrid.setItem(0, imprinted.copy());
        copyGrid.setItem(4, blank.copy());
        var copy = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, copyGrid, level);
        test.assertTrue(copy.isPresent() && copy.get() instanceof com.taczassembler.crafting.BlueprintCopyRecipe,
                "Imprinted + blank did not match the copy recipe");
        ItemStack copied = copy.get().assemble(copyGrid, level.registryAccess());
        test.assertTrue(nine.equals(BlueprintItem.ammoId(copied)), "Copy produced the wrong ammo id");
        test.assertTrue(nine.equals(BlueprintItem.ammoId(copy.get().getRemainingItems(copyGrid).get(0))),
                "Copy did not return the original template");

        copyGrid.setItem(8, blank.copy());
        test.assertTrue(level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, copyGrid, level)
                .filter(recipe -> recipe instanceof com.taczassembler.crafting.BlueprintCopyRecipe).isEmpty(),
                "Copy accepted two blanks");

        var wipeGrid = new net.minecraft.world.inventory.TransientCraftingContainer(new DummyMenu(), 3, 3);
        wipeGrid.setItem(2, imprinted.copy());
        var wipe = level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, wipeGrid, level);
        test.assertTrue(wipe.isPresent() && BlueprintItem.isBlank(wipe.get().assemble(wipeGrid, level.registryAccess())),
                "A lone imprinted template did not wipe to blank");
        wipeGrid.setItem(2, blank.copy());
        test.assertTrue(level.getRecipeManager().getRecipeFor(net.minecraft.world.item.crafting.RecipeType.CRAFTING, wipeGrid, level)
                .isEmpty(), "A blank template matched a template recipe on its own");
        test.succeed();
    }

    private static final class DummyMenu extends net.minecraft.world.inventory.AbstractContainerMenu {
        DummyMenu() {
            super(null, -1);
        }

        @Override
        public ItemStack quickMoveStack(net.minecraft.world.entity.player.Player player, int index) {
            return ItemStack.EMPTY;
        }

        @Override
        public boolean stillValid(net.minecraft.world.entity.player.Player player) {
            return true;
        }
    }

    @GameTest(template = "empty")
    public static void loadsPressCraftingRecipe(GameTestHelper test) {
        var recipe = test.getLevel().getRecipeManager().byKey(ResourceLocation.parse("tacz_assembler:ammunition_press"));
        test.assertTrue(recipe.orElse(null) instanceof ShapedRecipe shaped
                && shaped.getResultItem(test.getLevel().registryAccess()).is(ModContent.PRESS_ITEM.get()),
                "press shaped recipe did not load");
        // The middle ingredient is TACZ's Ammunition Workbench only, not its other workbenches.
        var shaped = (ShapedRecipe) recipe.get();
        var middle = shaped.getIngredients().get(4);
        var bench = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("tacz:workbench_a"));
        ItemStack ammoBench = new ItemStack(bench);
        ammoBench.getOrCreateTag().putString("BlockId", "tacz:ammo_workbench");
        ItemStack gunBench = new ItemStack(bench);
        gunBench.getOrCreateTag().putString("BlockId", "tacz:attachment_workbench");
        test.assertTrue(middle.test(ammoBench) && !middle.test(gunBench) && !middle.test(new ItemStack(bench)),
                "The press recipe must take the Ammunition Workbench and nothing else");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void refreshesAmmoIndexWhenRecipesAreReplaced(GameTestHelper test) {
        var loaded = test.getLevel().getRecipeManager();
        var nine = AmmoRecipes.find(loaded, NINE_MM);
        var twelve = AmmoRecipes.find(loaded, TWELVE_GAUGE);
        test.assertTrue(nine != null && twelve != null, "Missing TACZ test recipes");

        var recipes = new RecipeManager();
        recipes.replaceRecipes(List.of(nine));
        var first = AmmoRecipes.all(recipes);
        test.assertTrue(first.equals(List.of(nine)) && first == AmmoRecipes.all(recipes)
                && AmmoRecipes.find(recipes, NINE_MM) == nine, "Initial recipe index was not reused");
        // Same manager, type and number of entries as before, as with a client recipe reload.
        recipes.replaceRecipes(List.of(twelve));
        test.assertTrue(AmmoRecipes.find(recipes, NINE_MM) == null
                && AmmoRecipes.find(recipes, TWELVE_GAUGE) == twelve
                && AmmoRecipes.all(recipes).equals(List.of(twelve)), "Recipe reload retained stale entries");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void craftsNineMillimeter(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        charge(machine, 1000);
        test.runAfterDelay(3, () -> {
            var tag = machine.getUpdatePacket().getTag();
            ItemStack output = ItemStack.of(tag.getCompound("Output"));
            test.assertTrue(tag.getBoolean("Working") && tag.getFloat("Progress") > 0
                    && tag.getInt("ProgressTicks") > 0 && tag.getInt("Duration") == 40
                    && NINE_MM.equals(AmmoRecipes.ammoId(output)) && output.getCount() == 1 && tag.getBoolean("Powered"),
                    "Renderer packet did not describe the working batch");
        });
        test.runAfterDelay(42, () -> {
            checkOutput(test, machine, NINE_MM, 50);
            test.assertTrue(machine.getUpdateTag().getInt("OutputRows") > 0, "The output box did not reflect buffered ammo");
            test.assertTrue(machine.inventory().inputs().stream().allMatch(ItemStack::isEmpty), "Inputs were not consumed");
            test.assertTrue(machine.energyStored() == 0, "Batch did not spend exactly 1,000 FE");
            test.assertTrue(machine.getUpdateTag().getInt("Completed") == 1, "Clients were not told a batch finished");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void craftsTwelveGauge(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(TWELVE_GAUGE));
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 15));
        machine.inventory().setStackInSlot(INPUT + 1, new ItemStack(Items.GUNPOWDER, 6));
        machine.inventory().setStackInSlot(INPUT + 2, new ItemStack(Items.IRON_NUGGET, 18));
        // 39 ingredient items: 400 + 50 x 39 FE over 28 + 39 ticks.
        store(machine, 2350);
        test.runAfterDelay(3, () -> test.assertTrue(machine.settings().ticks() == 67 && machine.settings().energy() == 2350,
                "12 gauge did not get its own cost"));
        test.runAfterDelay(66, () -> checkOutput(test, machine, TWELVE_GAUGE, 0));
        test.runAfterDelay(69, () -> {
            checkOutput(test, machine, TWELVE_GAUGE, 18);
            test.assertTrue(machine.inventory().inputs().stream().allMatch(ItemStack::isEmpty), "12 gauge inputs remain");
            test.assertTrue(machine.energyStored() == 0, "12 gauge batch did not spend exactly 2,350 FE");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void waitsForPowerAndResumes(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        test.runAfterDelay(3, () -> {
            checkOutput(test, machine, NINE_MM, 0);
            test.assertTrue(machine.status() == Status.NO_POWER && machine.progress() == 0, "Started without power");
            charge(machine, 250);
        });
        test.runAfterDelay(18, () -> {
            test.assertTrue(machine.status() == Status.NO_POWER && machine.progress() == 10, "Lost progress on power failure");
            test.assertTrue(machine.inventory().getStackInSlot(INPUT).getCount() == 10, "Consumed inputs before completion");
            var restored = (PressBlockEntity) BlockEntity.loadStatic(machine.getBlockPos(),
                    machine.getBlockState(), machine.saveWithFullMetadata());
            test.assertTrue(restored.progress() == 10 && NINE_MM.equals(BlueprintItem.ammoId(
                    restored.inventory().getStackInSlot(TEMPLATE))), "Saved machine lost its batch or inventory");
            charge(machine, 750);
        });
        test.runAfterDelay(50, () -> {
            checkOutput(test, machine, NINE_MM, 50);
            test.assertTrue(machine.energyStored() == 0, "Resumption spent the wrong FE");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void reportsMissingInputs(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 8));
        charge(machine, 1000);
        test.runAfterDelay(3, () -> {
            test.assertTrue(machine.status() == Status.MISSING_INPUTS && machine.missingIngredient() == 0
                    && machine.missingCount() == 2, "Missing copper count was incorrect");
            test.assertTrue(machine.inventory().getStackInSlot(INPUT).getCount() == 8
                    && machine.energyStored() == 1000, "Missing inputs consumed items or energy");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void allocatesOverlappingIngredients(GameTestHelper test) {
        var broad = new GunSmithTableIngredient(Ingredient.of(Items.COPPER_INGOT, Items.IRON_INGOT), 4);
        var copper = new GunSmithTableIngredient(Ingredient.of(Items.COPPER_INGOT), 4);
        var stacks = List.of(new ItemStack(Items.COPPER_INGOT, 4), new ItemStack(Items.IRON_INGOT, 4));
        var matched = InputAllocation.plan(stacks, List.of(broad, copper));
        test.assertTrue(matched.firstMissing() == -1 && matched.consumed()[0] == 4
                && matched.consumed()[1] == 4, "Broad ingredient took copper required by a specific ingredient");
        var shortfall = InputAllocation.plan(stacks.subList(0, 1), List.of(broad, copper));
        test.assertTrue(shortfall.firstMissing() >= 0 && shortfall.consumed()[0] == 4, "Counted copper twice");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void outputFullConsumesNothing(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        for (int slot = OUTPUT; slot < SPEED; slot++) {
            ItemStack ammo = AmmoRecipes.sample(NINE_MM);
            // Keep 48 total spaces, just shy of a complete 50-round batch.
            ammo.setCount(ammo.getMaxStackSize() - 16);
            machine.inventory().setStackInSlot(slot, ammo);
        }
        charge(machine, 1000);
        test.runAfterDelay(3, () -> {
            test.assertTrue(machine.status() == Status.OUTPUT_FULL, "Started with insufficient output space");
            test.assertTrue(machine.inventory().getStackInSlot(INPUT).getCount() == 10
                    && machine.inventory().getStackInSlot(INPUT + 1).getCount() == 2
                    && machine.energyStored() == 1000, "Full output consumed items or energy");
            machine.inventory().extractItem(OUTPUT + 2, 2, false);
        });
        test.runAfterDelay(45, () -> {
            checkOutput(test, machine, NINE_MM, 3 * AmmoRecipes.sample(NINE_MM).getMaxStackSize());
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void imprintsOnlyRecognizedAmmo(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        Player player = nearbyPlayer(test, machine);
        PressMenu menu = machine.createMenu(1, player.getInventory(), player);
        machine.inventory().setStackInSlot(TEMPLATE, new ItemStack(ModContent.BLUEPRINT.get()));
        ItemStack unknown = AmmoRecipes.sample(ResourceLocation.parse("tacz_assembler:unknown"));
        machine.inventory().setStackInSlot(INPUT, unknown);
        test.assertTrue(!menu.clickMenuButton(player, PressMenu.IMPRINT)
                && BlueprintItem.isBlank(machine.inventory().getStackInSlot(TEMPLATE)), "Unknown ammo imprinted");
        test.assertTrue(machine.inventory().getStackInSlot(INPUT).getCount() == 1, "Unknown sample was consumed");
        machine.inventory().setStackInSlot(INPUT + 5, AmmoRecipes.sample(NINE_MM).copyWithCount(3));
        test.assertTrue(menu.clickMenuButton(player, PressMenu.IMPRINT), "Valid menu button was rejected");
        test.assertTrue(NINE_MM.equals(BlueprintItem.ammoId(machine.inventory().getStackInSlot(TEMPLATE)))
                && machine.inventory().getStackInSlot(INPUT + 5).getCount() == 2, "Imprint changed an incorrect stack");
        test.assertTrue(!menu.clickMenuButton(player, PressMenu.IMPRINT), "Imprinted template was overwritten");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void sidedAutomation(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        test.setBlock(BASE.above(2), Blocks.HOPPER);
        HopperBlockEntity hopper = (HopperBlockEntity) test.getBlockEntity(BASE.above(2));
        hopper.setItem(0, new ItemStack(Items.COPPER_INGOT, 2));

        ItemStack rounds = AmmoRecipes.sample(NINE_MM).copyWithCount(10);
        machine.inventory().addOutput(rounds);
        machine.toggleAutoPush();
        Direction right = Face.RIGHT.direction(machine.facing());
        test.assertTrue(right == Direction.NORTH, "Right should be north when looking at the east-facing console");
        var output = machine.getCapability(ForgeCapabilities.ITEM_HANDLER, right);
        IItemHandler out = output.orElseThrow(() -> new AssertionError("Right port missing"));
        test.assertTrue(out.getSlots() == OUTPUT_COUNT + 1 && out.extractItem(0, 3, false).getCount() == 3,
                "Right could not extract buffered ammo");
        test.assertTrue(out.insertItem(0, new ItemStack(Items.COPPER_INGOT), false).getCount() == 1,
                "Output port accepted insertion");
        machine.cycleMode(Face.RIGHT);
        test.assertTrue(!output.isPresent() && out.extractItem(0, 1, false).isEmpty(), "Changed port remained usable");

        BlockEntity upper = test.getBlockEntity(BASE.above());
        test.assertTrue(!upper.getCapability(ForgeCapabilities.ITEM_HANDLER, machine.facing()).isPresent(),
                "Disabled upper port exposed a capability");
        machine.cycleMode(Face.FRONT);
        IItemHandler front = upper.getCapability(ForgeCapabilities.ITEM_HANDLER, machine.facing())
                .orElseThrow(() -> new AssertionError("Upper front did not forward items"));
        test.assertTrue(front.insertItem(5, new ItemStack(Items.GUNPOWDER), false).isEmpty()
                && front.extractItem(5, 1, false).isEmpty(), "Input port did not enforce direction");
        test.assertTrue(!machine.getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP).isPresent(),
                "Internal joint was exposed as the top port");
        test.runAfterDelay(20, () -> {
            test.assertTrue(machine.inventory().getStackInSlot(INPUT).getCount() == 2 && hopper.isEmpty(),
                    "Hopper above did not insert into the machine inputs");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void autoPushAndPull(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        BlockPos output = BASE.above().relative(Face.RIGHT.direction(machine.facing()));
        BlockPos supply = BASE.relative(Face.BACK.direction(machine.facing()));
        test.setBlock(output, Blocks.CHEST);
        test.setBlock(supply, Blocks.CHEST);
        ChestBlockEntity receiver = (ChestBlockEntity) test.getBlockEntity(output);
        ChestBlockEntity supplier = (ChestBlockEntity) test.getBlockEntity(supply);
        supplier.setItem(0, new ItemStack(Items.COPPER_INGOT, 10));
        supplier.setItem(3, new ItemStack(Items.GUNPOWDER, 2));
        supplier.setItem(1, AmmoRecipes.sample(NINE_MM).copyWithCount(20));
        supplier.setItem(2, new ItemStack(Items.DIRT, 5));
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        machine.inventory().addOutput(AmmoRecipes.sample(NINE_MM).copyWithCount(50));
        machine.cycleMode(Face.BACK);
        machine.toggleAutoPull();
        test.runAfterDelay(21, () -> {
            test.assertTrue(NINE_MM.equals(AmmoRecipes.ammoId(receiver.getItem(0)))
                    && receiver.getItem(0).getCount() == 50, "Right chest did not receive ammo");
            checkOutput(test, machine, NINE_MM, 0);
            test.assertTrue(supplier.getItem(0).isEmpty() && supplier.getItem(3).isEmpty()
                    && machine.inventory().getStackInSlot(INPUT).getCount() == 10,
                    "Auto-pull did not move a full batch from the back chest");
            test.assertTrue(supplier.getItem(1).getCount() == 20 && supplier.getItem(2).getCount() == 5,
                    "Auto-pull took items the recipe does not use");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void menuRoutesStacksAndEnforcesLimits(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        Player player = nearbyPlayer(test, machine);
        PressMenu menu = machine.createMenu(1, player.getInventory(), player);
        player.getInventory().setItem(9, new ItemStack(ModContent.SPEED_UPGRADE.get(), 8));
        player.getInventory().setItem(10, new ItemStack(ModContent.BLUEPRINT.get()));
        player.getInventory().setItem(11, new ItemStack(Items.COPPER_INGOT, 10));
        menu.quickMoveStack(player, COUNT);
        test.assertTrue(machine.inventory().getStackInSlot(SPEED).isEmpty()
                && player.getInventory().getItem(9).getCount() == 8, "Shift-click filled a hidden upgrade slot");
        menu.clickMenuButton(player, PressMenu.FIRST_TAB + PressMenu.Tab.UPGRADES.ordinal());
        menu.quickMoveStack(player, COUNT);
        menu.quickMoveStack(player, COUNT);
        menu.quickMoveStack(player, COUNT + 1);
        menu.quickMoveStack(player, COUNT + 2);
        test.assertTrue(machine.inventory().getStackInSlot(SPEED).getCount() == 4
                && player.getInventory().getItem(9).getCount() == 4
                && BlueprintItem.isBlank(machine.inventory().getStackInSlot(TEMPLATE))
                && machine.inventory().getStackInSlot(INPUT).getCount() == 10, "Shift-click routing or slot limits failed");
        machine.inventory().addOutput(AmmoRecipes.sample(NINE_MM).copyWithCount(10));
        menu.quickMoveStack(player, OUTPUT);
        checkOutput(test, machine, NINE_MM, 0);
        test.assertTrue(NINE_MM.equals(AmmoRecipes.ammoId(player.getInventory().getItem(8))), "Output did not shift to player");
        test.assertTrue(menu.value(PressMenu.Field.CAPACITY) == 100_000, "Menu data truncated capacity");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void sideTabsValidateControlsAndKeepProductionSlotsActive(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        Player player = nearbyPlayer(test, machine);
        PressMenu menu = machine.createMenu(1, player.getInventory(), player);
        int back = Face.BACK.ordinal();
        test.assertTrue(!menu.getSlot(SPEED).isActive()
                && !menu.clickMenuButton(player, PressMenu.FIRST_REVERSE_FACE + back),
                "Closed tabs still exposed their controls");

        test.assertTrue(menu.clickMenuButton(player, PressMenu.FIRST_TAB + PressMenu.Tab.SIDES.ordinal())
                && menu.clickMenuButton(player, PressMenu.FIRST_REVERSE_FACE + back)
                && machine.mode(Face.BACK) == Mode.BOTH
                && menu.clickMenuButton(player, PressMenu.FIRST_FACE + back)
                && machine.mode(Face.BACK) == Mode.OFF,
                "Side controls did not cycle both ways");
        test.assertTrue(!menu.clickMenuButton(player, PressMenu.REDSTONE), "Sides accepted a redstone command");
        test.assertTrue(menu.clickMenuButton(player, PressMenu.FIRST_TAB + PressMenu.Tab.UPGRADES.ordinal())
                && menu.getSlot(SPEED).isActive() && menu.getSlot(EFFICIENCY).isActive()
                && menu.getSlot(TEMPLATE).isActive() && menu.getSlot(INPUT).isActive() && menu.getSlot(OUTPUT).isActive(),
                "Open upgrades hid production slots or failed to enable upgrades");
        test.assertTrue(menu.clickMenuButton(player, PressMenu.FIRST_TAB + PressMenu.Tab.REDSTONE.ordinal())
                && !menu.getSlot(SPEED).isActive() && menu.clickMenuButton(player, PressMenu.REDSTONE)
                && machine.redstone() == Redstone.WITH_SIGNAL,
                "Redstone tab did not guard or apply its control");
        test.assertTrue(menu.clickMenuButton(player, PressMenu.FIRST_REDSTONE + Redstone.WITHOUT_SIGNAL.ordinal())
                && machine.redstone() == Redstone.WITHOUT_SIGNAL
                && menu.clickMenuButton(player, PressMenu.FIRST_REDSTONE + Redstone.ALWAYS.ordinal())
                && machine.redstone() == Redstone.ALWAYS
                && !menu.clickMenuButton(player, PressMenu.FIRST_REDSTONE + Redstone.values().length),
                "Redstone buttons did not select their mode directly");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void upgradesAdjustDurationAndExactEnergy(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        machine.inventory().setStackInSlot(SPEED, new ItemStack(ModContent.SPEED_UPGRADE.get(), 2));
        machine.inventory().setStackInSlot(EFFICIENCY, new ItemStack(ModContent.EFFICIENCY_UPGRADE.get()));
        BatchSettings settings = machine.settings();
        test.assertTrue(settings.ticks() == 24 && settings.energy() == 850, "Unexpected upgraded settings");
        test.assertTrue(settings.costAt(0) > new BatchSettings(40, 1000).costAt(0), "Speed did not increase draw");
        charge(machine, 1000);
        test.runAfterDelay(20, () -> checkOutput(test, machine, NINE_MM, 0));
        test.runAfterDelay(26, () -> {
            checkOutput(test, machine, NINE_MM, 50);
            test.assertTrue(machine.energyStored() == 150, "Upgraded batch did not draw exactly 850 FE");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void redstoneModesReadBothHalves(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        charge(machine, 1000);
        machine.cycleRedstone();
        BlockPos signal = BASE.above().relative(Face.BACK.direction(machine.facing()));
        test.runAfterDelay(3, () -> {
            test.assertTrue(machine.status() == Status.REDSTONE_PAUSED && machine.progress() == 0, "With signal ran unpowered");
            test.setBlock(signal, Blocks.REDSTONE_BLOCK);
        });
        test.runAfterDelay(8, () -> {
            test.assertTrue(machine.status() == Status.WORKING && machine.progress() > 0, "Upper signal was ignored");
            machine.cycleRedstone();
        });
        test.runAfterDelay(12, () -> {
            test.assertTrue(machine.status() == Status.REDSTONE_PAUSED, "Without signal ran while powered");
            test.setBlock(signal, Blocks.AIR);
        });
        test.runAfterDelay(17, () -> {
            test.assertTrue(machine.status() == Status.WORKING, "Without signal did not resume");
            machine.cycleRedstone();
            test.setBlock(signal, Blocks.REDSTONE_BLOCK);
        });
        test.runAfterDelay(50, () -> {
            checkOutput(test, machine, NINE_MM, 50);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void preservesConfigurationAndDropsInventory(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        machine.cycleMode(Face.BACK);
        machine.cycleRedstone();
        machine.toggleAutoPull();
        var restored = (PressBlockEntity) BlockEntity.loadStatic(machine.getBlockPos(),
                machine.getBlockState(), machine.saveWithFullMetadata());
        test.assertTrue(restored.mode(Face.BACK) == Mode.IN
                && restored.redstone() == machine.redstone() && restored.autoPull(), "Saved controls did not round-trip");
        test.getLevel().destroyBlock(test.absolutePos(BASE.above()), true);
        test.assertBlockPresent(Blocks.AIR, BASE);
        // Not harvested by a player: the template drops loose, the settings still ride on the item.
        test.assertItemEntityCountIs(ModContent.BLUEPRINT.get(), BASE, 2.0, 1);
        test.assertItemEntityCountIs(Items.COPPER_INGOT, BASE, 2.0, 10);
        test.assertItemEntityCountIs(Items.GUNPOWDER, BASE, 2.0, 2);
        CompoundTag data = BlockItem.getBlockEntityData(droppedCabinet(test));
        test.assertTrue(data != null && data.getInt("Redstone") == Redstone.WITH_SIGNAL.ordinal()
                && data.getBoolean("AutoPull") && !data.contains("Inventory"), "Dropped cabinet lost its settings");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void harvestedLowerKeepsChargeUpgradesAndSettings(GameTestHelper test) {
        harvestAndReplace(test, BASE);
    }

    @GameTest(template = "empty")
    public static void harvestedUpperKeepsChargeUpgradesAndSettings(GameTestHelper test) {
        harvestAndReplace(test, BASE.above());
    }

    private static void harvestAndReplace(GameTestHelper test, BlockPos target) {
        PressBlockEntity machine = nineMillimeter(test);
        charge(machine, 900);
        machine.inventory().setStackInSlot(SPEED, new ItemStack(ModContent.SPEED_UPGRADE.get(), 2));
        machine.inventory().setStackInSlot(PARALLEL, new ItemStack(ModContent.PARALLEL_UPGRADE.get()));
        machine.inventory().setStackInSlot(MUFFLER, new ItemStack(ModContent.MUFFLER_UPGRADE.get()));
        machine.adjustStockLimit(128);
        machine.cycleRedstone();
        ServerPlayer miner = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "Miner"));
        miner.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        test.assertTrue(miner.gameMode.destroyBlock(test.absolutePos(target)), "Mining failed");
        test.assertItemEntityCountIs(ModContent.PRESS_ITEM.get(), BASE, 2.0, 1);
        test.assertItemEntityCountIs(Items.COPPER_INGOT, BASE, 2.0, 10);
        test.assertItemEntityCountIs(ModContent.BLUEPRINT.get(), BASE, 2.0, 0);
        test.assertItemEntityCountIs(ModContent.SPEED_UPGRADE.get(), BASE, 2.0, 0);
        test.assertItemEntityCountIs(ModContent.MUFFLER_UPGRADE.get(), BASE, 2.0, 0);
        ItemStack cabinet = droppedCabinet(test).copy();
        test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(test.absolutePos(BASE)).inflate(3))
                .forEach(ItemEntity::discard);

        Player placer = test.makeMockSurvivalPlayer();
        placer.setYRot(90);
        placer.setItemInHand(InteractionHand.MAIN_HAND, cabinet);
        BlockPos floor = test.absolutePos(BASE.below());
        var hit = new BlockHitResult(Vec3.atBottomCenterOf(test.absolutePos(BASE)), Direction.UP, floor, false);
        test.assertTrue(cabinet.useOn(new UseOnContext(placer, InteractionHand.MAIN_HAND, hit)).consumesAction(),
                "Could not place the harvested cabinet");
        PressBlockEntity placed = (PressBlockEntity) test.getBlockEntity(BASE);
        test.assertTrue(placed.energyStored() == 900, "Charge was not kept, got " + placed.energyStored());
        test.assertTrue(placed.inventory().getStackInSlot(SPEED).getCount() == 2
                && placed.inventory().getStackInSlot(PARALLEL).getCount() == 1
                && placed.inventory().getStackInSlot(MUFFLER).getCount() == 1, "Upgrades were not kept");
        test.assertTrue(NINE_MM.equals(BlueprintItem.ammoId(placed.inventory().getStackInSlot(TEMPLATE))), "Template was not kept");
        test.assertTrue(placed.inventory().inputs().stream().allMatch(ItemStack::isEmpty), "Inputs were carried in the item");
        test.assertTrue(placed.stockLimit() == 128 && placed.redstone() == Redstone.WITH_SIGNAL, "Settings were not kept");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void plainCabinetDropsStackableItem(GameTestHelper test) {
        place(test);
        test.getLevel().destroyBlock(test.absolutePos(BASE), true);
        test.assertTrue(BlockItem.getBlockEntityData(droppedCabinet(test)) == null, "A fresh cabinet dropped with data");
        test.succeed();
    }

    private static ItemStack droppedCabinet(GameTestHelper test) {
        return test.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(test.absolutePos(BASE)).inflate(3)).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(ModContent.PRESS_ITEM.get())).findFirst()
                .orElseThrow(() -> new AssertionError("No cabinet item dropped"));
    }

    @GameTest(template = "empty")
    public static void costsFollowRecipeSizeAndOverrides(GameTestHelper test) {
        RecipeManager recipes = test.getLevel().getRecipeManager();
        BatchSettings nine = AmmoCosts.base(AmmoRecipes.find(recipes, NINE_MM));
        BatchSettings bmg = AmmoCosts.base(AmmoRecipes.find(recipes, ResourceLocation.parse("tacz:50bmg")));
        test.assertTrue(nine.ticks() == 40 && nine.energy() == 1000, "9 mm should cost 1,000 FE over 40 ticks");
        test.assertTrue(bmg.ticks() == 28 + 143 && bmg.energy() == 400 + 50 * 143, "50 BMG should cost more");
        test.assertTrue(AmmoCosts.parse("tacz:45acp=777,33") != null && AmmoCosts.parse("tacz:45acp=777") == null
                && AmmoCosts.parse("tacz:45acp=777,4") == null && AmmoCosts.parse("=1,9") == null, "Override parsing is wrong");
        addOverride("tacz:45acp=777,33");
        try {
            BatchSettings acp = AmmoCosts.base(AmmoRecipes.find(recipes, ResourceLocation.parse("tacz:45acp")));
            test.assertTrue(acp.ticks() == 33 && acp.energy() == 777, "Override was ignored");
        } finally {
            removeOverride("tacz:45acp=777,33");
        }
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void parallelUpgradeRunsSeveralBatches(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 30));
        machine.inventory().setStackInSlot(INPUT + 1, new ItemStack(Items.GUNPOWDER, 6));
        machine.inventory().setStackInSlot(PARALLEL, new ItemStack(ModContent.PARALLEL_UPGRADE.get(), 2));
        store(machine, 3000);
        test.runAfterDelay(3, () -> test.assertTrue(machine.settings().batches() == 3 && machine.settings().energy() == 3000
                && machine.settings().ticks() == 40, "Expected three batches at once for 3,000 FE"));
        test.runAfterDelay(42, () -> {
            checkOutput(test, machine, NINE_MM, 150);
            test.assertTrue(machine.inventory().inputs().stream().allMatch(ItemStack::isEmpty), "Parallel run left inputs");
            test.assertTrue(machine.energyStored() == 0, "Parallel run did not spend exactly 3,000 FE");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void parallelRunFitsInputsAndOutputRoom(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 40));
        machine.inventory().setStackInSlot(INPUT + 1, new ItemStack(Items.GUNPOWDER, 8));
        machine.inventory().setStackInSlot(PARALLEL, new ItemStack(ModContent.PARALLEL_UPGRADE.get(), 3));
        // Inputs cover four batches, but the buffered rounds leave room for exactly two (100 rounds).
        ItemStack round = AmmoRecipes.sample(NINE_MM);
        int stack = Math.min(64, round.getMaxStackSize());
        machine.inventory().setStackInSlot(OUTPUT, round.copyWithCount(stack));
        machine.inventory().setStackInSlot(OUTPUT + 1, round.copyWithCount(2 * stack - 100));
        store(machine, 10_000);
        test.runAfterDelay(3, () -> test.assertTrue(machine.settings().batches() == 2,
                "Should run the two batches the output room allows, got " + machine.settings().batches()));
        test.runAfterDelay(42, () -> {
            checkOutput(test, machine, NINE_MM, 3 * Math.min(64, AmmoRecipes.sample(NINE_MM).getMaxStackSize()));
            test.assertTrue(machine.inventory().getStackInSlot(INPUT).getCount() == 20, "Wrong copper left");
            test.succeed();
        });
    }

    @GameTest(template = "empty", timeoutTicks = 200)
    public static void stockLimitPausesNewBatches(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 20));
        machine.inventory().setStackInSlot(INPUT + 1, new ItemStack(Items.GUNPOWDER, 4));
        machine.adjustStockLimit(50);
        store(machine, 2000);
        test.runAfterDelay(60, () -> {
            checkOutput(test, machine, NINE_MM, 50);
            test.assertTrue(machine.status() == Status.STOCK_FULL && machine.progress() == 0, "Ran past the stock limit");
            test.assertTrue(machine.energyStored() == 1000, "Paused machine spent energy");
            for (int slot = OUTPUT; slot < SPEED; slot++) {
                machine.inventory().setStackInSlot(slot, ItemStack.EMPTY);
            }
        });
        test.runAfterDelay(90, () -> {
            test.assertTrue(machine.status() == Status.WORKING || machine.inventory().getStackInSlot(INPUT).isEmpty(),
                    "Did not resume once the stock was used");
            test.succeed();
        });
    }


    @GameTest(template = "empty")
    public static void harvestWithoutBlockDropsSpillsTemplateAndUpgrades(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        machine.inventory().setStackInSlot(SPEED, new ItemStack(ModContent.SPEED_UPGRADE.get(), 2));
        ServerPlayer miner = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "Miner"));
        miner.gameMode.changeGameModeForPlayer(GameType.SURVIVAL);
        miner.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_PICKAXE));
        var rule = test.getLevel().getGameRules().getRule(GameRules.RULE_DOBLOCKDROPS);
        rule.set(false, test.getLevel().getServer());
        try {
            test.assertTrue(miner.gameMode.destroyBlock(test.absolutePos(BASE)), "Mining failed");
        } finally {
            rule.set(true, test.getLevel().getServer());
        }
        test.runAfterDelay(5, () -> {
            test.assertItemEntityCountIs(ModContent.PRESS_ITEM.get(), BASE, 2.0, 0);
            test.assertItemEntityCountIs(ModContent.BLUEPRINT.get(), BASE, 2.0, 1);
            test.assertItemEntityCountIs(ModContent.SPEED_UPGRADE.get(), BASE, 2.0, 2);
            test.assertItemEntityCountIs(Items.COPPER_INGOT, BASE, 2.0, 10);
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void stockIsCountedBeforeTheFirstRunAfterLoading(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        BlockPos stock = BASE.relative(Face.RIGHT.direction(machine.facing()));
        test.setBlock(stock, Blocks.CHEST);
        ((ChestBlockEntity) test.getBlockEntity(stock)).setItem(0, AmmoRecipes.sample(NINE_MM).copyWithCount(64));
        CompoundTag tag = machine.saveWithoutMetadata();
        tag.putInt("StockLimit", 64);
        tag.putInt("Energy", 2000);
        machine.load(tag);
        test.runAfterDelay(3, () -> {
            test.assertTrue(machine.status() == Status.STOCK_FULL && machine.progress() == 0
                    && machine.stockCount() == 64, "Started a run past the stock limit after loading");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void parallelRunFitsTheEnergyBuffer(GameTestHelper test) {
        // 762x25 at 2,000,000 FE over 40 ticks draws 50,000 FE/t per batch; the 100,000 FE buffer feeds two, not three.
        addOverride("tacz:762x25=2000000,40");
        PressBlockEntity machine = place(test);
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(ResourceLocation.parse("tacz:762x25")));
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 30));
        machine.inventory().setStackInSlot(INPUT + 1, new ItemStack(Items.GUNPOWDER, 6));
        machine.inventory().setStackInSlot(PARALLEL, new ItemStack(ModContent.PARALLEL_UPGRADE.get(), 2));
        store(machine, 100_000);
        test.runAfterDelay(3, () -> {
            try {
                test.assertTrue(machine.status() != Status.BUFFER_TOO_SMALL && machine.settings().batches() == 2,
                        "Expected a two-batch run, got " + machine.settings().batches() + " / " + machine.status());
            } finally {
                removeOverride("tacz:762x25=2000000,40");
            }
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void comparatorThroughBlockClearsWhenRemoved(GameTestHelper test) {
        // Reads the upper half through stone, so only the removal notification can clear it.
        PressBlockEntity machine = place(test);
        Direction side = Face.LEFT.direction(machine.facing());
        BlockPos wall = BASE.above().relative(side);
        BlockPos comparator = BASE.above().relative(side, 2);
        test.setBlock(wall, Blocks.STONE);
        test.setBlock(comparator.below(), Blocks.STONE);
        test.setBlock(comparator, Blocks.COMPARATOR.defaultBlockState()
                .setValue(net.minecraft.world.level.block.ComparatorBlock.FACING, side.getOpposite()));
        machine.inventory().setStackInSlot(OUTPUT, AmmoRecipes.sample(NINE_MM).copyWithCount(64));
        test.runAfterDelay(6, () -> {
            var reader = (net.minecraft.world.level.block.entity.ComparatorBlockEntity) test.getBlockEntity(comparator);
            test.assertTrue(reader.getOutputSignal() > 0, "Comparator did not read the upper half through the block");
            test.getLevel().removeBlock(test.absolutePos(BASE.above()), false);
        });
        test.runAfterDelay(12, () -> {
            var reader = (net.minecraft.world.level.block.entity.ComparatorBlockEntity) test.getBlockEntity(comparator);
            test.assertTrue(reader.getOutputSignal() == 0, "Comparator stayed powered after removal");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void parallelChoiceFollowsCostChanges(GameTestHelper test) {
        addOverride("tacz:57x28=100,40");
        PressBlockEntity machine = place(test);
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(ResourceLocation.parse("tacz:57x28")));
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 45));
        machine.inventory().setStackInSlot(INPUT + 1, new ItemStack(Items.LAPIS_LAZULI, 15));
        machine.inventory().setStackInSlot(INPUT + 2, new ItemStack(Items.GUNPOWDER, 6));
        machine.inventory().setStackInSlot(PARALLEL, new ItemStack(ModContent.PARALLEL_UPGRADE.get(), 2));
        test.runAfterDelay(2, () -> {
            test.assertTrue(machine.status() == Status.NO_POWER && machine.settings().batches() == 3,
                    "Expected a waiting three-batch choice, got " + machine.settings().batches() + " / " + machine.status());
            // 2,000,000 FE over 40 ticks draws 50,000 FE/t per batch: the 100,000 FE buffer now feeds only two.
            // Nothing else changes (no reload, no inventory change), so only the cost can refresh the choice.
            removeOverride("tacz:57x28=100,40");
            addOverride("tacz:57x28=2000000,40");
        });
        test.runAfterDelay(5, () -> {
            try {
                test.assertTrue(machine.status() == Status.NO_POWER && machine.settings().batches() == 2,
                        "Cached Parallel choice ignored the new cost: " + machine.settings().batches() + " / " + machine.status());
            } finally {
                removeOverride("tacz:57x28=2000000,40");
            }
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void stockIsRecountedWhenAFaceStartsOutputting(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        BlockPos stock = BASE.relative(Face.BACK.direction(machine.facing()));
        test.setBlock(stock, Blocks.CHEST);
        ((ChestBlockEntity) test.getBlockEntity(stock)).setItem(0, AmmoRecipes.sample(NINE_MM).copyWithCount(64));
        machine.adjustStockLimit(64);
        test.runAfterDelay(2, () -> {
            test.assertTrue(machine.stockCount() == 0 && machine.status() == Status.NO_POWER, "Off face was counted");
            machine.cycleMode(Face.BACK, -1);     // Off -> Both
            charge(machine, 1000);                // no reload, so only the face change can trigger a recount
        });
        test.runAfterDelay(4, () -> {
            test.assertTrue(machine.status() == Status.STOCK_FULL && machine.progress() == 0 && machine.stockCount() == 64,
                    "Started a run without recounting the new output face");
            test.succeed();
        });
    }


    @GameTest(template = "empty")
    public static void inputsOnlyTakeTheImprintedRecipesIngredients(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        var inventory = machine.inventory();
        ItemStack junk = new ItemStack(Items.COBBLESTONE, 16);
        inventory.setStackInSlot(INPUT, ItemStack.EMPTY);
        inventory.setStackInSlot(TEMPLATE, new ItemStack(ModContent.BLUEPRINT.get()));
        test.assertTrue(inventory.insertItem(INPUT, AmmoRecipes.sample(NINE_MM), false).isEmpty(),
                "A blank template must still accept a sample round");
        inventory.setStackInSlot(INPUT, ItemStack.EMPTY);
        inventory.setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        test.assertTrue(inventory.insertItem(INPUT, junk.copy(), false).getCount() == 16, "Cobblestone got into the inputs");
        test.assertTrue(inventory.insertItem(INPUT, new ItemStack(Items.COPPER_INGOT, 10), false).isEmpty(), "Copper was refused");
        IItemHandler top = test.getBlockEntity(BASE.above()).getCapability(ForgeCapabilities.ITEM_HANDLER, Direction.UP)
                .orElseThrow(() -> new AssertionError("Top port missing"));
        boolean accepted = false;
        for (int slot = 0; slot < top.getSlots(); slot++) {
            accepted |= top.insertItem(slot, junk.copy(), false).getCount() < 16;
        }
        test.assertFalse(accepted, "A pipe pushed cobblestone into the inputs");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void settingsCardCopiesAndPastes(GameTestHelper test) {
        PressBlockEntity source = place(test);
        BlockPos otherBase = BASE.relative(Direction.SOUTH, 3);
        var lower = ModContent.PRESS.get().defaultBlockState().setValue(PressBlock.FACING, Direction.EAST);
        test.setBlock(otherBase, lower);
        test.setBlock(otherBase.above(), lower.setValue(PressBlock.HALF, DoubleBlockHalf.UPPER));
        PressBlockEntity target = (PressBlockEntity) test.getBlockEntity(otherBase);
        source.cycleMode(Face.BACK);
        source.cycleRedstone();
        source.toggleAutoPull();
        source.adjustStockLimit(128);
        Player player = test.makeMockSurvivalPlayer();
        ItemStack card = new ItemStack(ModContent.CONFIGURATION_CARD.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, card);
        player.setShiftKeyDown(true);
        card.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hitOn(test, BASE.above())));
        test.assertTrue(ConfigurationCardItem.settings(card) != null, "Shift-right-click did not copy the settings");
        player.setShiftKeyDown(false);
        card.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hitOn(test, otherBase)));
        test.assertTrue(target.mode(Face.BACK) == Mode.IN && target.redstone() == Redstone.WITH_SIGNAL
                && target.autoPull() && target.autoPush() && target.stockLimit() == 128, "Pasted settings do not match");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void rightClickInstallsUpgrades(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        Player player = test.makeMockSurvivalPlayer();
        ItemStack speed = new ItemStack(ModContent.SPEED_UPGRADE.get(), 6);
        player.setItemInHand(InteractionHand.MAIN_HAND, speed);
        speed.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hitOn(test, BASE)));
        test.assertTrue(machine.inventory().getStackInSlot(SPEED).getCount() == 1 && speed.getCount() == 5,
                "Right-click should install exactly one");
        player.setShiftKeyDown(true);
        speed.onItemUseFirst(new UseOnContext(player, InteractionHand.MAIN_HAND, hitOn(test, BASE.above())));
        test.assertTrue(machine.inventory().getStackInSlot(SPEED).getCount() == 4 && speed.getCount() == 2,
                "Shift-right-click should fill the slot to its maximum");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void wrenchRotatesAndPicksUp(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        machine.inventory().setStackInSlot(SPEED, new ItemStack(ModContent.SPEED_UPGRADE.get(), 3));
        machine.cycleMode(Face.BACK);
        Direction before = machine.facing();
        test.assertTrue(PressTools.rotate(test.getLevel(), test.absolutePos(BASE)), "Rotate failed");
        test.assertBlockProperty(BASE, PressBlock.FACING, before.getClockWise());
        test.assertBlockProperty(BASE.above(), PressBlock.FACING, before.getClockWise());
        test.assertTrue(machine.mode(Face.BACK) == Mode.IN, "Side settings did not turn with the cabinet");
        ServerPlayer player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "Wrencher"));
        test.assertTrue(PressTools.dismantle(test.getLevel(), test.absolutePos(BASE), player, ItemStack.EMPTY),
                "Dismantle failed");
        test.assertBlockPresent(Blocks.AIR, BASE);
        test.assertBlockPresent(Blocks.AIR, BASE.above());
        test.assertItemEntityCountIs(ModContent.PRESS_ITEM.get(), BASE, 2.0, 1);
        test.assertItemEntityCountIs(ModContent.SPEED_UPGRADE.get(), BASE, 2.0, 0);
        test.assertItemEntityCountIs(ModContent.BLUEPRINT.get(), BASE, 2.0, 0);
        test.assertItemEntityCountIs(Items.COPPER_INGOT, BASE, 2.0, 10);
        CompoundTag data = BlockItem.getBlockEntityData(droppedCabinet(test));
        test.assertTrue(data != null && data.contains("Inventory"), "The picked-up cabinet lost its template and upgrades");
        test.succeed();
    }

    private static BlockHitResult hitOn(GameTestHelper test, BlockPos pos) {
        return new BlockHitResult(Vec3.atCenterOf(test.absolutePos(pos)), Direction.UP, test.absolutePos(pos), false);
    }


    private static ItemStack ammoBox(int level) {
        var item = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(ResourceLocation.parse("tacz:ammo_box"));
        ItemStack box = new ItemStack(item);
        ((com.tacz.guns.api.item.IAmmoBox) item).setAmmoLevel(box, level);
        return box;
    }

    @GameTest(template = "empty")
    public static void boxSlotAcceptsOnlyFillableBoxes(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        var inventory = machine.inventory();
        ItemStack wrongAmmo = ammoBox(0);
        AmmoBoxes.fill(wrongAmmo, TWELVE_GAUGE, 5);
        test.assertTrue(inventory.insertItem(BOX_IN, wrongAmmo, false).getCount() == 1, "Took a box of other ammo");
        test.assertTrue(inventory.insertItem(BOX_IN, ammoBox(0), false).isEmpty(), "Refused an empty box");
        test.assertTrue(inventory.insertItem(BOX_OUT, ammoBox(0), false).getCount() == 1, "The filled-box slot took a box");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void boxColumnFillsBoxesThenMovesThemDown(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        var inventory = machine.inventory();
        inventory.setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        inventory.setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 10));
        inventory.setStackInSlot(INPUT + 1, new ItemStack(Items.GUNPOWDER, 2));
        ItemStack box = ammoBox(0);
        int capacity = AmmoBoxes.capacity(box, NINE_MM);
        test.assertTrue(capacity > 20, "Unexpected 9 mm box capacity " + capacity);
        AmmoBoxes.fill(box, NINE_MM, capacity - 20);     // 20 rounds of room: the batch of 50 overflows by 30
        inventory.setStackInSlot(BOX_IN, box);
        charge(machine, 1000);
        test.runAfterDelay(43, () -> {
            ItemStack filled = inventory.getStackInSlot(BOX_OUT);
            test.assertTrue(inventory.getStackInSlot(BOX_IN).isEmpty() && AmmoBoxes.count(filled) == capacity
                    && NINE_MM.equals(AmmoBoxes.ammo(filled)), "The full box did not move down");
            checkOutput(test, machine, NINE_MM, 30);
            // A fresh box takes the rest of the rounds from the outputs.
            inventory.setStackInSlot(BOX_IN, ammoBox(1));
        });
        test.runAfterDelay(46, () -> {
            checkOutput(test, machine, NINE_MM, 0);
            test.assertTrue(AmmoBoxes.count(inventory.getStackInSlot(BOX_IN)) == 30, "The new box did not take the overflow");
            IItemHandler out = test.getBlockEntity(BASE).getCapability(ForgeCapabilities.ITEM_HANDLER,
                    Face.RIGHT.direction(machine.facing())).orElseThrow(() -> new AssertionError("Out port missing"));
            test.assertTrue(AmmoBoxes.count(out.extractItem(out.getSlots() - 1, 1, false)) == capacity,
                    "Pipes could not take the filled box");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void stockCountsRoundsInsideBoxes(GameTestHelper test) {
        PressBlockEntity machine = nineMillimeter(test);
        BlockPos stock = BASE.relative(Face.RIGHT.direction(machine.facing()));
        test.setBlock(stock, Blocks.CHEST);
        ItemStack box = ammoBox(2);
        AmmoBoxes.fill(box, NINE_MM, 100);
        ((ChestBlockEntity) test.getBlockEntity(stock)).setItem(0, box);
        machine.adjustStockLimit(64);
        charge(machine, 1000);
        test.runAfterDelay(3, () -> {
            test.assertTrue(machine.stockCount() == 100 && machine.status() == Status.STOCK_FULL,
                    "Rounds in a stocked box were not counted: " + machine.stockCount());
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void comparatorReadsOutputAndMufflerSyncs(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        var level = test.getLevel();
        BlockPos lower = test.absolutePos(BASE);
        test.assertTrue(level.getBlockState(lower).getAnalogOutputSignal(level, lower) == 0
                && level.getBlockState(lower.above()).getAnalogOutputSignal(level, lower.above()) == 0, "Empty machine signalled");
        ItemStack round = AmmoRecipes.sample(NINE_MM);
        machine.inventory().setStackInSlot(OUTPUT, round.copyWithCount(round.getMaxStackSize()));
        int expected = 1 + 14 / 3;
        test.assertTrue(level.getBlockState(lower).getAnalogOutputSignal(level, lower) == expected
                && level.getBlockState(lower.above()).getAnalogOutputSignal(level, lower.above()) == expected,
                "Comparator did not read one full output slot as " + expected);
        ItemStack mufflers = new ItemStack(ModContent.MUFFLER_UPGRADE.get(), 3);
        test.assertTrue(machine.inventory().insertItem(MUFFLER, mufflers, false).getCount() == 2, "Muffler slot took more than one");
        var client = new PressBlockEntity(machine.getBlockPos(), machine.getBlockState());
        client.handleUpdateTag(machine.getUpdateTag());
        test.assertTrue(client.muffled(), "Muffler state did not reach the client copy");
        test.assertTrue(!machine.inventory().isItemValid(PARALLEL, mufflers) && machine.inventory().getSlotLimit(PARALLEL) == 3,
                "Parallel slot accepted the wrong item or limit");
        test.succeed();
    }

    private static PressBlockEntity nineMillimeter(GameTestHelper test) {
        PressBlockEntity machine = place(test);
        machine.inventory().setStackInSlot(TEMPLATE, BlueprintItem.imprinted(NINE_MM));
        machine.inventory().setStackInSlot(INPUT, new ItemStack(Items.COPPER_INGOT, 10));
        machine.inventory().setStackInSlot(INPUT + 1, new ItemStack(Items.GUNPOWDER, 2));
        return machine;
    }

    private static PressBlockEntity place(GameTestHelper test) {
        PressGameTests.place(test);
        return (PressBlockEntity) test.getBlockEntity(BASE);
    }

    private static Player nearbyPlayer(GameTestHelper test, PressBlockEntity machine) {
        Player player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "Operator"));
        BlockPos pos = machine.getBlockPos();
        player.setPos(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        return player;
    }

    /** Tests run concurrently: each adds and removes only its own cost override entry. */
    private static void addOverride(String entry) {
        List<String> entries = new java.util.ArrayList<>(CommonConfig.COST_OVERRIDES.get());
        entries.add(entry);
        CommonConfig.COST_OVERRIDES.set(entries);
    }

    private static void removeOverride(String entry) {
        List<String> entries = new java.util.ArrayList<>(CommonConfig.COST_OVERRIDES.get());
        entries.removeIf(entry::equals);
        CommonConfig.COST_OVERRIDES.set(entries);
    }

    /** Sets the stored charge directly, past the per-tick input limit. */
    private static void store(PressBlockEntity machine, int amount) {
        CompoundTag tag = machine.saveWithoutMetadata();
        tag.putInt("Energy", amount);
        machine.load(tag);
    }

    private static void charge(PressBlockEntity machine, int amount) {
        machine.getCapability(ForgeCapabilities.ENERGY)
                .orElseThrow(() -> new AssertionError("Missing energy capability")).receiveEnergy(amount, false);
    }

    private static void checkOutput(GameTestHelper test, PressBlockEntity machine, ResourceLocation id, int expected) {
        int actual = 0;
        for (int slot = OUTPUT; slot < SPEED; slot++) {
            ItemStack stack = machine.inventory().getStackInSlot(slot);
            if (!stack.isEmpty()) {
                test.assertTrue(id.equals(AmmoRecipes.ammoId(stack)), "Output was the wrong ammo type");
                test.assertTrue(stack.getCount() <= stack.getMaxStackSize(), "Output exceeded TACZ stack limit");
                actual += stack.getCount();
            }
        }
        test.assertTrue(actual == expected, "Expected " + expected + " rounds, got " + actual);
    }
}
