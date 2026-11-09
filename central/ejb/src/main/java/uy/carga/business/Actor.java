package uy.carga.business;

import java.io.Serializable;
import java.util.Objects;
import uy.carga.domain.UserRole;

/**
 * Quién llama a fiscalización. Lo arma la capa web a partir de la sesión;
 * el servicio lo recibe por parámetro y no lee la sesión HTTP.
 */
public final class Actor implements Serializable {

    private static final long serialVersionUID = 1L;

    public static final String ATTRIBUTE = "uy.carga.actor";

    private final String userId;
    private final UserRole role;
    private final Long companyId;

    public Actor(String userId, UserRole role, Long companyId) {
        if (userId == null || userId.isBlank()) {
            throw new IllegalArgumentException("El usuario es obligatorio.");
        }
        this.userId = userId;
        this.role = role;
        this.companyId = companyId;
    }

    public String getUserId() {
        return userId;
    }

    public UserRole getRole() {
        return role;
    }

    public Long getCompanyId() {
        return companyId;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (!(otro instanceof Actor actor)) {
            return false;
        }
        return userId.equals(actor.userId) && role == actor.role && Objects.equals(companyId, actor.companyId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(userId, role, companyId);
    }
}
