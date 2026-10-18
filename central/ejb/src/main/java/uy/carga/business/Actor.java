package uy.carga.business;

import java.util.Objects;
import uy.carga.domain.RolUsuario;

/**
 * Quién llama a fiscalización. Lo arma la capa web a partir de la sesión;
 * el servicio lo recibe por parámetro y no lee la sesión HTTP.
 */
public final class Actor {

    public static final String ATRIBUTO = "uy.carga.actor";

    private final String usuarioId;
    private final RolUsuario rol;
    private final Long empresaId;

    public Actor(String usuarioId, RolUsuario rol, Long empresaId) {
        if (usuarioId == null || usuarioId.isBlank()) {
            throw new IllegalArgumentException("El usuario es obligatorio.");
        }
        this.usuarioId = usuarioId;
        this.rol = rol;
        this.empresaId = empresaId;
    }

    public String getUsuarioId() {
        return usuarioId;
    }

    public RolUsuario getRol() {
        return rol;
    }

    public Long getEmpresaId() {
        return empresaId;
    }

    @Override
    public boolean equals(Object otro) {
        if (this == otro) {
            return true;
        }
        if (!(otro instanceof Actor actor)) {
            return false;
        }
        return usuarioId.equals(actor.usuarioId) && rol == actor.rol && Objects.equals(empresaId, actor.empresaId);
    }

    @Override
    public int hashCode() {
        return Objects.hash(usuarioId, rol, empresaId);
    }
}
