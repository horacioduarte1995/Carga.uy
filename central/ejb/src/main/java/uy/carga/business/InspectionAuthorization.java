package uy.carga.business;

import uy.carga.domain.InspectionException;
import uy.carga.domain.RolUsuario;

/**
 * Rol y empresa, antes de leer o cambiar un caso.
 * Ciudadano de otra empresa: 403. El caso inexistente lo resuelve quien ya lo buscó, con 404.
 */
public final class InspectionAuthorization {

    private InspectionAuthorization() {
    }

    public static void citizen(Actor actor) throws InspectionException {
        requireRole(actor, RolUsuario.CIUDADANO);
    }

    public static void official(Actor actor) throws InspectionException {
        requireRole(actor, RolUsuario.FUNCIONARIO);
    }

    public static void sameCompany(Actor actor, Long companyId) throws InspectionException {
        if (actor.getCompanyId() == null || !actor.getCompanyId().equals(companyId)) {
            throw InspectionException.unauthorized();
        }
    }

    private static void requireRole(Actor actor, RolUsuario role) throws InspectionException {
        if (actor == null) {
            throw InspectionException.unauthenticated();
        }
        if (actor.getRole() != role) {
            throw InspectionException.unauthorized();
        }
    }
}
