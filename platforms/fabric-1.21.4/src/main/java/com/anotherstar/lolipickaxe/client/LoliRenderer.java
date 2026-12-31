package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.resources.ResourceLocation;

/**
 * 原版萝莉渲染：独立模型，0.3 阴影，不套用玩家 HumanoidModel。
 *
 * <p>1.21.2+：MobRenderer 变为三泛型 {@code <T, S extends LivingEntityRenderState, M extends EntityModel<S>>}，
 * 贴图与阴影改为从 RenderState 取。</p>
 */
public final class LoliRenderer extends MobRenderer<LoliEntity, LivingEntityRenderState, LoliModel> {

    private static final ResourceLocation TEXTURE =
            ResourceLocation.fromNamespaceAndPath("lolipickaxe", "textures/entities/loli.png");

    public LoliRenderer(EntityRendererProvider.Context context) {
        super(context, new LoliModel(context.bakeLayer(LoliModel.LAYER)), 0.3F);
    }

    @Override
    public LivingEntityRenderState createRenderState() {
        return new LivingEntityRenderState();
    }

    @Override
    public ResourceLocation getTextureLocation(LivingEntityRenderState state) {
        return TEXTURE;
    }
}
