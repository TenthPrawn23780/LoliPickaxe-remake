package com.anotherstar.lolipickaxe.block;

import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResultType;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.entity.player.ServerPlayerEntity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.world.World;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockRayTraceResult;

import com.anotherstar.lolipickaxe.combat.Protection;
import com.anotherstar.lolipickaxe.network.ModNetwork;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.util.RegistryKey;

/** 三种恶搞 TNT：蓝屏 / 退出 / 失败响应。爆炸后给附近玩家施加对应效果。 */
public class SafeEffectTntBlock extends Block {

    public enum EffectType { BLUE_SCREEN, EXIT, FAIL_RESPOND }public static final class PendingEffect {
    private final BlockPos pos;
    private final EffectType type;
    private final int fuse;

    public PendingEffect(BlockPos pos, EffectType type, int fuse) {
        this.pos = pos;
        this.type = type;
        this.fuse = fuse;
    }

    public BlockPos pos() { return pos; }
    public EffectType type() { return type; }
    public int fuse() { return fuse; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof PendingEffect)) return false;
            PendingEffect other = (PendingEffect) o;
            return java.util.Objects.equals(this.pos, other.pos) && java.util.Objects.equals(this.type, other.type) && java.util.Objects.equals(this.fuse, other.fuse);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.pos) ^ java.util.Objects.hashCode(this.type) ^ java.util.Objects.hashCode(this.fuse);
        }

        @Override
        public String toString() {
            return "PendingEffect(" + "pos=" + this.pos + ", " + "type=" + this.type + ", " + "fuse=" + this.fuse + ")";
        }
    }

    private final EffectType type;

    public SafeEffectTntBlock(EffectType type, AbstractBlock.Properties props) {
        super(props);
        this.type = type;
    }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (level.isRemote) return ActionResultType.SUCCESS;
        FuseEvents.ignite(level, pos, type);
        level.removeBlock(pos, false);
        return ActionResultType.CONSUME;
    }

    /** 引信与爆炸结算。 */
    public static final class FuseEvents {

        /** 引信必须按「维度 + 坐标」区分，否则主世界与下界同坐标的 TNT 会互相串爆。 */private static final class FuseKey {
    private final net.minecraft.util.RegistryKey<World> dimension;
    private final BlockPos pos;

    public FuseKey(net.minecraft.util.RegistryKey<World> dimension, BlockPos pos) {
        this.dimension = dimension;
        this.pos = pos;
    }

    public net.minecraft.util.RegistryKey<World> dimension() { return dimension; }
    public BlockPos pos() { return pos; }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof FuseKey)) return false;
            FuseKey other = (FuseKey) o;
            return java.util.Objects.equals(this.dimension, other.dimension) && java.util.Objects.equals(this.pos, other.pos);
        }

        @Override
        public int hashCode() {
            return java.util.Objects.hashCode(this.dimension) ^ java.util.Objects.hashCode(this.pos);
        }

        @Override
        public String toString() {
            return "FuseKey(" + "dimension=" + this.dimension + ", " + "pos=" + this.pos + ")";
        }
    }

        private static final Map<FuseKey, PendingEffect> PENDING = new ConcurrentHashMap<>();
        private static final int DEFAULT_FUSE = 40;

        public static void ignite(World level, BlockPos pos, EffectType type) {
            PENDING.put(new FuseKey(level.getDimensionKey(), pos.toImmutable()), new PendingEffect(pos.toImmutable(), type, DEFAULT_FUSE));
        }

        public static void tick(ServerWorld level) {
            if (PENDING.isEmpty()) return;
            RegistryKey<World> dimension = level.getDimensionKey();
            java.util.Iterator<java.util.Map.Entry<FuseKey, PendingEffect>> iterator = PENDING.entrySet().iterator();
            while (iterator.hasNext()) {
                java.util.Map.Entry<FuseKey, PendingEffect> entry = iterator.next();
                if (!entry.getKey().dimension.equals(dimension)) continue;
                PendingEffect pending = entry.getValue();
                int left = pending.fuse() - 1;
                if (left > 0) {
                    entry.setValue(new PendingEffect(pending.pos(), pending.type(), left));
                    continue;
                }
                iterator.remove();
                BlockPos pos = pending.pos();
                level.createExplosion(null, pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D,
                        2.0F, net.minecraft.world.Explosion.Mode.NONE);
                // 原版三种炸弹：爆炸后给 5 格内玩家施加蓝屏/崩溃/无响应效果；持有氪金萝莉的玩家无效。
                int effect = pending.type() == EffectType.BLUE_SCREEN ? 0
                        : pending.type() == EffectType.EXIT ? 1 : 2;
                int ticks = pending.type() == EffectType.BLUE_SCREEN ? 160 : 120;
                for (ServerPlayerEntity player : level.getEntitiesWithinAABB(ServerPlayerEntity.class,
                        new AxisAlignedBB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1.0D, pos.getY() + 1.0D, pos.getZ() + 1.0D).grow(5.0D))) {
                    if (player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) > 25.0D) continue;
                    if (Protection.isUltimateHolder(player)) continue;
                    ModNetwork.sendClientEffect(player, effect, ticks);
                }
            }
        }

        private FuseEvents() {}
    }

    private SafeEffectTntBlock() { this(EffectType.BLUE_SCREEN, AbstractBlock.Properties.create(net.minecraft.block.material.Material.TNT)); }
}
