package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.detection.Detection;
import uy.carga.business.detection.DetectionKey;
import uy.carga.business.detection.Fact;
import uy.carga.domain.CaseNotificationDate;
import uy.carga.domain.Company;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.TransitionHistory;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;

import java.time.Instant;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/**
 * Cómo se arma el caso a partir de una detección y cómo pasa a notificada, sin base: la parte
 * que habla con la base (buscar por clave, guardar) es del EJB y no se prueba acá.
 */
class CaseOpenerBeanTest {

    private static final Instant MEASURED_AT = Instant.parse("2026-10-15T17:00:00Z");

    @Test
    void eachRuleHasItsViolationType() {
        assertEquals(ViolationType.VEHICULO_SIN_HABILITACION, CaseOpenerBean.violationType("UNAUTHORIZED_VEHICLE"));
        assertEquals(ViolationType.EXCESO_CARGA, CaseOpenerBean.violationType("EXCESS_WEIGHT"));
        assertEquals(ViolationType.VIAJE_SIN_GUIA, CaseOpenerBean.violationType("NO_WAYBILL"));
        assertEquals(ViolationType.DESVIO_DE_RUTA, CaseOpenerBean.violationType("ROUTE_DEVIATION"));
    }

    @Test
    void anUnknownRuleIsAnError() {
        assertThrows(IllegalArgumentException.class, () -> CaseOpenerBean.violationType("SPEEDING"));
    }

    @Test
    void theNewCaseCarriesTheDetection() {
        Vehicle vehicle = new Vehicle();
        Company company = new Company();
        Detection detection = new Detection("UNAUTHORIZED_VEHICLE",
                DetectionKey.perVehicleAndDay("UNAUTHORIZED_VEHICLE", "STP 4521", LocalDate.of(2026, 10, 15)),
                "Vehículo STP 4521 con actividad el 15/10/2026 14:00 (posición p1): ITV vencida el 30/09/2026.");

        InspectionCase inspectionCase = CaseOpenerBean.newCase(detection,
                new Fact.Position("p1", "STP 4521", MEASURED_AT), vehicle, company);

        assertEquals(ViolationType.VEHICULO_SIN_HABILITACION, inspectionCase.getType());
        assertEquals(InspectionCaseStatus.DETECTADA, inspectionCase.getStatus());
        assertSame(vehicle, inspectionCase.getVehicle());
        assertSame(company, inspectionCase.getCompany());
        assertEquals("UNAUTHORIZED_VEHICLE|STP 4521|2026-10-15", inspectionCase.getDetectionKey());
        assertEquals(detection.summary(), inspectionCase.getEvidence());
        assertEquals(MEASURED_AT, inspectionCase.getDetectedAt());
    }

    @Test
    void notifyingMovesTheCaseToNotifiedAndRecordsIt() {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setStatus(InspectionCaseStatus.DETECTADA);
        LocalDate today = LocalDate.of(2026, 10, 23);
        Instant now = Instant.parse("2026-10-23T20:00:00Z");

        TransitionHistory history = CaseOpenerBean.markNotified(inspectionCase, today, now);

        assertEquals(InspectionCaseStatus.NOTIFICADA, inspectionCase.getStatus());
        // La fecha que usa CU_03 para el plazo del descargo
        assertEquals(today, CaseNotificationDate.from(inspectionCase));
        assertSame(inspectionCase, history.getInspectionCase());
        assertEquals(InspectionCaseStatus.DETECTADA, history.getPreviousStatus());
        assertEquals(InspectionCaseStatus.NOTIFICADA, history.getNewStatus());
        assertEquals(now, history.getOccurredAt());
        assertEquals("sistema", history.getActor());
    }
}
