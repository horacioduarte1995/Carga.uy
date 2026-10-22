package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;
import uy.carga.domain.UserRole;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InspectionAuthorizationTest {

    private static final Actor CIUDADANO = new Actor("dev-ciudadano-a", UserRole.CITIZEN, 1L);
    private static final Actor OTRO_CIUDADANO = new Actor("dev-ciudadano-b", UserRole.CITIZEN, 2L);
    private static final Actor CHOFER = new Actor("dev-chofer", UserRole.DRIVER, 1L);
    private static final Actor FUNCIONARIO = new Actor("dev-funcionario", UserRole.OFFICIAL, null);

    @Test
    void elCiudadanoDeLaEmpresaEntraYElRestoNo() throws InspectionException {
        InspectionAuthorization.citizen(CIUDADANO);
        InspectionAuthorization.sameCompany(CIUDADANO, 1L);

        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.citizen(CHOFER)));
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.citizen(FUNCIONARIO)));
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.sameCompany(OTRO_CIUDADANO, 1L)));
        assertEquals(
                InspectionErrorCode.NO_AUTORIZADO,
                code(() -> InspectionAuthorization.sameCompany(new Actor("sin-empresa", UserRole.CITIZEN, null), 1L)));
    }

    @Test
    void soloElFuncionarioResuelve() throws InspectionException {
        InspectionAuthorization.official(FUNCIONARIO);
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.official(CIUDADANO)));
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.official(CHOFER)));
    }

    @Test
    void sinActorNoHaySesion() {
        assertEquals(InspectionErrorCode.NO_AUTENTICADO, code(() -> InspectionAuthorization.citizen(null)));
        assertEquals(InspectionErrorCode.NO_AUTENTICADO, code(() -> InspectionAuthorization.official(null)));
    }

    private static InspectionErrorCode code(Action action) {
        return assertThrows(InspectionException.class, action::execute).getCode();
    }

    @FunctionalInterface
    private interface Action {
        void execute() throws InspectionException;
    }
}
