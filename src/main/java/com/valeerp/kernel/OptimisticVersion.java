package com.valeerp.kernel;

/** Columna de versión optimista; el valor por defecto cubre las filas existentes. */
public final class OptimisticVersion {

    public static final String COLUMN = "version";
    public static final String DEFINITION = "bigint not null default 0";

    private OptimisticVersion() {
    }
}
