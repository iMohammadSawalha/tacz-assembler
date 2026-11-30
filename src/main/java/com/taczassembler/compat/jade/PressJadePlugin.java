package com.taczassembler.compat.jade;

import com.taczassembler.TaczAssemblerMod;
import com.taczassembler.block.PressBlock;
import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.blockentity.PressUpperBlockEntity;
import com.taczassembler.crafting.AmmoRecipes;
import com.taczassembler.item.BlueprintItem;
import com.tacz.guns.crafting.GunSmithTableIngredient;
import com.tacz.guns.crafting.GunSmithTableRecipe;
import java.text.NumberFormat;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import snownee.jade.api.BlockAccessor;
import snownee.jade.api.IBlockComponentProvider;
import snownee.jade.api.IServerDataProvider;
import snownee.jade.api.ITooltip;
import snownee.jade.api.IWailaClientRegistration;
import snownee.jade.api.IWailaCommonRegistration;
import snownee.jade.api.IWailaPlugin;
import snownee.jade.api.WailaPlugin;
import snownee.jade.api.config.IPluginConfig;

/** Shows what the Ammunition Press is making, its progress or why it stopped, and its stock limit. */
@WailaPlugin
public final class PressJadePlugin implements IWailaPlugin {
    private static final ResourceLocation UID = ResourceLocation.fromNamespaceAndPath(TaczAssemblerMod.ID, "ammunition_press");

    @Override
    public void register(IWailaCommonRegistration registration) {
        registration.registerBlockDataProvider(Provider.INSTANCE, PressBlockEntity.class);
        registration.registerBlockDataProvider(Provider.INSTANCE, PressUpperBlockEntity.class);
    }

    @Override
    public void registerClient(IWailaClientRegistration registration) {
        registration.registerBlockComponent(Provider.INSTANCE, PressBlock.class);
    }

    private enum Provider implements IBlockComponentProvider, IServerDataProvider<BlockAccessor> {
        INSTANCE;

        @Override
        public ResourceLocation getUid() {
            return UID;
        }

        @Override
        public void appendServerData(CompoundTag data, BlockAccessor accessor) {
            BlockEntity target = accessor.getBlockEntity();
            if (target instanceof PressUpperBlockEntity) {
                target = accessor.getLevel().getBlockEntity(accessor.getPosition().below());
            }
            if (!(target instanceof PressBlockEntity machine)) {
                return;
            }
            CompoundTag tag = new CompoundTag();
            tag.putInt("Status", machine.status().ordinal());
            tag.putInt("Progress", machine.progress());
            tag.putInt("Ticks", machine.settings().ticks());
            tag.putInt("Batches", machine.settings().batches());
            tag.putInt("Missing", machine.missingIngredient());
            tag.putInt("MissingCount", machine.missingCount());
            tag.putInt("StockLimit", machine.stockLimit());
            tag.putInt("StockCount", machine.stockCount());
            ResourceLocation ammo = BlueprintItem.ammoId(machine.inventory().getStackInSlot(0));
            if (ammo != null) {
                tag.putString("Ammo", ammo.toString());
            }
            data.put("tacz_assembler", tag);
        }

        @Override
        public void appendTooltip(ITooltip tooltip, BlockAccessor accessor, IPluginConfig config) {
            CompoundTag tag = accessor.getServerData().getCompound("tacz_assembler");
            if (tag.isEmpty()) {
                return;
            }
            NumberFormat format = NumberFormat.getIntegerInstance();
            ResourceLocation ammo = ResourceLocation.tryParse(tag.getString("Ammo"));
            GunSmithTableRecipe recipe = AmmoRecipes.find(accessor.getLevel().getRecipeManager(), ammo);
            int batches = Math.max(1, tag.getInt("Batches"));
            if (recipe != null) {
                ItemStack output = recipe.getOutput();
                tooltip.add(Component.translatable("jade.tacz_assembler.making", output.getHoverName(),
                        format.format((long) output.getCount() * batches)));
            }
            Status[] statuses = Status.values();
            Status status = statuses[Math.floorMod(tag.getInt("Status"), statuses.length)];
            if (status == Status.WORKING) {
                int percent = (int) (100L * tag.getInt("Progress") / Math.max(1, tag.getInt("Ticks")));
                tooltip.add(Component.translatable("jade.tacz_assembler.progress", percent).withStyle(ChatFormatting.GREEN));
            } else {
                tooltip.add(statusLine(status, tag, recipe, format));
            }
            if (tag.getInt("StockLimit") > 0) {
                tooltip.add(Component.translatable("jade.tacz_assembler.stock", format.format(tag.getInt("StockCount")),
                        format.format(tag.getInt("StockLimit"))).withStyle(ChatFormatting.GRAY));
            }
        }

        private static Component statusLine(Status status, CompoundTag tag, GunSmithTableRecipe recipe, NumberFormat format) {
            int missing = tag.getInt("Missing");
            if (status == Status.MISSING_INPUTS && recipe != null && missing >= 0 && missing < recipe.getInputs().size()) {
                GunSmithTableIngredient ingredient = recipe.getInputs().get(missing);
                ItemStack[] items = ingredient.getIngredient().getItems();
                Component name = items.length == 0 ? Component.translatable("gui.tacz_assembler.ingredient") : items[0].getHoverName();
                return Component.translatable("gui.tacz_assembler.missing", name, format.format(tag.getInt("MissingCount")))
                        .withStyle(ChatFormatting.RED);
            }
            if (status == Status.STOCK_FULL) {
                return Component.translatable("gui.tacz_assembler.status.stock_full").withStyle(ChatFormatting.GRAY);
            }
            ChatFormatting color = status.isStalled() || status == Status.NO_POWER ? ChatFormatting.RED : ChatFormatting.GRAY;
            return status.label().copy().withStyle(color);
        }
    }
}
