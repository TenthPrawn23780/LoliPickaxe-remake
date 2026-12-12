package com.anotherstar.lolipickaxe.mixin;

import net.minecraft.network.play.server.SEntityStatusPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/**
 * 只读取实体事件包的目标 id，用于 O(1) 过滤。
 *
 * <p>1.16.5 的实体事件包是 {@code SEntityStatusPacket}（1.20 叫
 * {@code ClientboundEntityEventPacket}），内部字段同样叫 {@code entityId}。</p>
 */
@Mixin(SEntityStatusPacket.class)
public interface EntityEventPacketAccessor {
    @Accessor("entityId")
    int loli$entityId();
}
