package com.taczassembler.client.render;

import com.taczassembler.item.PressItem;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraftforge.client.extensions.common.IClientItemExtensions;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.renderer.GeoItemRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

public final class PressItemExtensions implements IClientItemExtensions {
    private BlockEntityWithoutLevelRenderer renderer;

    @Override
    public BlockEntityWithoutLevelRenderer getCustomRenderer() {
        if (renderer == null) {
            renderer = new ItemRenderer();
        }
        return renderer;
    }

    private static final class ItemRenderer extends GeoItemRenderer<PressItem> {
        ItemRenderer() {
            super(new PressModel<>(true));
            useEntityGuiLighting = true;
            addRenderLayer(new GeoRenderLayer<>(this) {
                @Override
                public void render(PoseStack pose, PressItem item, BakedGeoModel model, RenderType type,
                                   MultiBufferSource buffers, VertexConsumer buffer, float partialTick, int light, int overlay) {
                    for (GeoBone bone : model.topLevelBones()) {
                        if (bone.getName().equals("glass")) {
                            renderRecursively(pose, item, bone, PressModel.GLASS, buffers,
                                    buffers.getBuffer(PressModel.GLASS), true, partialTick, light, overlay, 1, 1, 1, 1);
                        }
                    }
                }
            });
        }

        @Override
        public void preRender(PoseStack pose, PressItem item, BakedGeoModel model, MultiBufferSource buffers,
                              VertexConsumer buffer, boolean rerender, float partialTick, int light, int overlay,
                              float red, float green, float blue, float alpha) {
            super.preRender(pose, item, model, buffers, buffer, rerender, partialTick, light, overlay, red, green, blue, alpha);
            if (!rerender) {
                pose.translate(0, -1, 0);
            }
        }

        @Override
        public void renderRecursively(PoseStack pose, PressItem item, GeoBone bone, RenderType type,
                                      MultiBufferSource buffers, VertexConsumer buffer, boolean rerender, float partialTick,
                                      int light, int overlay, float red, float green, float blue, float alpha) {
            if (rerender || !bone.getName().equals("glass")) {
                super.renderRecursively(pose, item, bone, type, buffers, buffer, rerender, partialTick,
                        light, overlay, red, green, blue, alpha);
            }
        }
    }
}
