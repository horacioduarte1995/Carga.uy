package uy.carga.business.dto;

import uy.carga.domain.UserRole;

/**
 * Usuario de backoffice para pantallas y listados. No lleva passwordHash:
 * el hash no sale del servicio.
 */
public final class BackofficeUserView {

    private final Long id;
    private final String username;
    private final String fullName;
    private final UserRole role;
    private final boolean active;

    public BackofficeUserView(Long id, String username, String fullName, UserRole role, boolean active) {
        this.id = id;
        this.username = username;
        this.fullName = fullName;
        this.role = role;
        this.active = active;
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getFullName() {
        return fullName;
    }

    public UserRole getRole() {
        return role;
    }

    public boolean isActive() {
        return active;
    }
}
