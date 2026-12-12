package com.anotherstar.lolipickaxe.bridge;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.Level;

/** 实体加入世界。 */
public class EntityJoinLevelEvent extends Event {

    private final Entity entity;
    private final Level level;

    public EntityJoinLevelEvent(Entity entity, Level level) {
        this.entity = entity;
        this.level = level;
    }

    public Entity getEntity() { return entity; }
    public Level getLevel() { return level; }
}
