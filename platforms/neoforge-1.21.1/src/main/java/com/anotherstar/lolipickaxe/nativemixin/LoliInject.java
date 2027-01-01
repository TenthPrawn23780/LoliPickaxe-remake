package com.anotherstar.lolipickaxe.nativemixin;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** 在目标方法的 HEAD / RETURN 处注入。 */
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.METHOD)
public @interface LoliInject {
    String[] methods();
    String desc() default "";
    String at() default "HEAD";
}
