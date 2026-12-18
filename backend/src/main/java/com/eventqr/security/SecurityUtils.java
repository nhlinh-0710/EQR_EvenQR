package com.eventqr.security;

import com.eventqr.exception.ForbiddenOperationException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.Optional;

public final class SecurityUtils {

    private SecurityUtils() {
    }

    public static Optional<AuthenticatedUser> getCurrentUser() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof AuthenticatedUser user) {
            return Optional.of(user);
        }
        return Optional.empty();
    }

    /**
     * Resolves target userId safely:
     * - If JWT principal is present and not admin, enforces matching userId (or fills it if omitted).
     * - Otherwise falls back to explicitly supplied userId.
     */
    public static Long resolveUserId(Long requestedUserId) {
        Optional<AuthenticatedUser> current = getCurrentUser();
        if (current.isPresent()) {
            AuthenticatedUser authUser = current.get();
            if (requestedUserId == null) {
                return authUser.userId();
            }
            if (!authUser.isAdmin() && !authUser.userId().equals(requestedUserId)) {
                throw new ForbiddenOperationException("Bạn không có quyền thực hiện thao tác thay cho tài khoản khác");
            }
            return requestedUserId;
        }
        return requestedUserId;
    }

    /**
     * Resolves organizerId safely:
     * - If JWT principal is present, verifies organizer/admin role and enforces ownership.
     */
    public static Long resolveOrganizerId(Long... candidates) {
        Long fallback = null;
        if (candidates != null) {
            for (Long candidate : candidates) {
                if (candidate != null) {
                    fallback = candidate;
                    break;
                }
            }
        }

        Optional<AuthenticatedUser> current = getCurrentUser();
        if (current.isPresent()) {
            AuthenticatedUser authUser = current.get();
            if (!authUser.isOrganizer()) {
                throw new ForbiddenOperationException("Chỉ tài khoản Ban tổ chức mới có quyền thực hiện thao tác này");
            }
            if (fallback == null) {
                return authUser.userId();
            }
            if (!authUser.isAdmin() && !authUser.userId().equals(fallback)) {
                throw new ForbiddenOperationException("Bạn không có quyền thao tác dưới danh nghĩa Ban tổ chức khác");
            }
            return fallback;
        }
        return fallback;
    }
}
