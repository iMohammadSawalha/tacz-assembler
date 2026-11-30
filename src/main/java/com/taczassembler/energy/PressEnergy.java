package com.taczassembler.energy;

import com.taczassembler.config.CommonConfig;
import java.util.function.LongSupplier;
import net.minecraft.util.Mth;
import net.minecraftforge.energy.IEnergyStorage;

public final class PressEnergy implements IEnergyStorage {
    private final LongSupplier gameTime;
    private final Runnable markChanged;
    private int stored;
    private long lastReceiveTick = Long.MIN_VALUE;
    private int receivedThisTick;

    public PressEnergy(LongSupplier gameTime, Runnable markChanged) {
        this.gameTime = gameTime;
        this.markChanged = markChanged;
    }

    @Override
    public int receiveEnergy(int requested, boolean simulate) {
        long tick = gameTime.getAsLong();
        int alreadyReceived = tick == lastReceiveTick ? receivedThisTick : 0;
        int remainingBudget = CommonConfig.MAX_RECEIVE.get() - alreadyReceived;
        int space = getMaxEnergyStored() - getEnergyStored();
        int accepted = Math.max(0, Math.min(requested, Math.min(remainingBudget, space)));
        if (!simulate && accepted > 0) {
            stored = getEnergyStored() + accepted;
            lastReceiveTick = tick;
            receivedThisTick = alreadyReceived + accepted;
            markChanged.run();
        }
        return accepted;
    }

    public boolean spend(int cost) {
        if (getEnergyStored() < cost) {
            return false;
        }
        if (cost > 0) {
            stored = getEnergyStored() - cost;
            markChanged.run();
        }
        return true;
    }

    public void load(int amount) {
        stored = Mth.clamp(amount, 0, getMaxEnergyStored());
    }

    @Override
    public int getEnergyStored() {
        return Math.min(stored, getMaxEnergyStored());
    }

    @Override
    public int getMaxEnergyStored() {
        return CommonConfig.CAPACITY.get();
    }

    @Override
    public boolean canReceive() {
        return CommonConfig.MAX_RECEIVE.get() > 0;
    }

    @Override
    public boolean canExtract() {
        return false;
    }

    @Override
    public int extractEnergy(int requested, boolean simulate) {
        return 0;
    }
}
