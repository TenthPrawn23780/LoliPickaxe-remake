package com.anotherstar.lolipickaxe.mixin;

import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** 只读取实体事件包的目标 id，用于 O(1) 过滤。 */
@Mixin(ClientboundEntityEventPacket.class)
public interface EntityEventPacketAccessor {
    @Accessor("entityId")
    int loli$entityId();
}
