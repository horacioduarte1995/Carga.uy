package uy.carga.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static uy.carga.domain.CodigoFiscalizacion.ESTADO_INVALIDO;
import static uy.carga.domain.CodigoFiscalizacion.PLAZO_VENCIDO;
import static uy.carga.domain.CodigoFiscalizacion.PLAZO_VIGENTE;
import static uy.carga.domain.EstadoCasoFiscalizacion.CONFIRMADA;
import static uy.carga.domain.EstadoCasoFiscalizacion.DESESTIMADA;
import static uy.carga.domain.EstadoCasoFiscalizacion.DETECTADA;
import static uy.carga.domain.EstadoCasoFiscalizacion.EN_DESCARGO;
import static uy.carga.domain.EstadoCasoFiscalizacion.NOTIFICADA;

class TransicionCasoTest {

    @Test
    void laMatrizCubreLosCincoEstados() {
        assertEquals(5, EstadoCasoFiscalizacion.values().length);
    }

    @ParameterizedTest(name = "{0} → {1}, plazoVigente={2}")
    @MethodSource("matriz")
    void estadoPorDestino(
            EstadoCasoFiscalizacion origen,
            EstadoCasoFiscalizacion destino,
            boolean plazoVigente,
            CodigoFiscalizacion codigoEsperado) throws FiscalizacionException {
        if (codigoEsperado == null) {
            assertEquals(destino, TransicionCaso.transicionar(origen, destino, plazoVigente));
            return;
        }
        FiscalizacionException ex = assertThrows(
                FiscalizacionException.class,
                () -> TransicionCaso.transicionar(origen, destino, plazoVigente));
        assertEquals(codigoEsperado, ex.getCodigo());
    }

    @Test
    void confirmarYDesestimarMapeanAlEstadoFinal() {
        assertEquals(CONFIRMADA, DecisionResolucion.CONFIRMAR.estadoDestino());
        assertEquals(DESESTIMADA, DecisionResolucion.DESESTIMAR.estadoDestino());
    }

    @Test
    void soloLosEstadosDeResolucionSonFinales() {
        assertEquals(false, DETECTADA.esFinal());
        assertEquals(false, NOTIFICADA.esFinal());
        assertEquals(false, EN_DESCARGO.esFinal());
        assertEquals(true, CONFIRMADA.esFinal());
        assertEquals(true, DESESTIMADA.esFinal());
    }

    static Stream<Arguments> matriz() {
        return Stream.of(EstadoCasoFiscalizacion.values())
                .flatMap(origen -> Stream.of(EstadoCasoFiscalizacion.values())
                        .flatMap(destino -> Stream.of(true, false)
                                .map(vigente -> Arguments.of(
                                        origen, destino, vigente, codigoEsperado(origen, destino, vigente)))));
    }

    /**
     * Tabla de la sección 5. {@code null} significa transición permitida.
     * {@code detectada → notificada} queda rechazada: pertenece a CUC-02.
     */
    private static CodigoFiscalizacion codigoEsperado(
            EstadoCasoFiscalizacion origen, EstadoCasoFiscalizacion destino, boolean plazoVigente) {
        if (origen == NOTIFICADA && destino == EN_DESCARGO) {
            return plazoVigente ? null : PLAZO_VENCIDO;
        }
        if (origen == EN_DESCARGO && (destino == CONFIRMADA || destino == DESESTIMADA)) {
            return null;
        }
        if (origen == NOTIFICADA && (destino == CONFIRMADA || destino == DESESTIMADA)) {
            return plazoVigente ? PLAZO_VIGENTE : null;
        }
        return ESTADO_INVALIDO;
    }
}
