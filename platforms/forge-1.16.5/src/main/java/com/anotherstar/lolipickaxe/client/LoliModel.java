package com.anotherstar.lolipickaxe.client;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.mojang.blaze3d.matrix.MatrixStack;
import com.mojang.blaze3d.vertex.IVertexBuilder;
import net.minecraft.client.renderer.entity.model.EntityModel;
import net.minecraft.client.renderer.model.ModelRenderer;
import net.minecraft.util.math.MathHelper;

/**
 * 逐部件移植 1.12.2 原版 ModelLoli，贴图尺寸 128×128。
 *
 * <p>1.16.5 没有 1.17+ 的 {@code ModelPart}/{@code LayerDefinition}/{@code PartPose}：
 * 模型就是构造器里手工搭的 {@link ModelRenderer} 树，{@code setRotationPoint} 对应
 * 1.20 的 {@code PartPose.offset}，{@code rotateAngleX/Y/Z} 对应 {@code PartPose.rotation}。</p>
 */
public final class LoliModel extends EntityModel<LoliEntity> {

    private final ModelRenderer root;
    private final ModelRenderer head;
    private final ModelRenderer leftArm;
    private final ModelRenderer rightArm;
    private final ModelRenderer leftLeg;
    private final ModelRenderer rightLeg;

