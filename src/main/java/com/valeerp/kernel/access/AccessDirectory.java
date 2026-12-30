package com.valeerp.kernel.access;

import org.springframework.security.core.Authentication;

import java.util.Optional;
import java.util.Set;

/** Fuente de permisos y pertenencias del actor autenticado. */
public interface AccessDirectory {

    Set<String> permissionsOf(Authentication authentication);

    UserAccess companiesOf(Authentication authentication);

    /** Id del usuario en identidad, si se conoce. */
    default Optional<Long> userIdOf(Authentication authentication) {
        return Optional.empty();
    }
}
