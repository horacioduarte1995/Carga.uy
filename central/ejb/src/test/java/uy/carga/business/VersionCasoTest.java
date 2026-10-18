package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.domain.CodigoFiscalizacion;
import uy.carga.domain.FiscalizacionException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class VersionCasoTest {

    @Test
    void laVersionLeidaTieneQueCoincidir() throws FiscalizacionException {
        VersionCaso.exigir(3L, 3L);
        assertEquals(CodigoFiscalizacion.DATO_INVALIDO, codigo(() -> VersionCaso.exigir(null, 3L)));
        assertEquals(CodigoFiscalizacion.CONFLICTO_VERSION, codigo(() -> VersionCaso.exigir(2L, 3L)));
        assertEquals(CodigoFiscalizacion.CONFLICTO_VERSION, codigo(() -> VersionCaso.exigir(3L, null)));
    }

    private static CodigoFiscalizacion codigo(Accion accion) {
        return assertThrows(FiscalizacionException.class, accion::ejecutar).getCodigo();
    }

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws FiscalizacionException;
    }
}
