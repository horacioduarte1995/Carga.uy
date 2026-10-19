package uy.carga.domain;

/**
 * Códigos de error de CUC-03. El nombre del enum es el {@code codigo} del cuerpo HTTP.
 */
public enum InspectionErrorCode {
    UNAUTHENTICATED,
    UNAUTHORIZED,
    CASE_NOT_FOUND,
    INVALID_DATA,
    DEADLINE_EXPIRED,
    INVALID_STATUS,
    DEADLINE_STILL_OPEN,
    VERSION_CONFLICT
}
