package uy.carga.domain;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class TextosFiscalizacionTest {

    @Test
    void losLargosSonLosDeLaSpec() {
        assertEquals(1, TextosFiscalizacion.DESCARGO_MIN);
        assertEquals(2000, TextosFiscalizacion.DESCARGO_MAX);
        assertEquals(10, TextosFiscalizacion.FUNDAMENTO_MIN);
        assertEquals(2000, TextosFiscalizacion.FUNDAMENTO_MAX);
    }

    @Test
    void descargoRecortaYExigeEntreUnoYDosMil() throws FiscalizacionException {
        assertEquals("a", TextosFiscalizacion.descargo("  a  "));
        assertEquals("hola mundo", TextosFiscalizacion.descargo("  hola mundo  "));
        assertEquals("x".repeat(2000), TextosFiscalizacion.descargo("x".repeat(2000)));
        assertDatoInvalido(() -> TextosFiscalizacion.descargo(null));
        assertDatoInvalido(() -> TextosFiscalizacion.descargo(""));
        assertDatoInvalido(() -> TextosFiscalizacion.descargo("   "));
        assertDatoInvalido(() -> TextosFiscalizacion.descargo("x".repeat(2001)));
    }

    @Test
    void fundamentoRecortaYExigeEntreDiezYDosMil() throws FiscalizacionException {
        assertEquals("1234567890", TextosFiscalizacion.fundamento("  1234567890  "));
        assertEquals("y".repeat(2000), TextosFiscalizacion.fundamento("y".repeat(2000)));
        assertDatoInvalido(() -> TextosFiscalizacion.fundamento(null));
        assertDatoInvalido(() -> TextosFiscalizacion.fundamento(""));
        assertDatoInvalido(() -> TextosFiscalizacion.fundamento("   "));
        assertDatoInvalido(() -> TextosFiscalizacion.fundamento("123456789"));
        assertDatoInvalido(() -> TextosFiscalizacion.fundamento("y".repeat(2001)));
    }

    private static void assertDatoInvalido(Accion accion) {
        FiscalizacionException ex = assertThrows(FiscalizacionException.class, accion::ejecutar);
        assertEquals(CodigoFiscalizacion.DATO_INVALIDO, ex.getCodigo());
    }

    @FunctionalInterface
    private interface Accion {
        void ejecutar() throws FiscalizacionException;
    }
}
