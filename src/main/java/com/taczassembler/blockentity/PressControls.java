package com.taczassembler.blockentity;

import java.util.Locale;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;

public final class PressControls {
    public enum Status {
        IDLE, WORKING, NO_TEMPLATE, BLUEPRINT, UNKNOWN_AMMO, MISSING_INPUTS, OUTPUT_FULL, NO_POWER, REDSTONE_PAUSED,
        BATCH_TOO_LARGE, BUFFER_TOO_SMALL, STOCK_FULL;

        public boolean isStalled() {
            return switch (this) {
                case UNKNOWN_AMMO, MISSING_INPUTS, OUTPUT_FULL, REDSTONE_PAUSED, BATCH_TOO_LARGE, BUFFER_TOO_SMALL -> true;
                default -> false;
            };
        }

        public Component label() {
            return labelFor("status", this);
        }
    }

    public enum Redstone {
        ALWAYS, WITH_SIGNAL, WITHOUT_SIGNAL;

        public boolean allows(boolean powered) {
            return this == ALWAYS || powered == (this == WITH_SIGNAL);
        }

        public Component label() {
            return labelFor("redstone", this);
        }
    }

    public enum Face {
        TOP, LEFT, FRONT, RIGHT, BACK, BOTTOM;

        public Direction direction(Direction facing) {
            return switch (this) {
                case TOP -> Direction.UP;
                case BOTTOM -> Direction.DOWN;
                case FRONT -> facing;
                case BACK -> facing.getOpposite();
                // Label the cabinet as viewed while standing in front of it.
                case LEFT -> facing.getClockWise();
                case RIGHT -> facing.getCounterClockWise();
            };
        }

        public Component label() {
            return labelFor("face", this);
        }
    }

    public enum Mode {
        IN, OUT, BOTH, OFF;

        public boolean accepts() {
            return this == IN || this == BOTH;
        }

        public boolean extracts() {
            return this == OUT || this == BOTH;
        }

        public Component label() {
            return labelFor("mode", this);
        }
    }

    public static Component directionLabel(Direction direction) {
        return Component.translatable("gui.tacz_assembler.direction." + direction.getName());
    }

    private static Component labelFor(String group, Enum<?> value) {
        return Component.translatable("gui.tacz_assembler." + group + "." + value.name().toLowerCase(Locale.ROOT));
    }

    private PressControls() {}
}
