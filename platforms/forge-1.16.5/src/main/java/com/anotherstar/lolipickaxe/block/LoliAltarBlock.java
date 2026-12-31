package com.anotherstar.lolipickaxe.block;

import com.anotherstar.lolipickaxe.entity.LoliEntity;
import com.anotherstar.lolipickaxe.item.SmallLoliPickaxeItem;
import com.anotherstar.lolipickaxe.registry.ModEntities;
import com.anotherstar.lolipickaxe.sound.ModSounds;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.server.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.ActionResultType;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.util.math.BlockRayTraceResult;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.text.TranslationTextComponent;
import net.minecraft.entity.EntityType;

/** 萝莉祭坛：33×33 ASCII 图腾匹配后召唤萝莉。 */
public class LoliAltarBlock extends Block {

    /** 33 行 × 33 列：'#' = 黑曜石边框，'L' = 祭坛中心，' ' = 任意。 */
    public static final List<String> PATTERN = buildPattern();

    public LoliAltarBlock(AbstractBlock.Properties props) { super(props); }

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
        return new java.util.ArrayList<>(rows);
    }

    public static boolean matches(World level, BlockPos center) {
        BlockPos origin = center.add(-16, -1, -16);
        for (int z = 0; z < 33; z++) {
            char[] row = PATTERN.get(z).toCharArray();
            for (int x = 0; x < 33; x++) {
                char c = row[x];
                if (c == ' ') continue;
                BlockPos p = origin.add(x, 0, z);
                BlockState s = level.getBlockState(p);
                if (c == '#' && !s.isIn(net.minecraft.tags.BlockTags.BEACON_BASE_BLOCKS) && s.getBlock() != net.minecraft.block.Blocks.OBSIDIAN) {
                    return false;
                }
            }
        }
        return true;
    }

    @Override
    public ActionResultType onBlockActivated(BlockState state, World level, BlockPos pos, PlayerEntity player, Hand hand, BlockRayTraceResult hit) {
        if (level.isRemote) return ActionResultType.SUCCESS;
        ItemStack held = player.getHeldItem(hand);
        if (!(held.getItem() instanceof SmallLoliPickaxeItem)) {
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.altar.need_loli"), true);
            return ActionResultType.CONSUME;
        }
        // 祭坛召唤默认关闭，仅可通过修改配置文件（不是 UI 配置）开启。
        if (!com.anotherstar.lolipickaxe.config.LoliConfig.altarSummonEnabled) {
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.altar.disabled"), true);
            return ActionResultType.CONSUME;
        }
        if (!matches(level, pos)) {
            player.sendStatusMessage(new TranslationTextComponent("message.lolipickaxe.altar.no_pattern"), true);
            return ActionResultType.CONSUME;
        }
        if (level instanceof ServerWorld) { ServerWorld server = (ServerWorld) level;
            EntityType<?> loliType = com.anotherstar.lolipickaxe.api.LoliRegistryHolder.entityOrNull();
            if (loliType == null) return ActionResultType.CONSUME;
            @SuppressWarnings("unchecked")
            net.minecraft.entity.EntityType<LoliEntity> type =
                    (net.minecraft.entity.EntityType<LoliEntity>) loliType;
            LoliEntity loli = type.create(server);
            if (loli != null) {
                loli.setLocationAndAngles(pos.getX() + 0.5D, pos.getY() + 1.0D, pos.getZ() + 0.5D, 0.0F, 0.0F);
                loli.onInitialSpawn(server, server.getDifficultyForLocation(pos), SpawnReason.EVENT, null, null);
                server.addEntity(loli);
            }
            level.playSound(null, pos, ModSounds.LOLICRAFT.get(), net.minecraft.util.SoundCategory.BLOCKS, 1.0F, 1.0F);
        }
        return ActionResultType.CONSUME;
    }
}
