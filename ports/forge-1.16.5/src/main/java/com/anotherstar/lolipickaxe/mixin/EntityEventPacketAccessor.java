package com.anotherstar.lolipickaxe.mixin;

import net.minecraft.network.play.server.SEntityStatusPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 只读取实体事件包的目标 id，用于 O(1) 过滤。
 *
 * <p>1.16.5 的实体事件包是 {@code SEntityStatusPacket}（1.20 叫
 * {@code ClientboundEntityEventPacket}）；目标 id 字段在 1.16.5 的 MCP 映射里没有名字，
 * 只能用 SRG 名 {@code field_149164_a} 访问。运行时 Forge 用的正是 SRG 名，
 * 因此 {@code remap = false} 直接按字面名匹配（也让注解处理器不再尝试映射）。</p>
 */
@Mixin(SEntityStatusPacket.class)
public interface EntityEventPacketAccessor {
    @Accessor(value = "field_149164_a", remap = false)
    int loli$entityId();
}
