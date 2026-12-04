package com.anotherstar.lolipickaxe.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** 三种恶搞 TNT：蓝屏 / 退出 / 失败响应。爆炸后给附近玩家施加对应效果。 */
public class SafeEffectTntBlock extends Block {

    public enum EffectType { BLUE_SCREEN, EXIT, FAIL_RESPOND }

    public record PendingEffect(BlockPos pos, EffectType type, int fuse) {}

    private final EffectType type;

    public SafeEffectTntBlock(EffectType type, Properties props) {
        super(props);
        this.type = type;
    }

    @Override
    public InteractionResult use(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        FuseEvents.ignite(level, pos, type);
        level.removeBlock(pos, false);
        return InteractionResult.CONSUME;
    }

    /** 引信与爆炸结算。 */
    public static final class FuseEvents {

        private static final Map<BlockPos, PendingEffect> PENDING = new ConcurrentHashMap<>();

        public static void ignite(Level level, BlockPos pos, EffectType type) {
            PENDING.put(pos.immutable(), new PendingEffect(pos.immutable(), type, 40));
        }

        public static void tick(ServerLevel level) {
            PENDING.entrySet().removeIf(e -> {
                PendingEffect p = e.getValue();
                if (p.fuse() > 0) {
                    PENDING.put(e.getKey(), new PendingEffect(p.pos(), p.type(), p.fuse() - 1));
                    return false;
                }
                explode(level, p);
                return true;
            });
        }

        private static void explode(ServerLevel level, PendingEffect p) {
            level.explode(null, p.pos().getX() + 0.5D, p.pos().getY() + 0.5D, p.pos().getZ() + 0.5D, 2.0F, Level.ExplosionInteraction.NONE);
            int ticks = p.type() == EffectType.BLUE_SCREEN ? 160 : 120;
            for (net.minecraft.server.level.ServerPlayer player : level.getPlayers(pl -> pl.blockPosition().distSqr(p.pos()) < 64 * 64)) {
                // 氪金萝莉持有者无视「崩溃 / 蓝屏 / 无响应」效果。
                if (com.anotherstar.lolipickaxe.event.LoliCombat.isUltimateHolder(player)) continue;
                // 实装效果：断开连接 / 不可关闭的全屏画面，与近战触发的打击一致。
                com.anotherstar.lolipickaxe.network.ModNetwork.sendClientEffect(player, p.type().ordinal(), ticks);
            }
        }

        private FuseEvents() {}
    }

    private SafeEffectTntBlock() { this(EffectType.BLUE_SCREEN, Properties.of()); }
}
