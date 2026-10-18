package uy.carga.business;

import uy.carga.domain.FiscalizacionException;

/**
 * De dónde sale el {@link Actor} de este request.
 * La implementación está en la capa web (hoy, la sesión HTTP).
 * El EJB no la usa para leer la sesión: el recurso le pasa el {@link Actor} por parámetro.
 * Para pasar a Elytron se reemplaza la implementación, sin tocar el servicio.
 */
public interface IdentidadActual {

    Actor actual() throws FiscalizacionException;
}
