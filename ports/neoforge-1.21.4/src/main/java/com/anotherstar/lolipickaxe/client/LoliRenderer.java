package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.resources.ResourceLocation;

/** 原版萝莉渲染：独立模型，0.3 阴影，不套用玩家 HumanoidModel。 */
public final class LoliRenderer extends MobRenderer<LoliEntity, LoliModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("lolipickaxe", "textures/entities/loli.png");

    public LoliRenderer(EntityRendererProvider.Context context) {
        super(context, new LoliModel(context.bakeLayer(LoliModel.LAYER)), 0.3F);
    }

    @Override
    public ResourceLocation getTextureLocation(LoliEntity entity) {
        return TEXTURE;
    }
}
