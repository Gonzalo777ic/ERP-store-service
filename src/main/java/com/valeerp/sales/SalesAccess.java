package com.valeerp.sales;

import com.valeerp.kernel.DomainException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Set;
import java.util.stream.Collectors;

/** Roles del usuario autenticado para las reglas de autorización de Ventas. */
public final class SalesAccess {

    private SalesAccess() {
    }

    public static Set<String> currentRoles() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return Set.of();
        }
        return authentication.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());
    }

    public static boolean isAdmin() {
        return currentRoles().contains(SalesPolicy.ADMIN_ROLE);
    }

    public static void requireAdmin() {
        if (!isAdmin()) {
            throw new DomainException("Esta operación requiere un administrador");
        }
    }
}
