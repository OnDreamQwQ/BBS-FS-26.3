package mchorse.bbs_mod.api;
import net.minecraft.world.level.pathfinder.Target;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import net.minecraft.world.level.pathfinder.Target;

/**
 * Marks a part of the API that is still settling and may change without
 * {@link BBSApi#VERSION} being bumped for it.
 */
@Documented
@Retention(RetentionPolicy.CLASS)
@java.lang.annotation.Target({ElementType.TYPE, ElementType.METHOD, ElementType.FIELD, ElementType.CONSTRUCTOR})
public @interface Experimental
{}
