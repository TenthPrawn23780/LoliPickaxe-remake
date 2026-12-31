package com.anotherstar.lolipickaxe.compat;

import com.anotherstar.lolipickaxe.LoliPickaxe;

/**
 * ProjectE（等价交换）联动。
 *
 * <p>ProjectE 1.20.1 只有 Forge 版，Fabric 端没有可对接的 API。这里的行为与
 * 「Forge 未安装 ProjectE」完全一致：不注册任何 EMC，萝莉与升级材料不会进入转化桌。
 * 如果以后出现 Fabric 版 ProjectE，只需在本类里补上对应的反射/API 调用。</p>
 */
public final class ProjectEIntegration {

    private ProjectEIntegration() {}

    public static void init() {
        if (com.anotherstar.lolipickaxe.api.PlatformHolder.get().isModLoaded("projecte")) {
            LoliPickaxe.LOGGER.warn(
                    "[LoliPickaxe] 检测到 ProjectE，但 Fabric 端没有 ProjectE API；跳过 EMC 联动（萝莉不会进入转化桌）");
        } else {
            LoliPickaxe.LOGGER.debug("[LoliPickaxe] ProjectE 未安装，跳过 EMC 联动");
        }
    }
}
