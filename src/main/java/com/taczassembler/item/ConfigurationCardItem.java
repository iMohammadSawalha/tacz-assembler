package com.taczassembler.item;

import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressControls.Face;
import com.taczassembler.blockentity.PressControls.Mode;
import com.taczassembler.blockentity.PressControls.Redstone;
import com.taczassembler.inventory.PressPorts;
import com.taczassembler.tools.PressTools;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.List;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

/**
 * Copies a press's sides, redstone mode, auto input/output and stock limit (Shift-right-click) and
 * pastes them onto other presses (right-click). Shift-right-click in the air clears it.
 */
public final class ConfigurationCardItem extends Item {
    private static final String SETTINGS = "PressSettings";

    public ConfigurationCardItem() {
        super(new Properties().stacksTo(1));
    }

    @Nullable
    public static CompoundTag settings(ItemStack stack) {
        return stack.getTag() != null && stack.getTag().contains(SETTINGS) ? stack.getTag().getCompound(SETTINGS) : null;
    }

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
        if (player.isSecondaryUseActive()) {
            stack.getOrCreateTag().put(SETTINGS, machine.writeSettings());
            player.displayClientMessage(Component.translatable("message.tacz_assembler.card.copied"), true);
            level.playSound(null, machine.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, .6F, 1.4F);
        } else if (settings(stack) != null) {
            machine.applySettings(settings(stack));
            player.displayClientMessage(Component.translatable("message.tacz_assembler.card.pasted"), true);
            level.playSound(null, machine.getBlockPos(), SoundEvents.UI_CARTOGRAPHY_TABLE_TAKE_RESULT, SoundSource.BLOCKS, .6F, 1.0F);
        } else {
            player.displayClientMessage(Component.translatable("message.tacz_assembler.card.empty"), true);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player.isSecondaryUseActive() && settings(stack) != null) {
            stack.removeTagKey(SETTINGS);
            if (!level.isClientSide) {
                player.displayClientMessage(Component.translatable("message.tacz_assembler.card.cleared"), true);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        return InteractionResultHolder.pass(stack);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return settings(stack) != null;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag data = settings(stack);
        if (data == null) {
            tooltip.add(Component.translatable("tooltip.tacz_assembler.card.blank").withStyle(ChatFormatting.GRAY));
            tooltip.add(Component.translatable("tooltip.tacz_assembler.card.copy_hint").withStyle(ChatFormatting.DARK_GRAY));
            return;
        }
        List<Component> ports = new ArrayList<>();
        for (Face face : Face.values()) {
            Mode mode = PressPorts.unpackMode(data.getInt("SideModes"), face);
            if (mode != Mode.OFF) {
                ports.add(Component.translatable("tooltip.tacz_assembler.card.port", face.label(), mode.label()));
            }
        }
        MutableComponent sides = Component.translatable("tooltip.tacz_assembler.card.sides");
        sides.append(ports.isEmpty() ? Component.translatable("tooltip.tacz_assembler.card.none") : joined(ports));
        tooltip.add(sides.withStyle(ChatFormatting.GRAY));
        Redstone redstone = Redstone.values()[Math.floorMod(data.getInt("Redstone"), Redstone.values().length)];
        tooltip.add(Component.translatable("tooltip.tacz_assembler.card.redstone", redstone.label()).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.tacz_assembler.card.auto",
                onOff(data.getBoolean("AutoPull")), onOff(data.getBoolean("AutoPush"))).withStyle(ChatFormatting.GRAY));
        int limit = data.getInt("StockLimit");
        tooltip.add(Component.translatable("tooltip.tacz_assembler.card.stock", limit > 0
                ? Component.literal(NumberFormat.getIntegerInstance().format(limit))
                : Component.translatable("gui.tacz_assembler.stock_off")).withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.tacz_assembler.card.paste_hint").withStyle(ChatFormatting.DARK_GRAY));
        tooltip.add(Component.translatable("tooltip.tacz_assembler.card.clear_hint").withStyle(ChatFormatting.DARK_GRAY));
    }

    private static Component onOff(boolean on) {
        return Component.translatable(on ? "gui.tacz_assembler.on" : "gui.tacz_assembler.off");
    }

    private static Component joined(List<Component> parts) {
        MutableComponent out = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                out.append(", ");
            }
            out.append(parts.get(i));
        }
        return out;
    }
}
