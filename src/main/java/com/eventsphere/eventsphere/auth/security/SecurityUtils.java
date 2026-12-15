package com.eventsphere.eventsphere.auth.security;

import com.eventsphere.eventsphere.common.exception.UnauthorizedException;
import com.eventsphere.eventsphere.user.entity.UserRole;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;
import java.util.UUID;

/**
 * Convenience accessor for retrieving the authenticated {@link UserPrincipal} from {@link SecurityContextHolder}.
 */
public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Optional<UserPrincipal> findCurrentPrincipal() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null || !authentication.isAuthenticated()) {
            return Optional.empty();
        }
        Object principal = authentication.getPrincipal();
        if (principal instanceof UserPrincipal userPrincipal) {
            return Optional.of(userPrincipal);
        }
        return Optional.empty();
    }

    public static UserPrincipal currentPrincipal() {
        return findCurrentPrincipal()
                .orElseThrow(() -> new UnauthorizedException("Authentication required"));
    }

    public static UUID currentUserId() {
        return currentPrincipal().getId();
    }

    public static boolean hasRole(UserRole role) {
        return findCurrentPrincipal()
                .map(p -> p.getRole() == role)
                .orElse(false);
    }
}
