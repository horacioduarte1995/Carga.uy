package uy.carga.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static uy.carga.domain.InspectionErrorCode.ESTADO_INVALIDO;
import static uy.carga.domain.InspectionErrorCode.PLAZO_VENCIDO;
import static uy.carga.domain.InspectionErrorCode.PLAZO_VIGENTE;
import static uy.carga.domain.InspectionCaseStatus.CONFIRMADA;
import static uy.carga.domain.InspectionCaseStatus.DESESTIMADA;
import static uy.carga.domain.InspectionCaseStatus.DETECTADA;
import static uy.carga.domain.InspectionCaseStatus.EN_DESCARGO;
import static uy.carga.domain.InspectionCaseStatus.NOTIFICADA;

class CaseTransitionTest {

    @Test
    void laMatrizCubreLosCincoEstados() {
        assertEquals(5, InspectionCaseStatus.values().length);
    }

    @ParameterizedTest(name = "{0} → {1}, plazoVigente={2}")
    @MethodSource("matriz")
    void estadoPorDestino(
            InspectionCaseStatus origen,
            InspectionCaseStatus destino,
            boolean isDeadlineOpen,
            InspectionErrorCode expectedCode) throws InspectionException {
        if (expectedCode == null) {
            assertEquals(destino, CaseTransition.transition(origen, destino, isDeadlineOpen));
            return;
        }
        InspectionException ex = assertThrows(
                InspectionException.class,
                () -> CaseTransition.transition(origen, destino, isDeadlineOpen));
        assertEquals(expectedCode, ex.getCode());
    }

    @Test
    void confirmarYDesestimarMapeanAlEstadoFinal() {
        assertEquals(CONFIRMADA, ResolutionDecision.CONFIRMAR.targetStatus());
        assertEquals(DESESTIMADA, ResolutionDecision.DESESTIMAR.targetStatus());
    }

    @Test
    void soloLosEstadosDeResolucionSonFinales() {
        assertEquals(false, DETECTADA.isFinal());
        assertEquals(false, NOTIFICADA.isFinal());
        assertEquals(false, EN_DESCARGO.isFinal());
        assertEquals(true, CONFIRMADA.isFinal());
        assertEquals(true, DESESTIMADA.isFinal());
    }

    static Stream<Arguments> matriz() {
        return Stream.of(InspectionCaseStatus.values())
                .flatMap(origen -> Stream.of(InspectionCaseStatus.values())
                        .flatMap(destino -> Stream.of(true, false)
                                .map(isOpen -> Arguments.of(
                                        origen, destino, isOpen, expectedCode(origen, destino, isOpen)))));
    }

    /**
     * Tabla de la sección 5. {@code null} significa transición permitida.
     * {@code detectada → notificada} queda rechazada: pertenece a CUC-02.
     */
    private static InspectionErrorCode expectedCode(
            InspectionCaseStatus origen, InspectionCaseStatus destino, boolean isDeadlineOpen) {
        if (origen == NOTIFICADA && destino == EN_DESCARGO) {
            return isDeadlineOpen ? null : PLAZO_VENCIDO;
        }
        if (origen == EN_DESCARGO && (destino == CONFIRMADA || destino == DESESTIMADA)) {
            return null;
        }
        if (origen == NOTIFICADA && (destino == CONFIRMADA || destino == DESESTIMADA)) {
            return isDeadlineOpen ? PLAZO_VIGENTE : null;
        }
        return ESTADO_INVALIDO;
    }
}
