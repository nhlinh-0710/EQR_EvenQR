package com.eventqr.security;

public record AuthenticatedUser(
        Long userId,
        String email,
        String role,
        String name
) {
    public boolean isAdmin() {
        return "admin".equalsIgnoreCase(role);
    }

    public boolean isOrganizer() {
        return "organizer".equalsIgnoreCase(role) || isAdmin();
    }
}
