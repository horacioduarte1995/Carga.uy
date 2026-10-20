package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;
import uy.carga.domain.RolUsuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class InspectionAuthorizationTest {

    private static final Actor CIUDADANO = new Actor("dev-ciudadano-a", RolUsuario.CIUDADANO, 1L);
    private static final Actor OTRO_CIUDADANO = new Actor("dev-ciudadano-b", RolUsuario.CIUDADANO, 2L);
    private static final Actor CHOFER = new Actor("dev-chofer", RolUsuario.CHOFER, 1L);
    private static final Actor FUNCIONARIO = new Actor("dev-funcionario", RolUsuario.FUNCIONARIO, null);

    @Test
    void elCiudadanoDeLaEmpresaEntraYElRestoNo() throws InspectionException {
        InspectionAuthorization.citizen(CIUDADANO);
        InspectionAuthorization.sameCompany(CIUDADANO, 1L);

        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.citizen(CHOFER)));
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.citizen(FUNCIONARIO)));
        assertEquals(InspectionErrorCode.NO_AUTORIZADO, code(() -> InspectionAuthorization.sameCompany(OTRO_CIUDADANO, 1L)));
        assertEquals(
                InspectionErrorCode.NO_AUTORIZADO,
                code(() -> InspectionAuthorization.sameCompany(new Actor("sin-empresa", RolUsuario.CIUDADANO, null), 1L)));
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