    public LoliModel() {
        this.textureWidth = 128;
        this.textureHeight = 128;

        // root 必须在原点：下面各部件用的是**绝对模型坐标**（腿在 y=17、脚底在 y=24）。
        // 1.16.5 的 LivingRenderer 已经用 scale(-1,-1,1)+translate(0,-1.501,0) 处理了
        // 「模型 y=24 = 脚底」这个约定；root 再设成 y=24 就等于偏移两次，
        // 表现为模型整体沉到碰撞箱下面 1.5 格。
        this.root = new ModelRenderer(this);
        this.root.setRotationPoint(0.0F, 0.0F, 0.0F);

        this.leftLeg = new ModelRenderer(this);
        this.leftLeg.setTextureOffset(0, 0).addBox(-1.5F, -1.0F, -1.5F, 3, 8, 3);
        this.leftLeg.setRotationPoint(2.0F, 17.0F, 0.0F);

        this.rightLeg = new ModelRenderer(this);
        this.rightLeg.setTextureOffset(12, 0).addBox(-1.5F, -1.0F, -1.5F, 3, 8, 3);
        this.rightLeg.setRotationPoint(-2.0F, 17.0F, 0.0F);

        ModelRenderer body = new ModelRenderer(this);
        body.setTextureOffset(0, 41).addBox(-5.0F, 2.0F, -5.0F, 10, 2, 10);
        body.setTextureOffset(4, 31).addBox(-4.0F, 0.0F, -4.0F, 8, 2, 8);
        body.setTextureOffset(8, 20).addBox(-3.0F, -5.0F, -3.0F, 6, 5, 6);
        body.setTextureOffset(12, 13).addBox(-2.0F, -8.0F, -2.0F, 4, 3, 4);
        body.setRotationPoint(0.0F, 14.0F, 0.0F);

        this.head = new ModelRenderer(this);
        this.head.setTextureOffset(48, 0).addBox(-4.0F, -4.5F, -4.0F, 8, 8, 8, -0.5F);
        this.head.setRotationPoint(0.0F, 5.0F, 0.0F);

        ModelRenderer hair = new ModelRenderer(this);
        hair.setTextureOffset(80, 0).addBox(-4.0F, -4.5F, -4.0F, 8, 1, 8);
        hair.setTextureOffset(80, 9).addBox(-4.0F, -3.5F, 3.0F, 8, 9, 1);
        hair.setTextureOffset(112, 24).addBox(-3.0F, 5.5F, 3.0F, 6, 2, 1);
        hair.setTextureOffset(80, 19).addBox(-2.0F, 7.5F, 3.5F, 4, 1, 1);
        hair.setTextureOffset(90, 19).addBox(-2.0F, 8.5F, 4.0F, 4, 1, 1);
        hair.setTextureOffset(80, 21).addBox(-1.0F, 9.5F, 4.5F, 2, 1, 1);
        hair.setTextureOffset(86, 21).addBox(-1.0F, 10.5F, 5.0F, 2, 1, 1);
        hair.setTextureOffset(104, 14).addBox(0.0F, -1.5F, -4.0F, 1, 1, 1);
        hair.setTextureOffset(98, 15).addBox(1.0F, -3.5F, -4.0F, 1, 1, 1);
        hair.setTextureOffset(104, 12).addBox(-2.0F, -3.5F, -4.0F, 1, 1, 1);
        hair.setTextureOffset(98, 17).addBox(-4.0F, -1.5F, -4.0F, 1, 1, 1);
        hair.setTextureOffset(104, 16).addBox(3.0F, -1.5F, -4.0F, 1, 1, 1);
        hair.setTextureOffset(104, 9).addBox(-1.0F, -3.5F, -4.0F, 2, 2, 1);
        hair.setTextureOffset(98, 9).addBox(2.0F, -3.5F, -4.0F, 2, 2, 1);
        hair.setTextureOffset(98, 12).addBox(-4.0F, -3.5F, -4.0F, 2, 2, 1);
        hair.setTextureOffset(112, 0).addBox(-4.0F, -3.5F, -3.0F, 1, 4, 6);
        hair.setTextureOffset(102, 18).addBox(-4.0F, 0.5F, -1.0F, 1, 1, 4);
        hair.setTextureOffset(112, 20).addBox(-4.0F, 1.5F, 1.0F, 1, 1, 2);
        hair.setTextureOffset(124, 20).addBox(-4.0F, 2.5F, 2.0F, 1, 1, 1);
        hair.setTextureOffset(102, 23).addBox(3.0F, 0.5F, -1.0F, 1, 1, 4);
        hair.setTextureOffset(118, 20).addBox(3.0F, 1.5F, 1.0F, 1, 1, 2);
        hair.setTextureOffset(124, 22).addBox(3.0F, 2.5F, 2.0F, 1, 1, 1);
        hair.setTextureOffset(112, 10).addBox(3.0F, -3.5F, -3.0F, 1, 4, 6);
        hair.setRotationPoint(0.0F, 0.0F, 0.0F);
        this.head.addChild(hair);

        this.leftArm = new ModelRenderer(this);
        this.leftArm.setTextureOffset(26, 0).addBox(0.0F, 2.0F, -1.0F, 2, 5, 2);
        this.leftArm.setTextureOffset(24, 7).addBox(-0.5F, -1.0F, -1.5F, 3, 3, 3);
        this.leftArm.setRotationPoint(3.0F, 10.0F, 0.0F);
        this.leftArm.rotateAngleZ = -0.3491F;

        this.rightArm = new ModelRenderer(this);
        this.rightArm.setTextureOffset(38, 0).addBox(-2.0F, 2.0F, -1.0F, 2, 5, 2);
        this.rightArm.setTextureOffset(36, 7).addBox(-2.5F, -1.0F, -1.5F, 3, 3, 3);
        this.rightArm.setRotationPoint(-3.0F, 10.0F, 0.0F);
        this.rightArm.rotateAngleZ = 0.3491F;

        this.root.addChild(body);
        this.root.addChild(this.head);
        this.root.addChild(this.leftArm);
        this.root.addChild(this.rightArm);
        this.root.addChild(this.leftLeg);
        this.root.addChild(this.rightLeg);
    }

    @Override
    public void setRotationAngles(LoliEntity entity, float limbSwing, float limbSwingAmount,
                                  float ageInTicks, float netHeadYaw, float headPitch) {
        this.leftArm.rotateAngleX = MathHelper.cos(limbSwing + (float) Math.PI) * limbSwingAmount * 1.5F;
        this.rightArm.rotateAngleX = MathHelper.cos(limbSwing) * limbSwingAmount * 1.5F;
        this.leftLeg.rotateAngleX = MathHelper.cos(limbSwing) * limbSwingAmount * 1.5F;
        this.rightLeg.rotateAngleX = MathHelper.cos(limbSwing + (float) Math.PI) * limbSwingAmount * 1.5F;
        this.head.rotateAngleY = netHeadYaw * ((float) Math.PI / 180.0F);
        this.head.rotateAngleX = headPitch * ((float) Math.PI / 180.0F);
    }

    @Override
    public void render(MatrixStack matrixStack, IVertexBuilder buffer, int packedLight,
                       int packedOverlay, float red, float green, float blue, float alpha) {
        this.root.render(matrixStack, buffer, packedLight, packedOverlay, red, green, blue, alpha);
    }
}
