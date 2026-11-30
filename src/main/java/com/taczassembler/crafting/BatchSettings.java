package com.taczassembler.crafting;

import com.taczassembler.config.CommonConfig;

/** One run of the machine: its duration, its total FE cost and how many batches it makes at once. */
public record BatchSettings(int ticks, int energy, int batches) {
    public BatchSettings(int ticks, int energy) {
        this(ticks, energy, 1);
    }

    /** Applies speed and efficiency upgrades to a base cost, for {@code batches} parallel batches. */
    public static BatchSettings configured(BatchSettings base, int speed, int efficiency, int batches) {
        int timePercent = Math.max(0, 100 - CommonConfig.SPEED_REDUCTION.get() * speed);
        int energyPercent = Math.max(25, 100 - CommonConfig.EFFICIENCY_REDUCTION.get() * efficiency);
        int ticks = (int) ((base.ticks() * (long) timePercent + 50) / 100);
        long energy = totalEnergy(base, efficiency, batches);
        return new BatchSettings(Math.max(5, ticks), (int) Math.min(Integer.MAX_VALUE, energy), Math.max(1, batches));
    }

    /** The exact FE of a run, which may exceed an int for huge overrides; such runs are never chosen. */
    public static long totalEnergy(BatchSettings base, int efficiency, int batches) {
        int energyPercent = Math.max(25, 100 - CommonConfig.EFFICIENCY_REDUCTION.get() * efficiency);
        return (base.energy() * (long) energyPercent + 99) / 100 * Math.max(1, batches);
    }

    /** The largest single-tick debit of a run; the buffer must hold at least this much. */
    public int maxTickCost() {
        return (int) ((energy + (long) ticks - 1) / ticks);
    }

    public int costAt(int progress) {
        // Spread the remainder through the run without introducing rounding loss.
        return (int) ((progress + 1L) * energy / ticks - (long) progress * energy / ticks);
    }
}
