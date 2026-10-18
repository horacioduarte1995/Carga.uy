package uy.carga.rest;

import jakarta.enterprise.context.RequestScoped;
import jakarta.inject.Inject;
import jakarta.servlet.http.HttpServletRequest;
import uy.carga.business.Actor;
import uy.carga.business.IdentidadActual;
import uy.carga.domain.FiscalizacionException;

/**
 * Implementación actual de {@link IdentidadActual}: el actor que dejó el filtro en este request.
 */
@RequestScoped
public class IdentidadSesion implements IdentidadActual {

    @Inject
    private HttpServletRequest request;

    @Override
    public Actor actual() throws FiscalizacionException {
        Object valor = request.getAttribute(Actor.ATRIBUTO);
        if (!(valor instanceof Actor actor)) {
            throw FiscalizacionException.noAutenticado();
        }
        return actor;
    }
}
