package com.taczassembler.client.render;

import com.taczassembler.TaczAssemblerMod;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import software.bernie.geckolib.core.animatable.GeoAnimatable;
import software.bernie.geckolib.model.GeoModel;

final class PressModel<T extends GeoAnimatable> extends GeoModel<T> {
    private static final ResourceLocation TEXTURE = asset("textures/block/ammunition_press.png");
    private static final ResourceLocation ANIMATIONS = asset("animations/ammunition_press.animation.json");
    static final RenderType GLASS = RenderType.entityTranslucent(TEXTURE);
    static final RenderType GLOW = RenderType.entityCutout(asset("textures/block/ammunition_press_glowmask.png"));
    private final ResourceLocation model;

    PressModel(boolean item) {
        model = asset(item ? "geo/ammunition_press_item.geo.json" : "geo/ammunition_press.geo.json");
    }

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(TaczAssemblerMod.ID, path);
    }

    @Override
    public ResourceLocation getModelResource(T animatable) {
        return model;
    }

    @Override
    public ResourceLocation getTextureResource(T animatable) {
        return TEXTURE;
    }

    @Override
    public ResourceLocation getAnimationResource(T animatable) {
        return ANIMATIONS;
    }
}
