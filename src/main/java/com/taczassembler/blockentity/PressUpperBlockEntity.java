package com.taczassembler.blockentity;

import com.taczassembler.registry.ModContent;
import javax.annotation.Nullable;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;

public final class PressUpperBlockEntity extends BlockEntity {
    public PressUpperBlockEntity(BlockPos pos, BlockState state) {
        super(ModContent.UPPER.get(), pos, state);
    }

    @Override
    public <T> LazyOptional<T> getCapability(Capability<T> capability, @Nullable Direction side) {
        if (level != null && !isRemoved()
                && level.getBlockEntity(worldPosition.below()) instanceof PressBlockEntity master) {
            if (capability == ForgeCapabilities.ENERGY) {
                return master.getCapability(capability, side);
            }
            if (capability == ForgeCapabilities.ITEM_HANDLER) {
                return master.itemCapability(side, true).cast();
            }
        }
        return super.getCapability(capability, side);
    }
}
