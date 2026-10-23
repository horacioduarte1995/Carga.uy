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
            case NO_AUTENTICADO -> Response.Status.UNAUTHORIZED;
            case NO_AUTORIZADO -> Response.Status.FORBIDDEN;
            case CASO_NO_ENCONTRADO -> Response.Status.NOT_FOUND;
            case DATO_INVALIDO -> Response.Status.BAD_REQUEST;
            case PLAZO_VENCIDO, ESTADO_INVALIDO, PLAZO_VIGENTE, CONFLICTO_VERSION -> Response.Status.CONFLICT;
        };
    }
}
