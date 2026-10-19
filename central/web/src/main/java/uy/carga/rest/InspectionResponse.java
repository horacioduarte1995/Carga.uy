package uy.carga.rest;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;

/**
 * Mismo criterio que {@code GuiaRestResource}: el recurso arma el {@link Response}.
 * El cuerpo de fiscalización lleva {@code codigo} y {@code mensaje}.
 */
final class InspectionResponse {

    private InspectionResponse() {
    }

    static Response error(InspectionException error) {
        return Response.status(status(error.getCode()))
                .type(MediaType.APPLICATION_JSON)
                .entity(new InspectionError(error.getCode(), error.getMessage()))
                .build();
    }

    static Response.Status status(InspectionErrorCode code) {
        return switch (code) {
            case UNAUTHENTICATED -> Response.Status.UNAUTHORIZED;
            case UNAUTHORIZED -> Response.Status.FORBIDDEN;
            case CASE_NOT_FOUND -> Response.Status.NOT_FOUND;
            case INVALID_DATA -> Response.Status.BAD_REQUEST;
            case DEADLINE_EXPIRED, INVALID_STATUS, DEADLINE_STILL_OPEN, VERSION_CONFLICT -> Response.Status.CONFLICT;
        };
    }
}
