package uy.carga.business;

import uy.carga.domain.FiscalizacionException;
import uy.carga.domain.RolUsuario;

/**
 * Rol y empresa, antes de leer o cambiar un caso.
 * Ciudadano de otra empresa: 403. El caso inexistente lo resuelve quien ya lo buscó, con 404.
 */
public final class AutorizacionFiscalizacion {

    private AutorizacionFiscalizacion() {
    }

    public static void ciudadano(Actor actor) throws FiscalizacionException {
        exigirRol(actor, RolUsuario.CIUDADANO);
    }

    public static void funcionario(Actor actor) throws FiscalizacionException {
        exigirRol(actor, RolUsuario.FUNCIONARIO);
    }

    public static void empresaDelCaso(Actor actor, Long empresaId) throws FiscalizacionException {
        if (actor.getEmpresaId() == null || !actor.getEmpresaId().equals(empresaId)) {
            throw FiscalizacionException.noAutorizado();
        }
    }

    private static void exigirRol(Actor actor, RolUsuario rol) throws FiscalizacionException {
        if (actor == null) {
            throw FiscalizacionException.noAutenticado();
        }
        if (actor.getRol() != rol) {
            throw FiscalizacionException.noAutorizado();
        }
    }
}
