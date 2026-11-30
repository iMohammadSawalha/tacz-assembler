package com.taczassembler.client;

import com.taczassembler.blockentity.PressControls.Mode;

public final class PortColors {
    public static int color(Mode mode) {
        return switch (mode) {
            case IN -> 0x439CC0;
            case OUT -> 0xE59751;
            case BOTH -> 0x71B685;
            case OFF -> 0x686E70;
        };
    }

    private PortColors() {}
}
