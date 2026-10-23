package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class InspectionInboxTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 10, 12);
    private static final int DIAS = 10;

    @Test
    void entranEnDescargoYNotificadaConPlazoVencidoOrdenadasPorFecha() {
        InspectionCase notificadaVencida = inspectionCase(1L, InspectionCaseStatus.NOTIFICADA, LocalDate.of(2026, 10, 1));
        InspectionCase notificadaVigente = inspectionCase(2L, InspectionCaseStatus.NOTIFICADA, LocalDate.of(2026, 10, 2));
        InspectionCase inDefense = inspectionCase(3L, InspectionCaseStatus.EN_DESCARGO, LocalDate.of(2026, 10, 5));
        InspectionCase sinFecha = inspectionCase(4L, InspectionCaseStatus.EN_DESCARGO, null);
        InspectionCase notificadaSinFecha = inspectionCase(5L, InspectionCaseStatus.NOTIFICADA, null);
        InspectionCase confirmada = inspectionCase(6L, InspectionCaseStatus.CONFIRMADA, LocalDate.of(2026, 10, 1));
        InspectionCase detectada = inspectionCase(7L, InspectionCaseStatus.DETECTADA, null);

        List<InspectionCase> bandeja = InspectionInbox.select(
                List.of(sinFecha, confirmada, inDefense, notificadaVigente, detectada, notificadaSinFecha, notificadaVencida),
                DIAS,
                TODAY);

        assertEquals(List.of(1L, 3L, 4L), bandeja.stream().map(InspectionCase::getId).toList());
    }

    private static InspectionCase inspectionCase(Long id, InspectionCaseStatus status, LocalDate fecha) {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setId(id);
        inspectionCase.setStatus(status);
        inspectionCase.setNotificationDate(fecha);
        return inspectionCase;
    }
}
