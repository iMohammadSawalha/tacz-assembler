package com.taczassembler.block;

import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressUpperBlockEntity;
import com.taczassembler.registry.ModContent;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;

public final class PressBlock extends Block implements EntityBlock {
    public static final DirectionProperty FACING = BlockStateProperties.HORIZONTAL_FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;
    private static final VoxelShape BASE = Shapes.or(box(1, 0, 1, 15, 14, 15), box(0, 14, 0, 16, 16, 16));
    private static final VoxelShape CHAMBER = box(1, 0, 1, 15, 16, 15);

    public PressBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(4.0F, 6.0F).sound(SoundType.METAL)
                .requiresCorrectToolForDrops().noOcclusion().pushReaction(PushReaction.BLOCK));
        registerDefaultState(defaultBlockState().setValue(HALF, DoubleBlockHalf.LOWER).setValue(FACING, Direction.NORTH));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, HALF);
    }

    @Override
    @Nullable
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        Level level = context.getLevel();
        BlockPos above = context.getClickedPos().above();
        if (level.isOutsideBuildHeight(above) || !level.getBlockState(above).canBeReplaced(context)) {
            return null;
        }
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, @Nullable LivingEntity placer, ItemStack stack) {
        level.setBlock(pos.above(), state.setValue(HALF, DoubleBlockHalf.UPPER), UPDATE_ALL);
    }

    @Override
    public BlockState updateShape(BlockState state, Direction side, BlockState neighbor, LevelAccessor level,
                                  BlockPos pos, BlockPos neighborPos) {
        DoubleBlockHalf half = state.getValue(HALF);
        Direction partner = half == DoubleBlockHalf.LOWER ? Direction.UP : Direction.DOWN;
        if (side == partner && (!neighbor.is(this) || neighbor.getValue(HALF) == half)) {
            return Blocks.AIR.defaultBlockState();
        }
        return super.updateShape(state, side, neighbor, level, pos, neighborPos);
    }

    @Override
    public boolean onDestroyedByPlayer(BlockState state, Level level, BlockPos pos, Player player,
                                       boolean willHarvest, FluidState fluid) {
        // A harvest from either half rolls the cabinet's loot here, with the player and tool, while the machine
        // still holds everything; the item takes the template and upgrades only if it really spawns, and
        // dropInventory() then spills whatever it didn't take. playerDestroy() skips the usual second roll.
        BlockPos base = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        BlockState lower = level.getBlockState(base);
        boolean paired = lower.is(this) && lower.getValue(HALF) == DoubleBlockHalf.LOWER;
        if (willHarvest && paired && level instanceof ServerLevel server
                && level.getBlockEntity(base) instanceof PressBlockEntity machine) {
            harvestDrops(server, base, machine, player, player.getMainHandItem());
        }
        if (paired && !base.equals(pos)) {
            // Mining the chamber removes the cabinet below without a second, context-free loot roll.
            level.setBlock(base, Blocks.AIR.defaultBlockState(), UPDATE_ALL | UPDATE_KNOWN_SHAPE | UPDATE_SUPPRESS_DROPS);
        }
        return super.onDestroyedByPlayer(state, level, pos, player, willHarvest, fluid);
    }

    /** Rolls the cabinet's loot once, with the player and tool, while the machine still holds everything. */
    public static void harvestDrops(ServerLevel level, BlockPos base, PressBlockEntity machine, @Nullable Player player,
                                    ItemStack tool) {
        machine.keepForDrop();
        dropResources(level.getBlockState(base), level, base, machine, player, tool);
    }

    @Override
    public void playerDestroy(Level level, Player player, BlockPos pos, BlockState state, @Nullable BlockEntity entity,
                              ItemStack tool) {
        // The drops were already produced in onDestroyedByPlayer; keep only the stat and exhaustion.
        player.awardStat(Stats.BLOCK_MINED.get(this));
        player.causeFoodExhaustion(0.005F);
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand,
                                 BlockHitResult hit) {
        BlockPos base = state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos;
        if (!(level.getBlockEntity(base) instanceof PressBlockEntity machine)) {
            return InteractionResult.PASS;
        }
        if (player instanceof ServerPlayer serverPlayer) {
            NetworkHooks.openScreen(serverPlayer, machine, base);
        }
        return InteractionResult.sidedSuccess(level.isClientSide);
    }

    @Override
    public List<ItemStack> getDrops(BlockState state, LootParams.Builder params) {
        List<ItemStack> drops = super.getDrops(state, params);
        if (params.getOptionalParameter(LootContextParams.BLOCK_ENTITY) instanceof PressBlockEntity machine) {
            // Exactly one cabinet carries the machine's state, so a loot table with several can't copy it.
            boolean spawns = params.getLevel().getGameRules().getBoolean(GameRules.RULE_DOBLOCKDROPS);
            List<ItemStack> result = new ArrayList<>(drops);
            for (int index = 0; index < result.size(); index++) {
                ItemStack drop = result.get(index);
                if (drop.is(ModContent.PRESS_ITEM.get())) {
                    // Split one cabinet off a stacked drop so the state lands on a single item.
                    ItemStack carrier = drop.split(1);
                    machine.saveToItem(carrier, spawns);
                    result.set(index, carrier);
                    if (!drop.isEmpty()) {
                        result.add(index + 1, drop);
                    }
                    break;
                }
            }
            return result;
        }
        return drops;
    }

    @Override
    public boolean hasAnalogOutputSignal(BlockState state) {
        return true;
    }

    @Override
    public int getAnalogOutputSignal(BlockState state, Level level, BlockPos pos) {
        return master(state, level, pos) instanceof PressBlockEntity machine ? machine.comparatorSignal() : 0;
    }

    @Nullable
    private static BlockEntity master(BlockState state, Level level, BlockPos pos) {
        return level.getBlockEntity(state.getValue(HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos);
    }

    @Override
    public void onRemove(BlockState state, Level level, BlockPos pos, BlockState replacement, boolean moving) {
        if (!level.isClientSide && !replacement.is(this)
                && level.getBlockEntity(pos) instanceof PressBlockEntity machine) {
            machine.dropInventory();
        }
        if (!replacement.is(this)) {
            // Let comparators (including ones reading through a solid block) see the buffer disappear.
            level.updateNeighbourForOutputSignal(pos, this);
        }
        super.onRemove(state, level, pos, replacement, moving);
    }

    @Override
    @Nullable
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level level, BlockState state, BlockEntityType<T> type) {
        if (type != ModContent.MASTER.get()) {
            return null;
        }
        if (level.isClientSide) {
            return (world, pos, current, entity) -> PressBlockEntity.clientTick((PressBlockEntity) entity);
        }
        return (world, pos, current, entity) -> PressBlockEntity.serverTick(world, pos, current,
                (PressBlockEntity) entity);
    }

    @Override
    public RenderShape getRenderShape(BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? RenderShape.ENTITYBLOCK_ANIMATED : RenderShape.INVISIBLE;
    }

    @Override
    public VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER ? BASE : CHAMBER;
    }

    @Override
    public BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    public BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(HALF) == DoubleBlockHalf.LOWER
                ? new PressBlockEntity(pos, state) : new PressUpperBlockEntity(pos, state);
    }
}
