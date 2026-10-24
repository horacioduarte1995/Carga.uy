package uy.carga.rest;

import uy.carga.business.Actor;
import uy.carga.domain.UserRole;
import uy.carga.mock.SessionUser;

/**
 * Arma el actor solo con lo que hay en la sesión. No lee body, query ni headers.
 */
public final class InspectionIdentity {

    private InspectionIdentity() {
    }

    static boolean applies(String path) {
        if (path == null || path.isBlank()) {
            return false;
        }
        String normalizado = path.startsWith("/") ? path.substring(1) : path;
        return "inspection".equals(normalizado) || normalizado.startsWith("inspection/");
    }

    public static Actor from(SessionUser usuario) {
        if (usuario == null || usuario.getUid() == null || usuario.getUid().isBlank()) {
            return null;
        }
        UserRole role = null;
        if (usuario.getRole() != null) {
            try {
                role = UserRole.valueOf(usuario.getRole());
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        return new Actor(usuario.getUid(), role, usuario.getCompanyId());
    }
}
