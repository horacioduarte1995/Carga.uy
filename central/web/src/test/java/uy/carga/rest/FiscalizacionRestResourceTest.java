package uy.carga.rest;

import org.junit.jupiter.api.Test;
import uy.carga.domain.CodigoFiscalizacion;
import uy.carga.domain.DecisionResolucion;
import uy.carga.domain.FiscalizacionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class FiscalizacionRestResourceTest {

    @Test
    void cadaCodigoSaleConSuHttp() {
        assertEquals(401, FiscalizacionRespuesta.estado(CodigoFiscalizacion.NO_AUTENTICADO).getStatusCode());
        assertEquals(403, FiscalizacionRespuesta.estado(CodigoFiscalizacion.NO_AUTORIZADO).getStatusCode());
        assertEquals(404, FiscalizacionRespuesta.estado(CodigoFiscalizacion.CASO_NO_ENCONTRADO).getStatusCode());
        assertEquals(400, FiscalizacionRespuesta.estado(CodigoFiscalizacion.DATO_INVALIDO).getStatusCode());
        assertEquals(409, FiscalizacionRespuesta.estado(CodigoFiscalizacion.PLAZO_VENCIDO).getStatusCode());
        assertEquals(409, FiscalizacionRespuesta.estado(CodigoFiscalizacion.ESTADO_INVALIDO).getStatusCode());
        assertEquals(409, FiscalizacionRespuesta.estado(CodigoFiscalizacion.PLAZO_VIGENTE).getStatusCode());
        assertEquals(409, FiscalizacionRespuesta.estado(CodigoFiscalizacion.CONFLICTO_VERSION).getStatusCode());
    }

    @Test
    void laDecisionSoloAceptaConfirmarODesestimar() throws FiscalizacionException {
        assertEquals(DecisionResolucion.CONFIRMAR, FiscalizacionRestResource.decision(" CONFIRMAR "));
        assertEquals(DecisionResolucion.DESESTIMAR, FiscalizacionRestResource.decision("DESESTIMAR"));
        assertEquals(CodigoFiscalizacion.DATO_INVALIDO, codigo(() -> FiscalizacionRestResource.decision(null)));
        assertEquals(CodigoFiscalizacion.DATO_INVALIDO, codigo(() -> FiscalizacionRestResource.decision(" ")));
        assertEquals(CodigoFiscalizacion.DATO_INVALIDO, codigo(() -> FiscalizacionRestResource.decision("ARCHIVAR")));
    }

    private static CodigoFiscalizacion codigo(Accion accion) {
        return assertThrows(FiscalizacionException.class, accion::ejecutar).getCodigo();
    }

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws FiscalizacionException;
    }
}
