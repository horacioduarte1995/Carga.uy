package uy.carga.rest;

import uy.carga.business.Actor;
import uy.carga.domain.RolUsuario;
import uy.carga.mock.UsuarioSesion;

/**
 * Arma el actor solo con lo que hay en la sesión. No lee body, query ni headers.
 */
final class FiscalizacionIdentidad {

    private FiscalizacionIdentidad() {
    }

    static boolean aplica(String path) {
        if (path == null || path.isBlank()) {
            return false;
        }
        String normalizado = path.startsWith("/") ? path.substring(1) : path;
        return "fiscalizacion".equals(normalizado) || normalizado.startsWith("fiscalizacion/");
    }

    static Actor desde(UsuarioSesion usuario) {
        if (usuario == null || usuario.getUid() == null || usuario.getUid().isBlank()) {
            return null;
        }
        RolUsuario rol = null;
        if (usuario.getRol() != null) {
            try {
                rol = RolUsuario.valueOf(usuario.getRol());
            } catch (IllegalArgumentException ex) {
                return null;
            }
        }
        return new Actor(usuario.getUid(), rol, usuario.getEmpresaId());
    }
}
