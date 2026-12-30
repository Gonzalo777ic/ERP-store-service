package com.valeerp.collaboration;

import com.valeerp.kernel.access.WritePermission;
import com.valeerp.kernel.error.ApiProblemException;

import java.util.Locale;

/** Documentos que admiten comentarios y adjuntos, con sus permisos. */
public enum CollaborationTarget {
    SALE(WritePermission.SALES_COLLABORATION_READ, WritePermission.SALES_COLLABORATION_CREATE,
            WritePermission.SALES_COLLABORATION_UNLINK),
    SALE_ORDER(WritePermission.SALES_COLLABORATION_READ, WritePermission.SALES_COLLABORATION_CREATE,
            WritePermission.SALES_COLLABORATION_UNLINK),
    INVOICE(WritePermission.ACCOUNTING_COLLABORATION_READ, WritePermission.ACCOUNTING_COLLABORATION_CREATE,
            WritePermission.ACCOUNTING_COLLABORATION_UNLINK);

    private final WritePermission read;
    private final WritePermission create;
    private final WritePermission unlink;

    CollaborationTarget(WritePermission read, WritePermission create, WritePermission unlink) {
        this.read = read;
        this.create = create;
        this.unlink = unlink;
    }

    public static CollaborationTarget require(String raw) {
        try {
            return valueOf(raw == null ? "" : raw.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException ex) {
            throw ApiProblemException.invalid("Tipo de entidad no soportado: " + raw);
        }
    }

    public WritePermission read() {
        return read;
    }

    public WritePermission create() {
        return create;
    }

    public WritePermission unlink() {
        return unlink;
    }
}
