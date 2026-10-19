package uy.carga.domain;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static uy.carga.domain.InspectionErrorCode.INVALID_STATUS;
import static uy.carga.domain.InspectionErrorCode.DEADLINE_EXPIRED;
import static uy.carga.domain.InspectionErrorCode.DEADLINE_STILL_OPEN;
import static uy.carga.domain.InspectionCaseStatus.CONFIRMED;
import static uy.carga.domain.InspectionCaseStatus.DISMISSED;
import static uy.carga.domain.InspectionCaseStatus.DETECTED;
import static uy.carga.domain.InspectionCaseStatus.IN_DEFENSE;
import static uy.carga.domain.InspectionCaseStatus.NOTIFIED;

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
        assertEquals(CONFIRMED, ResolutionDecision.CONFIRM.targetStatus());
        assertEquals(DISMISSED, ResolutionDecision.DISMISS.targetStatus());
    }

    @Test
    void soloLosEstadosDeResolucionSonFinales() {
        assertEquals(false, DETECTED.isFinal());
        assertEquals(false, NOTIFIED.isFinal());
        assertEquals(false, IN_DEFENSE.isFinal());
        assertEquals(true, CONFIRMED.isFinal());
        assertEquals(true, DISMISSED.isFinal());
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
        if (origen == NOTIFIED && destino == IN_DEFENSE) {
            return isDeadlineOpen ? null : DEADLINE_EXPIRED;
        }
        if (origen == IN_DEFENSE && (destino == CONFIRMED || destino == DISMISSED)) {
            return null;
        }
        if (origen == NOTIFIED && (destino == CONFIRMED || destino == DISMISSED)) {
            return isDeadlineOpen ? DEADLINE_STILL_OPEN : null;
        }
        return INVALID_STATUS;
    }
}
