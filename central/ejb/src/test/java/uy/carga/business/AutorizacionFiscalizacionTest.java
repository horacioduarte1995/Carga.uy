package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.domain.CodigoFiscalizacion;
import uy.carga.domain.FiscalizacionException;
import uy.carga.domain.RolUsuario;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class AutorizacionFiscalizacionTest {

    private static final Actor CIUDADANO = new Actor("dev-ciudadano-a", RolUsuario.CIUDADANO, 1L);
    private static final Actor OTRO_CIUDADANO = new Actor("dev-ciudadano-b", RolUsuario.CIUDADANO, 2L);
    private static final Actor CHOFER = new Actor("dev-chofer", RolUsuario.CHOFER, 1L);
    private static final Actor FUNCIONARIO = new Actor("dev-funcionario", RolUsuario.FUNCIONARIO, null);

    @Test
    void elCiudadanoDeLaEmpresaEntraYElRestoNo() throws FiscalizacionException {
        AutorizacionFiscalizacion.ciudadano(CIUDADANO);
        AutorizacionFiscalizacion.empresaDelCaso(CIUDADANO, 1L);

        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> AutorizacionFiscalizacion.ciudadano(CHOFER)));
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> AutorizacionFiscalizacion.ciudadano(FUNCIONARIO)));
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> AutorizacionFiscalizacion.empresaDelCaso(OTRO_CIUDADANO, 1L)));
        assertEquals(
                CodigoFiscalizacion.NO_AUTORIZADO,
                codigo(() -> AutorizacionFiscalizacion.empresaDelCaso(new Actor("sin-empresa", RolUsuario.CIUDADANO, null), 1L)));
    }

    @Test
    void soloElFuncionarioResuelve() throws FiscalizacionException {
        AutorizacionFiscalizacion.funcionario(FUNCIONARIO);
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> AutorizacionFiscalizacion.funcionario(CIUDADANO)));
        assertEquals(CodigoFiscalizacion.NO_AUTORIZADO, codigo(() -> AutorizacionFiscalizacion.funcionario(CHOFER)));
    }

    @Test
    void sinActorNoHaySesion() {
        assertEquals(CodigoFiscalizacion.NO_AUTENTICADO, codigo(() -> AutorizacionFiscalizacion.ciudadano(null)));
        assertEquals(CodigoFiscalizacion.NO_AUTENTICADO, codigo(() -> AutorizacionFiscalizacion.funcionario(null)));
    }

    private static CodigoFiscalizacion codigo(Accion accion) {
        return assertThrows(FiscalizacionException.class, accion::ejecutar).getCodigo();
    }

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws FiscalizacionException;
    }
}
