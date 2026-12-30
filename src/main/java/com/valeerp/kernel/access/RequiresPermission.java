package com.valeerp.kernel.access;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/** Declara el permiso ACL efectivo que exige un endpoint. */
@Target(ElementType.METHOD)
@Retention(RetentionPolicy.RUNTIME)
public @interface RequiresPermission {
    WritePermission value();

    /** Alternativas aceptadas; el caso de uso exige la que corresponde al recurso. */
    WritePermission[] anyOf() default {};
}
