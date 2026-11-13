package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.detection.CompanyNotifier;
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
import uy.carga.domain.Waybill;
import uy.carga.persistence.WaybillFinder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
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
                new Fact.Position("p1", "STP 4521", MEASURED_AT), vehicle, company, null);

        assertNull(inspectionCase.getWaybill());
        assertEquals(ViolationType.VEHICULO_SIN_HABILITACION, inspectionCase.getType());
        assertEquals(InspectionCaseStatus.DETECTADA, inspectionCase.getStatus());
        assertSame(vehicle, inspectionCase.getVehicle());
        assertSame(company, inspectionCase.getCompany());
        assertEquals("UNAUTHORIZED_VEHICLE|STP 4521|2026-10-15", inspectionCase.getDetectionKey());
        assertEquals(detection.summary(), inspectionCase.getEvidence());
        assertEquals(MEASURED_AT, inspectionCase.getDetectedAt());
    }

    @Test
    void theNewCaseKeepsTheWaybill() {
        Waybill waybill = new Waybill();
        Detection detection = new Detection("ROUTE_DEVIATION", DetectionKey.perTrip("ROUTE_DEVIATION", 7L), "x", 7L);

        InspectionCase inspectionCase = CaseOpenerBean.newCase(detection,
                new Fact.Position("p1", "STP 4521", MEASURED_AT), new Vehicle(), new Company(), waybill);

        assertSame(waybill, inspectionCase.getWaybill());
    }

    // Misma regla que JPAWaybillFinder: con una sola Guía ese día la devuelve; sin Guía, o con dos,
    // devuelve vacío (el caso ambiguo lo prueba JPAWaybillFinderIT contra la base)
    @Test
    void excessWeightAndUnauthorizedVehicleTakeTheOnlyWaybillOfTheDay() {
        WaybillFinder onlyOne = (plate, at) -> Optional.of(42L);

        assertEquals(42L, CaseOpenerBean.waybillIdFor(detection("EXCESS_WEIGHT"), WEIGHING, onlyOne));
        assertEquals(42L, CaseOpenerBean.waybillIdFor(detection("UNAUTHORIZED_VEHICLE"), WEIGHING, onlyOne));
    }

    @Test
    void withoutAWaybillTheCaseHasNone() {
        WaybillFinder none = (plate, at) -> Optional.empty();

        assertNull(CaseOpenerBean.waybillIdFor(detection("EXCESS_WEIGHT"), WEIGHING, none));
        assertNull(CaseOpenerBean.waybillIdFor(detection("UNAUTHORIZED_VEHICLE"), WEIGHING, none));
    }

    @Test
    void withTwoWaybillsTheSameDayTheCaseHasNone() {
        // Dos Guías el mismo día para la matrícula: findWaybillAt las descarta como ambiguas
        Map<String, List<Long>> waybillsByPlateAndDay = Map.of("STP 9999|2026-10-15", List.of(1L, 2L));
        WaybillFinder ambiguous = (plate, at) -> {
            List<Long> found = waybillsByPlateAndDay.getOrDefault(plate + "|" + at.toString().substring(0, 10), List.of());
            return found.size() == 1 ? Optional.of(found.get(0)) : Optional.empty();
        };

        assertNull(CaseOpenerBean.waybillIdFor(detection("EXCESS_WEIGHT"), WEIGHING, ambiguous));
        assertNull(CaseOpenerBean.waybillIdFor(detection("UNAUTHORIZED_VEHICLE"), WEIGHING, ambiguous));
    }

    @Test
    void routeDeviationUsesTheWaybillOfTheDetectionAndNoWaybillHasNone() {
        WaybillFinder mustNotBeCalled = (plate, at) -> {
            throw new AssertionError("la regla ya conoce la Guía o no tiene");
        };
        Detection deviation = new Detection("ROUTE_DEVIATION", DetectionKey.perTrip("ROUTE_DEVIATION", 7L), "x", 7L);

        assertEquals(7L, CaseOpenerBean.waybillIdFor(deviation, WEIGHING, mustNotBeCalled));
        assertNull(CaseOpenerBean.waybillIdFor(detection("NO_WAYBILL"), WEIGHING, mustNotBeCalled));
    }

    private static final Fact WEIGHING = new Fact.Weighing("w1", "STP 9999", MEASURED_AT, "Peaje", 30_000);

    private static Detection detection(String rule) {
        return new Detection(rule, DetectionKey.perFact(rule, "w1"), "x");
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

    @Test
    void aFailedNoticeLeavesTheCaseDetectedAndDoesNotSetTheNotificationDate() {
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setStatus(InspectionCaseStatus.DETECTADA);
        CompanyNotifier fails = ignored -> {
            throw new IllegalStateException("bandeja");
        };

        RuntimeException failure = CaseOpenerBean.notificationFailure(fails, inspectionCase);

        assertNotNull(failure);
        assertEquals(InspectionCaseStatus.DETECTADA, inspectionCase.getStatus());
        assertNull(CaseNotificationDate.from(inspectionCase));
    }
}
