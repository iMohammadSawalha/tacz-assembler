package com.taczassembler.blockentity;

import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.client.sound.PressSounds;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.Level;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.core.animation.AnimationController;
import software.bernie.geckolib.core.animation.AnimationState;
import software.bernie.geckolib.core.animation.RawAnimation;
import software.bernie.geckolib.core.object.PlayState;

final class PressAnimation {
    private static final RawAnimation IDLE = RawAnimation.begin().thenLoop("idle");
    private static final RawAnimation WORKING = RawAnimation.begin().thenLoop("working");
    private static final RawAnimation STALLED = RawAnimation.begin().thenLoop("stalled");
    private static final RawAnimation NO_POWER = RawAnimation.begin().thenLoop("no_power");
    private static final int CLIP_TICKS = 40;

    static void register(PressBlockEntity machine, AnimatableManager.ControllerRegistrar controllers) {
        controllers.add(new BatchController(machine), new AnimationController<>(machine, "lamp", 0, state -> {
            Status status = machine.status();
            if (status.isStalled()) {
                return state.setAndContinue(STALLED);
            }
            if (status == Status.NO_POWER) {
                return state.setAndContinue(NO_POWER);
            }
            return PlayState.STOP;
        }));
    }

    private static final class BatchController extends AnimationController<PressBlockEntity> {
        private final PressBlockEntity machine;
        private int lastCycle = -1;
        private boolean runningBatch;
        private float partialTick;

        BatchController(PressBlockEntity machine) {
            super(machine, "batch", 0, state -> ((BatchController) state.getController()).select(state));
            this.machine = machine;
            setSoundKeyframeHandler(event -> {
                if (isCurrent(event.getAnimationTick(), event.getKeyframeData().getStartTick())) {
                    PressSounds.stamp(machine, event.getKeyframeData().getSound().equals("high"));
                }
            });
            setParticleKeyframeHandler(event -> {
                if (isCurrent(event.getAnimationTick(), event.getKeyframeData().getStartTick())) {
                    particles(machine, event.getKeyframeData().getEffect());
                }
            });
        }

        private PlayState select(AnimationState<PressBlockEntity> state) {
            int cycle = machine.animationCycle();
            if (lastCycle != cycle) {
                forceAnimationReset();
                lastCycle = cycle;
            }
            partialTick = state.getPartialTick();
            Status status = machine.status();
            runningBatch = status == Status.WORKING || machine.hasHeldProgress();
            if (!runningBatch && (status.isStalled() || status == Status.NO_POWER)) {
                return PlayState.STOP;
            }
            return state.setAndContinue(runningBatch ? WORKING : IDLE);
        }

        @Override
        protected double adjustTick(double tick) {
            double elapsed = super.adjustTick(tick);
            // Use the server's batch position as the playhead. Scaling by the synced
            // duration keeps the lift and the carried item together after stalls and upgrades.
            return runningBatch && getAnimationState() == State.RUNNING
                    ? CLIP_TICKS * machine.animationProgress(partialTick) : elapsed;
        }

        private boolean isCurrent(double animationTick, double effectTick) {
            return machine.getLevel() != null && machine.getLevel().isClientSide
                    && machine.status() == Status.WORKING
                    && animationTick - effectTick <= Math.max(2, 1.5 * CLIP_TICKS / machine.animationTicks());
        }
    }

    private static void particles(PressBlockEntity machine, String effect) {
        Level level = machine.getLevel();
        var pos = machine.getBlockPos();
        Direction front = machine.facing();
        Direction right = front.getCounterClockWise();
        boolean high = effect.equals("high") || effect.equals("load");
        double side = high ? -.13 : .15;
        double x = pos.getX() + .5 + front.getStepX() * .07 + right.getStepX() * side;
        double z = pos.getZ() + .5 + front.getStepZ() * .07 + right.getStepZ() * side;
        double y = pos.getY() + (high ? 1.62 : 1.31);
        var kind = effect.equals("load") ? ParticleTypes.SMOKE : ParticleTypes.CRIT;
        for (int i = 0; i < 4; i++) {
            double vx = (level.random.nextDouble() - .5) * .12;
            double vz = (level.random.nextDouble() - .5) * .12;
            level.addParticle(kind, x + vx, y, z + vz, vx, .025 + i * .009, vz);
        }
    }

    private PressAnimation() {}
}
