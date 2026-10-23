package uy.carga.domain;

/**
 * Tipos del contrato del móvil (CUC-01). El id de cada evento lo crea el teléfono;
 * este enum es solo el tipo.
 */
public enum TripEventType {
    TRIP_STARTED,
    PARTIAL_LOAD,
    PARTIAL_UNLOAD,
    INCIDENT,
    TRIP_FINISHED
}
