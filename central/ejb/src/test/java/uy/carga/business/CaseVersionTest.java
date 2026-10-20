package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CaseVersionTest {

    @Test
    void laVersionLeidaTieneQueCoincidir() throws InspectionException {
        CaseVersion.require(3L, 3L);
        assertEquals(InspectionErrorCode.DATO_INVALIDO, code(() -> CaseVersion.require(null, 3L)));
        assertEquals(InspectionErrorCode.CONFLICTO_VERSION, code(() -> CaseVersion.require(2L, 3L)));
        assertEquals(InspectionErrorCode.CONFLICTO_VERSION, code(() -> CaseVersion.require(3L, null)));
    }

    private static InspectionErrorCode code(Action action) {
        return assertThrows(InspectionException.class, action::execute).getCode();
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws InspectionException;
    }
}
