package com.taczassembler.client.sound;

import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.config.ClientConfig;
import com.taczassembler.registry.ModContent;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.AbstractTickableSoundInstance;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;

/** Client-side machine sounds: the working hum loop, the stamp hit and the batch-done bell. */
public final class PressSounds {
    private static final float HUM_VOLUME = .3F;
    private static final Map<PressBlockEntity, Hum> HUMS = new WeakHashMap<>();
    private static final RandomSource RANDOM = RandomSource.create();

    /** Whether this machine may make sound at all (client setting and Muffler upgrade). */
    public static boolean audible(PressBlockEntity machine) {
        return ClientConfig.MACHINE_SOUNDS.get() && !machine.muffled();
    }

    /** Called every client tick: keeps one hum loop per working machine. */
    public static void tick(PressBlockEntity machine) {
        Hum hum = HUMS.get(machine);
        if (shouldHum(machine) && (hum == null || hum.isStopped())) {
            hum = new Hum(machine);
            HUMS.put(machine, hum);
            Minecraft.getInstance().getSoundManager().play(hum);
        }
    }

    public static void stamp(PressBlockEntity machine, boolean high) {
        if (audible(machine)) {
            play(machine, ModContent.STAMP_SOUND.get(), .45F, (high ? 1.12F : 1F) * (.96F + RANDOM.nextFloat() * .08F));
        }
    }

    public static void batchDone(PressBlockEntity machine) {
        if (audible(machine)) {
            play(machine, ModContent.DONE_SOUND.get(), .5F, 1F);
        }
    }

    private static void play(PressBlockEntity machine, net.minecraft.sounds.SoundEvent sound, float volume, float pitch) {
        BlockPos pos = machine.getBlockPos();
        Minecraft.getInstance().getSoundManager().play(new SimpleSoundInstance(sound, SoundSource.BLOCKS, volume, pitch,
                RANDOM, pos.getX() + .5, pos.getY() + 1.2, pos.getZ() + .5));
    }

    private static boolean shouldHum(PressBlockEntity machine) {
        return !machine.isRemoved() && machine.status() == Status.WORKING && audible(machine);
    }

    /** A looping hum that fades in while the machine works and fades out when it stops. */
    private static final class Hum extends AbstractTickableSoundInstance {
        private final PressBlockEntity machine;

        private Hum(PressBlockEntity machine) {
            super(ModContent.WORKING_SOUND.get(), SoundSource.BLOCKS, SoundInstance.createUnseededRandom());
            this.machine = machine;
            BlockPos pos = machine.getBlockPos();
            x = pos.getX() + .5;
            y = pos.getY() + 1;
            z = pos.getZ() + .5;
            looping = true;
            delay = 0;
            volume = .01F;
        }

        @Override
        public void tick() {
            volume = shouldHum(machine) ? Math.min(HUM_VOLUME, volume + .03F) : volume - .03F;
            if (volume <= 0) {
                stop();
            }
        }

        @Override
        public boolean canStartSilent() {
            return true;
        }
    }

    private PressSounds() {}
}
