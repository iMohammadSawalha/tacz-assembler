package com.taczassembler.gametest;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.block.PressBlock;
import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressUpperBlockEntity;
import com.taczassembler.registry.ModContent;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.FakePlayer;
import net.minecraftforge.energy.IEnergyStorage;
import net.minecraftforge.gametest.GameTestHolder;
import net.minecraftforge.gametest.PrefixGameTestTemplate;

@GameTestHolder(TaczAssemblerMod.ID)
@PrefixGameTestTemplate(false)
public final class PressGameTests {
    static final BlockPos BASE = new BlockPos(1, 1, 1);

    private static InteractionResult placeAt(GameTestHelper test, BlockPos base) {
        Player player = test.makeMockSurvivalPlayer();
        player.setYRot(90); // West-facing player places an east-facing cabinet.
        ItemStack stack = new ItemStack(ModContent.PRESS_ITEM.get());
        player.setItemInHand(InteractionHand.MAIN_HAND, stack);
        BlockPos floor = base.below();
        test.getLevel().setBlockAndUpdate(floor, Blocks.STONE.defaultBlockState());
        BlockHitResult hit = new BlockHitResult(Vec3.atBottomCenterOf(base), Direction.UP, floor, false);
        return stack.useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    static void place(GameTestHelper test) {
        test.assertTrue(placeAt(test, test.absolutePos(BASE)).consumesAction(), "Block item placement failed");
    }

    @GameTest(template = "empty")
    public static void placesBothHalves(GameTestHelper test) {
        place(test);
        test.assertBlockProperty(BASE, PressBlock.HALF, DoubleBlockHalf.LOWER);
        test.assertBlockProperty(BASE.above(), PressBlock.HALF, DoubleBlockHalf.UPPER);
        test.assertBlockProperty(BASE, PressBlock.FACING, Direction.EAST);
        test.assertBlockProperty(BASE.above(), PressBlock.FACING, Direction.EAST);
        test.assertTrue(test.getBlockEntity(BASE) instanceof PressBlockEntity, "Missing master");
        test.assertTrue(test.getBlockEntity(BASE.above()) instanceof PressUpperBlockEntity, "Missing upper relay");
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void needsHeadroom(GameTestHelper test) {
        test.setBlock(BASE.above(), Blocks.STONE);
        test.assertFalse(placeAt(test, test.absolutePos(BASE)).consumesAction(), "Placed through solid ceiling");
        test.assertBlockPresent(Blocks.AIR, BASE);
        test.assertBlockPresent(Blocks.STONE, BASE.above());
        BlockPos ceiling = test.absolutePos(BASE).atY(test.getLevel().getMaxBuildHeight() - 1);
        try {
            test.assertFalse(placeAt(test, ceiling).consumesAction(), "Placed beyond build height");
            test.assertTrue(test.getLevel().isEmptyBlock(ceiling), "Orphan lower half at build limit");
        } finally {
            test.getLevel().removeBlock(ceiling.below(), false);
        }
        test.succeed();
    }

    private static void mine(GameTestHelper test, BlockPos target, GameType mode, Item tool, int drops) {
        place(test);
        var upperEnergy = test.getBlockEntity(BASE.above()).getCapability(ForgeCapabilities.ENERGY);
        test.assertTrue(upperEnergy.isPresent(), "Upper connection missing before removal");
        ServerPlayer player = new FakePlayer(test.getLevel(), new GameProfile(UUID.randomUUID(), "Miner"));
        player.gameMode.changeGameModeForPlayer(mode);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(tool));
        test.assertTrue(player.gameMode.destroyBlock(test.absolutePos(target)), "Mining failed");
        test.assertBlockPresent(Blocks.AIR, BASE);
        test.assertBlockPresent(Blocks.AIR, BASE.above());
        test.assertFalse(upperEnergy.isPresent(), "Removed cabinet kept an energy connection");
        test.assertItemEntityCountIs(ModContent.PRESS_ITEM.get(), BASE, 2.0, drops);
        test.succeed();
    }

    @GameTest(template = "empty")
    public static void mineUpper(GameTestHelper test) {
        mine(test, BASE.above(), GameType.SURVIVAL, Items.IRON_PICKAXE, 1);
    }

    @GameTest(template = "empty")
    public static void mineLower(GameTestHelper test) {
        mine(test, BASE, GameType.SURVIVAL, Items.IRON_PICKAXE, 1);
    }

    @GameTest(template = "empty")
    public static void creativeUpper(GameTestHelper test) {
        mine(test, BASE.above(), GameType.CREATIVE, Items.AIR, 0);
    }

    @GameTest(template = "empty")
    public static void creativeLower(GameTestHelper test) {
        mine(test, BASE, GameType.CREATIVE, Items.AIR, 0);
    }

    @GameTest(template = "empty")
    public static void inadequateTool(GameTestHelper test) {
        mine(test, BASE.above(), GameType.SURVIVAL, Items.STONE_PICKAXE, 0);
    }

    private static IEnergyStorage energy(BlockEntity entity) {
        return entity.getCapability(ForgeCapabilities.ENERGY).orElseThrow(
                () -> new AssertionError("Missing energy at " + entity.getBlockPos()));
    }

    @GameTest(template = "empty")
    public static void bothHalvesShareEnergyAndRateLimit(GameTestHelper test) {
        place(test);
        BlockEntity base = test.getBlockEntity(BASE);
        BlockEntity upper = test.getBlockEntity(BASE.above());
        for (Direction side : Direction.values()) {
            test.assertTrue(base.getCapability(ForgeCapabilities.ENERGY, side).isPresent(), "Missing lower " + side);
            test.assertTrue(upper.getCapability(ForgeCapabilities.ENERGY, side).isPresent(), "Missing upper " + side);
        }
        IEnergyStorage input = energy(upper);
        IEnergyStorage master = energy(base);
        test.assertTrue(master.getMaxEnergyStored() == 100_000, "Unexpected default capacity");
        test.assertTrue(input.receiveEnergy(500, true) == 500 && master.getEnergyStored() == 0, "Simulation changed FE");
        test.assertTrue(input.receiveEnergy(500, false) == 500 && master.getEnergyStored() == 500, "Upper did not forward FE");
        test.assertTrue(master.receiveEnergy(1_000, false) == 500, "Halves have separate receive budgets");
        test.assertTrue(input.receiveEnergy(1, false) == 0, "Exceeded shared rate limit");
        test.assertTrue(!input.canExtract() && input.extractEnergy(500, false) == 0, "Extracted energy");
        test.runAfterDelay(1, () -> {
            test.assertTrue(input.receiveEnergy(2_000, false) == 1_000, "Next tick did not renew allowance");
            test.succeed();
        });
    }

    @GameTest(template = "empty")
    public static void restoresEnergyFromNbt(GameTestHelper test) {
        place(test);
        BlockEntity base = test.getBlockEntity(BASE);
        energy(test.getBlockEntity(BASE.above())).receiveEnergy(500, false);
        CompoundTag saved = base.saveWithFullMetadata();
        BlockEntity restored = BlockEntity.loadStatic(base.getBlockPos(), base.getBlockState(), saved);
        test.assertTrue(restored instanceof PressBlockEntity && energy(restored).getEnergyStored() == 500,
                "Fresh master lost energy during NBT round-trip");
        test.succeed();
    }
}
