package com.taczassembler.client.render;

import com.taczassembler.blockentity.PressBlockEntity;
import com.taczassembler.blockentity.PressControls.Face;
import com.taczassembler.blockentity.PressControls.Mode;
import com.taczassembler.blockentity.PressControls.Status;
import com.taczassembler.client.PortColors;
import com.taczassembler.config.ClientConfig;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoBlockRenderer;
import software.bernie.geckolib.renderer.layer.BlockAndItemGeoLayer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;
import software.bernie.geckolib.util.RenderUtils;

public final class PressRenderer extends GeoBlockRenderer<PressBlockEntity> {
    private static final float POLISH_START = .52F;
    private static final float BOX_DEPOSIT = .8848F;
    private static final ItemStack COPPER = new ItemStack(Items.COPPER_INGOT);

    public PressRenderer() {
        super(new PressModel<>(false));
        addRenderLayer(new CarriedItemLayer());
        addRenderLayer(new ChamberLayer());
    }

    @Override
    public long getInstanceId(PressBlockEntity machine) {
        return machine.getBlockPos().asLong();
    }

    @Override
    public void renderRecursively(PoseStack pose, PressBlockEntity machine, GeoBone bone, RenderType type,
                                  MultiBufferSource buffers, VertexConsumer buffer, boolean rerender, float partialTick,
                                  int light, int overlay, float red, float green, float blue, float alpha) {
        String name = bone.getName();
        if (!rerender) {
            if (name.equals("glass") || name.endsWith("_glow")) {
                return;
            }
            if (name.startsWith("rounds_") && name.charAt(name.length() - 1) - '0' >= machine.visibleOutputRows()) {
                return;
            }

            Face face = switch (name) {
                case "port_front" -> Face.FRONT;
                case "port_back" -> Face.BACK;
                case "port_left" -> Face.LEFT;
                case "port_right" -> Face.RIGHT;
                case "port_top" -> Face.TOP;
                case "port_bottom" -> Face.BOTTOM;
                default -> null;
            };
            if (face != null) {
                Mode mode = machine.mode(face);
                if (mode == Mode.OFF || !ClientConfig.SHOW_SIDE_OVERLAYS.get()) {
                    return;
                }
                int tint = PortColors.color(mode);
                red = (tint >> 16 & 255) / 255F;
                green = (tint >> 8 & 255) / 255F;
                blue = (tint & 255) / 255F;
            }
        }
        super.renderRecursively(pose, machine, bone, type, buffers, buffer, rerender, partialTick,
                light, overlay, red, green, blue, alpha);
    }

    private final class CarriedItemLayer extends BlockAndItemGeoLayer<PressBlockEntity> {
        CarriedItemLayer() {
            super(PressRenderer.this);
        }

        @Override
        public void renderForBone(PoseStack pose, PressBlockEntity machine, GeoBone bone, RenderType type,
                                  MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int light, int overlay) {
            if (!bone.getName().equals("carried_item") || machine.chamberItem().isEmpty()
                    || (machine.status() != Status.WORKING && !machine.hasHeldProgress())) {
                return;
            }
            float progress = machine.animationProgress(partialTick);
            if (progress >= BOX_DEPOSIT) {
                return;
            }
            ItemStack stack = progress < POLISH_START ? COPPER : machine.chamberItem();
            pose.pushPose();
            // GeckoLib has already applied the bone's rotation and squash to this pose.
            RenderUtils.translateToPivotPoint(pose, bone);
            float scale = stack == COPPER ? .145F : .21F;
            pose.scale(scale, scale, scale);
            renderStackForBone(pose, bone, stack, machine, buffers, partialTick, light, overlay);
            pose.popPose();
            buffers.getBuffer(type);
        }

        @Override
        protected ItemDisplayContext getTransformTypeForStack(GeoBone bone, ItemStack stack, PressBlockEntity machine) {
            return ItemDisplayContext.FIXED;
        }
    }

    private final class ChamberLayer extends GeoRenderLayer<PressBlockEntity> {
        ChamberLayer() {
            super(PressRenderer.this);
        }

        @Override
        public void render(PoseStack pose, PressBlockEntity machine, BakedGeoModel model, RenderType type,
                           MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int light, int overlay) {
            Status status = machine.status();
            boolean lit = machine.powered();
            GeoBone glass = null;
            for (GeoBone bone : model.topLevelBones()) {
                String name = bone.getName();
                if (name.equals("glass")) {
                    glass = bone;
                } else if (lit && status == Status.WORKING && name.endsWith("_glow")) {
                    draw(pose, machine, bone, PressModel.GLOW, buffers, partialTick,
                            LightTexture.FULL_BRIGHT, overlay, 1, 1, 1);
                } else if (lit && status.isStalled() && name.equals("indicator_glow") && bone.getScaleX() > .95F) {
                    draw(pose, machine, bone, PressModel.GLOW, buffers, partialTick,
                            LightTexture.FULL_BRIGHT, overlay, 1, .63F, .33F);
                }
            }
            if (glass != null) {
                draw(pose, machine, glass, PressModel.GLASS, buffers, partialTick, light, overlay, 1, 1, 1);
            }
        }

        private void draw(PoseStack pose, PressBlockEntity machine, GeoBone bone, RenderType type,
                          MultiBufferSource buffers, float partialTick, int light, int overlay,
                          float red, float green, float blue) {
            renderRecursively(pose, machine, bone, type, buffers, buffers.getBuffer(type), true, partialTick,
                    light, overlay, red, green, blue, 1);
        }
    }
}
