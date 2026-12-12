package com.anotherstar.lolipickaxe.block;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

import java.util.ArrayList;
import java.util.List;

/** 萝莉祭坛：33×33 ASCII 图腾匹配后召唤萝莉。 */
public class LoliAltarBlock extends Block {

    /** 33 行 × 33 列：'#' = 黑曜石边框，'L' = 祭坛中心，' ' = 任意。 */
    public static final List<String> PATTERN = buildPattern();

    public LoliAltarBlock(Properties props) { super(props); }

    private static List<String> buildPattern() {
        List<String> rows = new ArrayList<>();
        for (int z = 0; z < 33; z++) {
            StringBuilder sb = new StringBuilder();
            for (int x = 0; x < 33; x++) {
                boolean border = x == 0 || z == 0 || x == 32 || z == 32;
                sb.append(border ? '#' : (x == 16 && z == 16 ? 'L' : ' '));
            }
            rows.add(sb.toString());
        }
        return List.copyOf(rows);
    }

    public static boolean matches(Level level, BlockPos center) {
        BlockPos origin = center.offset(-16, -1, -16);
        for (int z = 0; z < 33; z++) {
            char[] row = PATTERN.get(z).toCharArray();
            for (int x = 0; x < 33; x++) {
                char c = row[x];
                if (c == ' ') continue;
                BlockPos p = origin.offset(x, 0, z);
                BlockState s = level.getBlockState(p);
                if (c == '#' && !s.is(net.minecraft.tags.BlockTags.BEACON_BASE_BLOCKS) && !s.is(net.minecraft.world.level.block.Blocks.OBSIDIAN)) {
                    return false;
                }
            }
        }
        return true;
    }

    // Forge 1.21.1：Block.use 拆成 useItemOn / useWithoutItem。
    @Override
    public net.minecraft.world.ItemInteractionResult useItemOn(net.minecraft.world.item.ItemStack stack, BlockState state,
            Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        return BlockUseCompat.toItemResult(summonLegacy(state, level, pos, player, hand));
    }

    @Override
    public InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        return summonLegacy(state, level, pos, player, InteractionHand.MAIN_HAND);
    }

    private InteractionResult summonLegacy(BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand) {
        if (level.isClientSide()) return InteractionResult.SUCCESS;
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof SmallLoliPickaxeItem)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.lolipickaxe.altar.need_loli"), true);
            return InteractionResult.CONSUME;
        }
        // 祭坛召唤默认关闭，仅可通过修改配置文件（不是 UI 配置）开启。
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.altarSummonEnabled) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.lolipickaxe.altar.disabled"), true);
            return InteractionResult.CONSUME;
        }
        if (!matches(level, pos)) {
            player.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.lolipickaxe.altar.no_pattern"), true);
            return InteractionResult.CONSUME;
        }
        if (level instanceof ServerLevel server) {
            var loliType = com.anotherstar.lolipickaxe.api.LoliRegistryHolder.entityOrNull();
            if (loliType == null) return InteractionResult.CONSUME;
            @SuppressWarnings("unchecked")
            net.minecraft.world.entity.EntityType<LoliEntity> type =
                    (net.minecraft.world.entity.EntityType<LoliEntity>) loliType;
            LoliEntity loli = type.create(server);
            if (loli != null) {
                loli.moveTo(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 0.0F, 0.0F);
                loli.finalizeSpawn(server, server.getCurrentDifficultyAt(pos), MobSpawnType.EVENT, null);
                server.addFreshEntity(loli);
            }
            level.playSound(null, pos, ModSounds.LOLICRAFT.get(), net.minecraft.sounds.SoundSource.BLOCKS, 1.0F, 1.0F);
        }
        return InteractionResult.CONSUME;
    }
}
