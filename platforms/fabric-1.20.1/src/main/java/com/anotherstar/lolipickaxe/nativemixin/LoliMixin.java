package com.anotherstar.lolipickaxe.nativemixin;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 标记一个类为本模组自研 NativeMixin。 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface LoliMixin {
    String[] targets();
    int priority() default 0;
}
