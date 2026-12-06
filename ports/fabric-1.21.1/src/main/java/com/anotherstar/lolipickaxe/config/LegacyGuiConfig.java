package com.anotherstar.lolipickaxe.config;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 配置界面生成器：反射扫描 {@link LoliConfig} 上的注解。 */
public final class LegacyGuiConfig {

    @Retention(RetentionPolicy.RUNTIME)
    @Target(ElementType.FIELD)
    public @interface Option {
        String name();
        Type type() default Type.INT;
        String category() default "general";
    }

    public enum Type { INT, DOUBLE, BOOLEAN, STRING }

    private LegacyGuiConfig() {}
}
