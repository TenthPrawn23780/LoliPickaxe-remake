package com.anotherstar.lolipickaxe.mixin;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.combat.LoliArbiter;
import net.minecraft.entity.item.ItemEntity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** 绝对防御：受保护玩家的任何 drop（含外部模组强制掉落）都被拒绝。 */
@Mixin(PlayerEntity.class)
public abstract class PlayerDropMixin {

    @Inject(method = "dropItem", at = @At("HEAD"), cancellable = true)
    private void loli$blockDrop(ItemStack stack, boolean throwRandomly, CallbackInfoReturnable<ItemEntity> cir) {
        PlayerEntity self = (PlayerEntity) (Object) this;
        if (LoliArbiter.allowDrop(self)) return;
        // 只拦「萝莉镐」这一件关键物品；其它物品（升级材料等）允许正常掉落。
        // 关键点：调用方通常已经先把物品从背包扣掉了（ServerPlayer#drop 先 decrStackSize
        // 再 dropItem），只返回 null 会让物品凭空消失。这里直接把物品放回背包，
        // 放不下就进专属储物室，保证任何情况下都不会丢。
        // 只拦「防丢弃」生效等级（阶乘集合 >= 5）以上的萝莉镐；其余按正常掉落处理。
        if (!LoliArbiter.guardsDrop(stack)) return;
        // 只在服务端回收：客户端本地改背包不会同步，还会和服务端结果打架。
        if (!self.world.isRemote) {
            // 三处都存不下时不要取消丢弃，让它正常掉出来——宁可掉在地上也不能凭空消失。
            if (!LoliArbiter.recoverDropped(self, stack)) return;
            // 客户端本地也跑过 drop（已经把自己背包那格清空），服务端补回后净变化为 0，
            // detectAndSendChanges 认为「没变化」不发包，客户端就一直显示空。
            // 这里强制把玩家背包整格同步过去。
            if (self instanceof net.minecraft.entity.player.ServerPlayerEntity) {
                net.minecraft.entity.player.ServerPlayerEntity sp =
                        (net.minecraft.entity.player.ServerPlayerEntity) self;
                for (int i = 0; i < sp.inventory.getSizeInventory(); i++) {
                    sp.connection.sendPacket(new net.minecraft.network.play.server.SSetSlotPacket(
                            -2, i, sp.inventory.getStackInSlot(i)));
                }
                sp.connection.sendPacket(new net.minecraft.network.play.server.SSetSlotPacket(
                        -2, -1, sp.inventory.getItemStack()));
            }
        }
        cir.setReturnValue(null);
    }
}
