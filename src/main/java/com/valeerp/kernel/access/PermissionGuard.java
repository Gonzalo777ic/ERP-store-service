package com.valeerp.kernel.access;

import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.util.Optional;
import java.util.Set;

/** Consulta los permisos del actor en curso. */
@Component
public class PermissionGuard {

    private final AccessDirectory directory;

    public PermissionGuard(AccessDirectory directory) {
        this.directory = directory;
    }

    public Set<String> current() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            throw new AuthenticationCredentialsNotFoundException("Se requiere autenticación");
        }
        return directory.permissionsOf(authentication);
    }

    public Optional<Long> currentUserId() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()
                || authentication instanceof AnonymousAuthenticationToken) {
            return Optional.empty();
        }
        return directory.userIdOf(authentication);
    }

    public void require(WritePermission permission) {
        if (!current().contains(permission.code())) {
            throw new AccessDeniedException("Permiso requerido: " + permission.code());
        }
    }
}
