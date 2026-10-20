package uy.carga.rest;

import org.junit.jupiter.api.Test;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.InspectionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InspectionRestResourceTest {

    @Test
    void cadaCodigoSaleConSuHttp() {
        assertEquals(401, InspectionResponse.status(InspectionErrorCode.NO_AUTENTICADO).getStatusCode());
        assertEquals(403, InspectionResponse.status(InspectionErrorCode.NO_AUTORIZADO).getStatusCode());
        assertEquals(404, InspectionResponse.status(InspectionErrorCode.CASO_NO_ENCONTRADO).getStatusCode());
        assertEquals(400, InspectionResponse.status(InspectionErrorCode.DATO_INVALIDO).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.PLAZO_VENCIDO).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.ESTADO_INVALIDO).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.PLAZO_VIGENTE).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.CONFLICTO_VERSION).getStatusCode());
    }

    @Test
    void laDecisionSoloAceptaConfirmarODesestimar() throws InspectionException {
        assertEquals(ResolutionDecision.CONFIRMAR, InspectionRestResource.decision(" CONFIRMAR "));
        assertEquals(ResolutionDecision.DESESTIMAR, InspectionRestResource.decision("DESESTIMAR"));
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> InspectionRestResource.decision(null)));
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> InspectionRestResource.decision(" ")));
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> InspectionRestResource.decision("ARCHIVAR")));
    }

    private static InspectionErrorCode code(Action action) {
        return assertThrows(InspectionException.class, action::execute).getCode();
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws InspectionException;
    }
}
