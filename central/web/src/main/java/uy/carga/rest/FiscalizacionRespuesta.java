package uy.carga.rest;

import jakarta.ws.rs.core.MediaType;
import jakarta.ws.rs.core.Response;
import uy.carga.domain.CodigoFiscalizacion;
import uy.carga.domain.FiscalizacionException;

/**
 * Mismo criterio que {@code GuiaRestResource}: el recurso arma el {@link Response}.
 * El cuerpo de fiscalización lleva {@code codigo} y {@code mensaje}.
 */
final class FiscalizacionRespuesta {

    private FiscalizacionRespuesta() {
    }

    static Response error(FiscalizacionException error) {
        return Response.status(estado(error.getCodigo()))
                .type(MediaType.APPLICATION_JSON)
                .entity(new ErrorFiscalizacion(error.getCodigo(), error.getMessage()))
                .build();
    }

    static Response.Status estado(CodigoFiscalizacion codigo) {
        return switch (codigo) {
            case NO_AUTENTICADO -> Response.Status.UNAUTHORIZED;
            case NO_AUTORIZADO -> Response.Status.FORBIDDEN;
            case CASO_NO_ENCONTRADO -> Response.Status.NOT_FOUND;
            case DATO_INVALIDO -> Response.Status.BAD_REQUEST;
            case PLAZO_VENCIDO, ESTADO_INVALIDO, PLAZO_VIGENTE, CONFLICTO_VERSION -> Response.Status.CONFLICT;
        };
    }
}
