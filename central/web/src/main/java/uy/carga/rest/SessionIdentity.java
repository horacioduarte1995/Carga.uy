package uy.carga.rest;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import uy.carga.business.Actor;
import uy.carga.business.CurrentIdentity;
import uy.carga.domain.InspectionException;

/**
 * Implementación actual de {@link CurrentIdentity}: el actor que dejó el filtro en este request.
 */
@RequestScoped
public class SessionIdentity implements CurrentIdentity {

    @Inject
    private HttpServletRequest request;

    @Override
    public Actor current() throws InspectionException {
        Object valor = request.getAttribute(Actor.ATTRIBUTE);
        if (!(valor instanceof Actor actor)) {
            throw InspectionException.unauthenticated();
        }
        return actor;
    }
}
