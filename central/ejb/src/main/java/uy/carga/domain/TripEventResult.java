package uy.carga.domain;

/**
 * Resultado de sincronizar un evento (contrato del móvil). CONFLICT queda para
 * cuando se compare la versión del viaje.
 */
public enum TripEventResult {
    APPLIED,
    DUPLICATE,
    CONFLICT,
    REJECTED
}
