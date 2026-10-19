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
        assertEquals(401, InspectionResponse.status(InspectionErrorCode.UNAUTHENTICATED).getStatusCode());
        assertEquals(403, InspectionResponse.status(InspectionErrorCode.UNAUTHORIZED).getStatusCode());
        assertEquals(404, InspectionResponse.status(InspectionErrorCode.CASE_NOT_FOUND).getStatusCode());
        assertEquals(400, InspectionResponse.status(InspectionErrorCode.INVALID_DATA).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.DEADLINE_EXPIRED).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.INVALID_STATUS).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.DEADLINE_STILL_OPEN).getStatusCode());
        assertEquals(409, InspectionResponse.status(InspectionErrorCode.VERSION_CONFLICT).getStatusCode());
    }

    @Test
    void laDecisionSoloAceptaConfirmarODesestimar() throws InspectionException {
        assertEquals(ResolutionDecision.CONFIRM, InspectionRestResource.decision(" CONFIRM "));
        assertEquals(ResolutionDecision.DISMISS, InspectionRestResource.decision("DISMISS"));
        assertEquals(InspectionErrorCode.INVALID_DATA, code(() -> InspectionRestResource.decision(null)));
        assertEquals(InspectionErrorCode.INVALID_DATA, code(() -> InspectionRestResource.decision(" ")));
        assertEquals(InspectionErrorCode.INVALID_DATA, code(() -> InspectionRestResource.decision("ARCHIVAR")));
    }

    private static InspectionErrorCode code(Action action) {
        return assertThrows(InspectionException.class, action::execute).getCode();
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws InspectionException;
    }
}
