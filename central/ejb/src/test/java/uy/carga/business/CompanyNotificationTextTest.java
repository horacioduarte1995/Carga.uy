package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.Test;
import uy.carga.domain.DefenseDeadline;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.ViolationType;

class CompanyNotificationTextTest {

    @Test
    void theDeadlineInTheMessageIsTheLastDayDefenseDeadlineKeepsOpen() {
        LocalDate today = LocalDate.of(2026, 11, 12);
        LocalDate limit = CompanyNotificationText.lastOpenDay(today, 10);

        assertEquals(LocalDate.of(2026, 11, 22), limit);
        assertTrue(DefenseDeadline.isOpen(today, 10, limit));
        assertFalse(DefenseDeadline.isOpen(today, 10, limit.plusDays(1)));
    }

    @Test
    void theGeneratedMessageCarriesTheViolationTheEvidenceAndTheDeadline() {
        String message = CompanyNotificationText.generated(
                ViolationType.EXCESO_CARGA,
                "Pesaje 32 t",
                Instant.parse("2026-11-12T15:00:00Z"),
                LocalDate.of(2026, 11, 12),
                10);

        assertTrue(message.contains("exceso de carga"));
        assertTrue(message.contains("Pesaje 32 t"));
        assertTrue(message.contains("12/11/2026 12:00"));
        assertTrue(message.contains("10 días corridos desde el 12/11/2026, inclusive hasta el 22/11/2026"));
    }

    @Test
    void aLongEvidenceIsCut() {
        String message = CompanyNotificationText.generated(
                ViolationType.VIAJE_SIN_GUIA, "e".repeat(300), null, LocalDate.of(2026, 11, 12), 0);

        assertTrue(message.contains("e".repeat(240) + "…"));
        assertTrue(message.contains("sin fecha de detección"));
    }

    @Test
    void aDefenseNoticeNamesTheViolationAndTheText() {
        String message = CompanyNotificationText.defense(ViolationType.DESVIO_DE_RUTA, "El camión siguió la ruta.");

        assertTrue(message.contains("desvío de ruta"));
        assertTrue(message.contains("El camión siguió la ruta."));
    }

    @Test
    void resolvingWritesTheDecisionAndTheGrounds() {
        assertEquals(
                "La infracción fue confirmada. Fundamento: hay evidencia.",
                CompanyNotificationText.resolved(InspectionCaseStatus.CONFIRMADA, "hay evidencia."));
        assertEquals(
                "La infracción fue desestimada. Fundamento: no corresponde.",
                CompanyNotificationText.resolved(InspectionCaseStatus.DESESTIMADA, "no corresponde."));
    }

    @Test
    void anInvalidResolutionDoesNotGenerateANotice() {
        assertThrows(
                IllegalArgumentException.class,
                () -> CompanyNotificationText.resolved(InspectionCaseStatus.DETECTADA, "fundamento"));
    }
}
