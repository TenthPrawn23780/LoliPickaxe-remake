package com.anotherstar.lolipickaxe.block;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.AABB;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.network.ModNetwork;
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

    // Forge 1.21.1：Block.use 拆成 useItemOn / useWithoutItem。
    @Override
    public net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return BlockUseCompat.toItemResult(igniteLegacy(state, level, pos, player));
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return igniteLegacy(state, level, pos, player);
    }

    private InteractionResult igniteLegacy(BlockState state, Level level, BlockPos pos, Player player) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        FuseEvents.ignite(level, pos, type);
        level.removeBlock(pos, false);
        return InteractionResult.CONSUME;
    }

    /** 引信与爆炸结算。 */
    public static final class FuseEvents {

        /** 引信必须按「维度 + 坐标」区分，否则主世界与下界同坐标的 TNT 会互相串爆。 */
        private record FuseKey(net.minecraft.resources.ResourceKey<Level> dimension, BlockPos pos) {}

        private static final Map<FuseKey, PendingEffect> PENDING = new ConcurrentHashMap<>();
        private static final int DEFAULT_FUSE = 40;

        public static void ignite(Level level, BlockPos pos, EffectType type) {
            PENDING.put(new FuseKey(level.dimension(), pos.immutable()), new PendingEffect(pos.immutable(), type, DEFAULT_FUSE));
        }

        public static void tick(ServerLevel level) {
            if (PENDING.isEmpty()) return;
            var dimension = level.dimension();
            var iterator = PENDING.entrySet().iterator();
            while (iterator.hasNext()) {
                var entry = iterator.next();
                if (!entry.getKey().dimension().equals(dimension)) continue;
                PendingEffect pending = entry.getValue();
                int left = pending.fuse() - 1;
                if (left > 0) {
                    entry.setValue(new PendingEffect(pending.pos(), pending.type(), left));
                    continue;
                }
                iterator.remove();
                BlockPos pos = pending.pos();
                level.explode(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        2.0F, Level.ExplosionInteraction.NONE);
                // 原版三种炸弹：爆炸后给 5 格内玩家施加蓝屏/崩溃/无响应效果；持有氪金萝莉的玩家无效。
                int effect = pending.type() == EffectType.BLUE_SCREEN ? 0
                        : pending.type() == EffectType.EXIT ? 1 : 2;
                int ticks = pending.type() == EffectType.BLUE_SCREEN ? 160 : 120;
                for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class,
                        new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0D, pos.getY() + 1.0D, pos.getZ() + 1.0D).inflate(5.0D))) {
                    if (player.distanceToSqr(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 25.0D) continue;
                    if (Protection.isUltimateHolder(player)) continue;
                    ModNetwork.sendClientEffect(player, effect, ticks);
                }
            }
        }

        private FuseEvents() {}
    }

    private SafeEffectTntBlock() { this(EffectType.BLUE_SCREEN, Properties.of()); }
}
