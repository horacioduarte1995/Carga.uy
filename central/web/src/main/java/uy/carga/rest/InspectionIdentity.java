package uy.carga.rest;

import uy.carga.business.Actor;
import uy.carga.domain.RolUsuario;
import uy.carga.mock.UsuarioSesion;

/**
 * Arma el actor solo con lo que hay en la sesión. No lee body, query ni headers.
 */
final class InspectionIdentity {

    private InspectionIdentity() {
    }

    static boolean applies(String path) {
        if (path == null || path.isBlank()) {
            return false;
        }
        String normalizado = path.startsWith("/") ? path.substring(1) : path;
        return "inspection".equals(normalizado) || normalizado.startsWith("inspection/");
    }

    static Actor from(UsuarioSesion usuario) {
        if (usuario == null || usuario.getUid() == null || usuario.getUid().isBlank()) {
            return null;
        }
        RolUsuario role = null;
        if (usuario.getRol() != null) {
            try {
                role = RolUsuario.valueOf(usuario.getRol());
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        return new Actor(usuario.getUid(), role, usuario.getEmpresaId());
    }
}
