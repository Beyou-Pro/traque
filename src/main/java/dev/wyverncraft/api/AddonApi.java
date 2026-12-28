package dev.wyverncraft.api;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * What another mod may use: everything in this package, and the types of other packages that carry this mark. The rest may change in any
 * version. What is marked only changes with a word in the list of changes of docs/guide/15-addons.md.
 */
@Documented
@Retention(RetentionPolicy.RUNTIME)
@Target(ElementType.TYPE)
public @interface AddonApi {}
