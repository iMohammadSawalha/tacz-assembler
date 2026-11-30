package com.taczassembler.item;

import com.taczassembler.config.CommonConfig;
import java.util.List;
import java.util.Locale;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.tools.PressTools;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.ForgeConfigSpec;

/** A press upgrade; its tooltip says exactly what it does and how many one machine takes. */
public final class UpgradeItem extends Item {
    public enum Kind { SPEED, EFFICIENCY, PARALLEL, MUFFLER }

    private final Kind kind;
    private final int limit;

    public UpgradeItem(Kind kind, int limit) {
        super(new Properties());
        this.kind = kind;
        this.limit = limit;
    }

    public int limit() {
        return limit;
    }

    /** What one upgrade does, with the server's configured percentages when they are known. */
    public List<Component> effectLines() {
        String key = "tooltip.tacz_assembler.upgrade." + kind.name().toLowerCase(Locale.ROOT);
        Integer percent = switch (kind) {
            case SPEED -> configured(CommonConfig.SPEED_REDUCTION);
            case EFFICIENCY -> configured(CommonConfig.EFFICIENCY_REDUCTION);
            default -> null;
        };
        Component effect = kind == Kind.SPEED || kind == Kind.EFFICIENCY
                ? percent == null ? Component.translatable(key + ".unknown") : Component.translatable(key, percent)
                : Component.translatable(key);
        Component note = Component.translatable(key + ".note");
        return kind == Kind.MUFFLER ? List.of(effect) : List.of(effect, note);
    }

    @Nullable
    private static Integer configured(ForgeConfigSpec.IntValue value) {
        try {
            return value.get();
        } catch (IllegalStateException notLoaded) {
            return null;                          // e.g. before the server config reaches the client
        }
    }

    /** Right-click a press to install one; Shift-right-click installs as many as fit. */
    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext context) {
        Level level = context.getLevel();
        PressBlockEntity machine = PressTools.machineAt(level, context.getClickedPos());
        Player player = context.getPlayer();
        if (machine == null || player == null) {
            return InteractionResult.PASS;
        }
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        int installed = machine.installUpgrade(stack, player.isSecondaryUseActive() ? stack.getCount() : 1);
        int now = machine.upgradeCount(stack);
        if (installed > 0) {
            if (!player.getAbilities().instabuild) {
                stack.shrink(installed);
            }
            player.displayClientMessage(Component.translatable("message.tacz_assembler.upgrade.installed",
                    installed, getDescription(), now, limit), true);
            level.playSound(null, machine.getBlockPos(), SoundEvents.ARMOR_EQUIP_IRON, SoundSource.BLOCKS, .6F, 1.3F);
        } else {
            player.displayClientMessage(Component.translatable("message.tacz_assembler.upgrade.full",
                    getDescription(), now, limit), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        for (Component line : effectLines()) {
            tooltip.add(line.copy().withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.tacz_assembler.upgrade.limit", limit).withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.tacz_assembler.upgrade.install_hint").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.tacz_assembler.upgrade.install_all_hint").withStyle(ChatFormatting.DARK_GRAY));
    }
}
