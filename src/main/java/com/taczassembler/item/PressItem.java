package com.taczassembler.item;

import com.taczassembler.client.render.PressItemExtensions;
import com.taczassembler.inventory.PressInventory;
import java.text.NumberFormat;
import java.util.List;
import java.util.function.Consumer;
import javax.annotation.Nullable;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.animatable.GeoItem;
import software.bernie.geckolib.core.animatable.instance.AnimatableInstanceCache;
import software.bernie.geckolib.core.animation.AnimatableManager;
import software.bernie.geckolib.util.GeckoLibUtil;

public final class PressItem extends BlockItem implements GeoItem {
    private final AnimatableInstanceCache animations = GeckoLibUtil.createInstanceCache(this);

    public PressItem(Block block) {
        super(block, new Properties());
    }

    @OnlyIn(Dist.CLIENT)
    @Override
    public void initializeClient(Consumer<IClientItemExtensions> consumer) {
        consumer.accept(new PressItemExtensions());
    }

    /** Shows what a harvested cabinet carries: its charge, template, upgrades and settings. */
    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        CompoundTag data = BlockItem.getBlockEntityData(stack);
        if (data == null) {
            return;
        }
        NumberFormat format = NumberFormat.getIntegerInstance();
        if (data.getInt("Energy") > 0) {
            tooltip.add(Component.translatable("tooltip.tacz_assembler.ammunition_press.energy", format.format(data.getInt("Energy")))
                    .withStyle(ChatFormatting.GRAY));
        }
        if (data.contains("Inventory")) {
            PressInventory kept = new PressInventory(() -> {});
            kept.deserializeNBT(data.getCompound("Inventory"));
            ItemStack template = kept.getStackInSlot(PressInventory.TEMPLATE);
            if (!template.isEmpty()) {
                tooltip.add(template.getHoverName().copy().withStyle(ChatFormatting.GRAY));
            }
            for (int slot = PressInventory.SPEED; slot < PressInventory.UPGRADE_END; slot++) {
                ItemStack upgrade = kept.getStackInSlot(slot);
                if (!upgrade.isEmpty()) {
                    tooltip.add(Component.translatable("tooltip.tacz_assembler.ammunition_press.upgrade", upgrade.getCount(),
                            upgrade.getHoverName()).withStyle(ChatFormatting.GRAY));
                }
            }
        }
        if (data.getInt("StockLimit") > 0) {
            tooltip.add(Component.translatable("tooltip.tacz_assembler.ammunition_press.stock", format.format(data.getInt("StockLimit")))
                    .withStyle(ChatFormatting.GRAY));
        }
        tooltip.add(Component.translatable("tooltip.tacz_assembler.ammunition_press.settings").withStyle(ChatFormatting.DARK_GRAY));
    }

    @Override
    public void registerControllers(AnimatableManager.ControllerRegistrar controllers) {}

    @Override
    public AnimatableInstanceCache getAnimatableInstanceCache() {
        return animations;
    }
}
