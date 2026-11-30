package com.taczassembler.tools;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.block.PressBlock;
import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.registry.ModContent;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Wrench support for any mod's wrench (the {@code tacz_assembler:wrenches} item tag, which pulls in the common
 * wrench tags): right-click rotates the cabinet, Shift-right-click picks it up like a harvest, keeping its
 * charge, template, upgrades and settings.
 */
@Mod.EventBusSubscriber(modid = TaczAssemblerMod.ID, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class PressTools {
    public static final TagKey<Item> WRENCHES = ItemTags.create(ResourceLocation.fromNamespaceAndPath(TaczAssemblerMod.ID, "wrenches"));

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onRightClickBlock(PlayerInteractEvent.RightClickBlock event) {
        Level level = event.getLevel();
        BlockPos base = basePos(level, event.getPos());
        if (base == null || !event.getItemStack().is(WRENCHES)) {
            return;
        }
        // Handle it before the wrench's own behaviour or the block's GUI; the client still sends the click.
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(level.isClientSide));
        if (level instanceof ServerLevel server && level.mayInteract(event.getEntity(), base)) {
            Player player = event.getEntity();
            if (player.isShiftKeyDown()) {
                dismantle(server, base, player, event.getItemStack());
            } else {
                rotate(server, base);
            }
        }
    }

    /** The lower-half position of a press at {@code pos}, or null. */
    @Nullable
    public static BlockPos basePos(Level level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.is(ModContent.PRESS.get())) {
            return null;
        }
        return state.getValue(PressBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
    }

    @Nullable
    public static PressBlockEntity machineAt(Level level, BlockPos pos) {
        BlockPos base = basePos(level, pos);
        return base != null && level.getBlockEntity(base) instanceof PressBlockEntity machine ? machine : null;
    }

    /** Turns the cabinet a quarter turn clockwise; its side settings turn with it. */
    public static boolean rotate(Level level, BlockPos base) {
        BlockState lower = level.getBlockState(base);
        BlockState upper = level.getBlockState(base.above());
        if (!lower.is(ModContent.PRESS.get()) || !upper.is(ModContent.PRESS.get())) {
            return false;
        }
        Direction facing = lower.getValue(PressBlock.FACING).getClockWise();
        level.setBlock(base, lower.setValue(PressBlock.FACING, facing), Block.UPDATE_ALL);
        level.setBlock(base.above(), upper.setValue(PressBlock.FACING, facing), Block.UPDATE_ALL);
        level.playSound(null, base, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, .5F, 1.3F);
        return true;
    }

    /** Picks the cabinet up into an item, exactly like a harvest with {@code tool}. Respects break protection. */
    public static boolean dismantle(ServerLevel level, BlockPos base, Player player, ItemStack tool) {
        BlockState lower = level.getBlockState(base);
        if (!(level.getBlockEntity(base) instanceof PressBlockEntity machine)
                || MinecraftForge.EVENT_BUS.post(new BlockEvent.BreakEvent(level, base, lower, player))) {
            return false;
        }
        PressBlock.harvestDrops(level, base, machine, player, tool);
        level.setBlock(base.above(), Blocks.AIR.defaultBlockState(),
                Block.UPDATE_ALL | Block.UPDATE_KNOWN_SHAPE | Block.UPDATE_SUPPRESS_DROPS);
        level.setBlock(base, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
        level.playSound(null, base, SoundEvents.NETHERITE_BLOCK_BREAK, SoundSource.BLOCKS, .8F, 1.1F);
        player.displayClientMessage(Component.translatable("message.tacz_assembler.dismantled"), true);
        return true;
    }

    private PressTools() {}
}
