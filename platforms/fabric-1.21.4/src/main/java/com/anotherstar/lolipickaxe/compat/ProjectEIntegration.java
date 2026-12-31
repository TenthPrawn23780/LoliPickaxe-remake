package com.anotherstar.lolipickaxe.compat;

import com.anotherstar.lolipickaxe.LoliPickaxe;

/**
 * ProjectE 联动的 Fabric 占位实现。
 *
 * <p>ProjectE 目前只有 Forge 版；Fabric 端没有可对接的 API，因此这里保持与「Forge 未安装
 * ProjectE」完全一致的行为：不注册任何 EMC，萝莉与升级材料不会进入转化桌。</p>
 */
public final class ProjectEIntegration {

    private ProjectEIntegration() {}

    public static void init() {
        LoliPickaxe.LOGGER.debug("[LoliPickaxe] ProjectE 未安装（Fabric），跳过 EMC 联动");
    }

    public static void purge() { }

    public static void register() { }
}
