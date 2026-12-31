package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import net.minecraft.client.renderer.entity.EntityRendererManager;
import net.minecraft.client.renderer.entity.MobRenderer;
import net.minecraft.util.ResourceLocation;

/**
 * 原版萝莉渲染：独立模型，0.3 阴影，不套用玩家 HumanoidModel。
 *
 * <p>1.16.5 的渲染器构造器收 {@link EntityRendererManager}（1.20 是
 * {@code EntityRendererProvider.Context}），模型在构造器里直接 new。</p>
 */
public final class LoliRenderer extends MobRenderer<LoliEntity, LoliModel> {

    private static final ResourceLocation TEXTURE =
            new ResourceLocation("lolipickaxe", "textures/entities/loli.png");

    public LoliRenderer(EntityRendererManager manager) {
        super(manager, new LoliModel(), 0.3F);
    }

    @Override
    public ResourceLocation getEntityTexture(LoliEntity entity) {
        return TEXTURE;
    }
}
