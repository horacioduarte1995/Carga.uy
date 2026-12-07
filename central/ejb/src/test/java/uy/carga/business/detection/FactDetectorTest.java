package uy.carga.business.detection;

import org.junit.jupiter.api.Test;
import uy.carga.domain.Coordinates;
import uy.carga.domain.InspectionParameter;
import uy.carga.domain.PositionEvent;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.DetectionFinder;

import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Lo que pasa con una posición nueva, sin base ni servidor: la base es un mapa y el generador de
 * casos anota lo que recibe.
 */
class FactDetectorTest {

    private static final String PLATE = "STP 4521";
    // 15/10/2026 a las 14:00 en Uruguay (UTC-3)
    private static final Instant OCT_15_AFTERNOON = Instant.parse("2026-10-15T17:00:00Z");
    private static final LocalDate OCT_15 = LocalDate.of(2026, 10, 15);
    private static final LocalDate VALID = LocalDate.of(2027, 1, 1);
    private static final LocalDate EXPIRED = LocalDate.of(2026, 9, 30);

    private final FakeFinder finder = new FakeFinder();
    private final RecordingCaseOpener opener = new RecordingCaseOpener();
    private final FactDetector detector = new FactDetector(finder, opener);

    @Test
    void aCompliantPositionOpensNothing() {
        finder.vehicle(PLATE, VALID, VALID).waybillOn(PLATE, OCT_15);

        assertTrue(detector.inspect(position("p1", OCT_15_AFTERNOON)).isEmpty());
        assertTrue(opener.opened.isEmpty());
    }

    @Test
    void expiredItvOpensACase() {
        finder.vehicle(PLATE, VALID, EXPIRED).waybillOn(PLATE, OCT_15);

        List<Detection> detections = detector.inspect(position("p1", OCT_15_AFTERNOON));

        assertEquals(List.of("UNAUTHORIZED_VEHICLE"), rules(detections));
        assertEquals(List.of("UNAUTHORIZED_VEHICLE|STP 4521|2026-10-15"), opener.keys());
        assertTrue(opener.opened.get(0).summary().endsWith(": ITV vencida el 30/09/2026."));
    }

    @Test
    void withoutWaybillThatDayOpensACase() {
        finder.vehicle(PLATE, VALID, VALID);

        assertEquals(List.of("NO_WAYBILL"), rules(detector.inspect(position("p1", OCT_15_AFTERNOON))));
        assertEquals(1, opener.opened.size());
    }

    @Test
    void oneCasePerBrokenRule() {
        finder.vehicle(PLATE, EXPIRED, VALID);

        detector.inspect(position("p1", OCT_15_AFTERNOON));

        assertEquals(List.of("UNAUTHORIZED_VEHICLE|STP 4521|2026-10-15", "NO_WAYBILL|STP 4521|2026-10-15"), opener.keys());
    }

    @Test
    void ifOneCaseFailsTheOthersAreStillOpened() {
        finder.vehicle(PLATE, EXPIRED, VALID);
        opener.failOn("UNAUTHORIZED_VEHICLE");

        List<Detection> detections = detector.inspect(position("p1", OCT_15_AFTERNOON));

        assertEquals(List.of("UNAUTHORIZED_VEHICLE", "NO_WAYBILL"), rules(detections));
        assertEquals(List.of("NO_WAYBILL|STP 4521|2026-10-15"), opener.keys());
    }

    @Test
    void theCaseGetsTheVehicleOfThePosition() {
        finder.vehicle(PLATE, EXPIRED, VALID).waybillOn(PLATE, OCT_15);

        detector.inspect(position("p1", OCT_15_AFTERNOON));

        assertEquals(PLATE, opener.lastVehicle.getLicensePlate());
    }

    @Test
    void anUnregisteredVehicleIsNotInspected() {
        assertTrue(detector.inspect(position("p1", OCT_15_AFTERNOON)).isEmpty());
        assertTrue(opener.opened.isEmpty());
    }

    @Test
    void theWaybillIsLookedUpOnTheDayInUruguay() {
        // 02:30 del 16/10 en UTC son las 23:30 del 15/10 en Uruguay: la Guía del 15 vale
        finder.vehicle(PLATE, VALID, VALID).waybillOn(PLATE, OCT_15);

        assertTrue(detector.inspect(position("p1", Instant.parse("2026-10-16T02:30:00Z"))).isEmpty());
        assertEquals(List.of(PLATE + "|" + OCT_15), finder.waybillQueries);
    }

    @Test
    void anOverweightWeighingOpensACase() {
        // 15.000 + 25.000 kg declarados: con el 5 % de tolerancia, el tope es 42.000
        finder.vehicle(PLATE, VALID, VALID).declaredWeights(PLATE, 15_000, 25_000).waybillOn(PLATE, OCT_15);

        List<Detection> detections = detector.inspect(
                new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Mercedes", 44_800));

        assertEquals(List.of("EXCESS_WEIGHT"), rules(detections));
        assertEquals(List.of("EXCESS_WEIGHT|w1"), opener.keys());
    }

    @Test
    void aWeighingOfAKnownTripIsNotAMissingWaybill() {
        // La guía ya está finalizada, así que hasWaybillOn da falso. Igual se pidió para esa guía.
        finder.vehicle(PLATE, VALID, VALID).declaredWeights(PLATE, 15_000, 25_000);

        List<Detection> detections = detector.inspect(
                new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Mercedes", 44_800), 7L);

        assertEquals(List.of("EXCESS_WEIGHT"), rules(detections));
        assertTrue(finder.waybillQueries.isEmpty());
    }

    // RF-14: con el 20 % que fijó el administrador el tope es 48.000, y 44.800 kg no es exceso
    @Test
    void theToleranceIsTheOneTheAdministratorSet() {
        finder.vehicle(PLATE, VALID, VALID).declaredWeights(PLATE, 15_000, 25_000).waybillOn(PLATE, OCT_15)
                .excessWeightTolerance(20);

        assertTrue(detector.inspect(new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Mercedes", 44_800))
                .isEmpty());
    }

    // Sin reiniciar: el mismo detector toma el valor nuevo en el hecho siguiente
    @Test
    void aChangedToleranceAppliesToTheNextFact() {
        finder.vehicle(PLATE, VALID, VALID).declaredWeights(PLATE, 15_000, 25_000).waybillOn(PLATE, OCT_15)
                .excessWeightTolerance(20);
        detector.inspect(new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Mercedes", 44_800));

        finder.excessWeightTolerance(5);
        detector.inspect(new Fact.Weighing("w2", PLATE, OCT_15_AFTERNOON, "Peaje Mercedes", 44_800));

        assertEquals(List.of("EXCESS_WEIGHT|w2"), opener.keys());
    }

    @Test
    void aPositionFarFromTheRouteOpensADeviationCase() {
        // A 12 km de la ruta prevista, por encima de los 500 m
        finder.vehicle(PLATE, VALID, VALID).waybillOn(PLATE, OCT_15).route(12_000);

        List<Detection> detections = detector.inspect(position("p1", OCT_15_AFTERNOON));

        assertEquals(List.of("ROUTE_DEVIATION"), rules(detections));
        assertEquals(List.of("ROUTE_DEVIATION|waybill-7"), opener.keys());
        // Se pregunta con las coordenadas de la posición y el día de Uruguay
        assertEquals(List.of(PLATE + "|" + OCT_15 + "|-34.9,-56.2"), finder.routeQueries);
    }

    @Test
    void aPositionOnTheRouteOpensNothing() {
        finder.vehicle(PLATE, VALID, VALID).waybillOn(PLATE, OCT_15).route(100);

        assertTrue(detector.inspect(position("p1", OCT_15_AFTERNOON)).isEmpty());
    }

    @Test
    void aWeighingDoesNotAskForTheRoute() {
        finder.vehicle(PLATE, VALID, VALID).waybillOn(PLATE, OCT_15).route(12_000);

        detector.inspect(new Fact.Weighing("w1", PLATE, OCT_15_AFTERNOON, "Peaje Mercedes", 30_000));

        assertTrue(finder.routeQueries.isEmpty());
    }

    @Test
    void weightAndCapacityAreNotDeclaredYet() {
        Vehicle vehicle = new Vehicle();
        vehicle.setLicensePlate(PLATE);
        vehicle.setPncValidUntil(VALID);
        vehicle.setItvValidUntil(EXPIRED);

        assertEquals(new VehicleSnapshot(PLATE, VALID, EXPIRED, null, null), FactDetector.snapshot(vehicle));
    }

    private static PositionEvent position(String id, Instant measuredAt) {
        return new PositionEvent(id, PLATE, measuredAt, new Coordinates(-34.9, -56.2), measuredAt.plusSeconds(5));
    }

    private static List<String> rules(List<Detection> detections) {
        return detections.stream().map(Detection::rule).toList();
    }

    private static final class FakeFinder implements DetectionFinder {

        private final Map<String, Vehicle> vehicles = new HashMap<>();
        private final Set<String> waybills = new HashSet<>();
        private final List<String> waybillQueries = new ArrayList<>();
        private final List<String> routeQueries = new ArrayList<>();
        private TripRoute route;
        // La fila de parámetros que cambia el administrador; sin ella, los defaults
        private InspectionParameter parameter;

        FakeFinder excessWeightTolerance(double percent) {
            parameter = new InspectionParameter();
            parameter.setExcessWeightTolerancePercent(percent);
            return this;
        }

        // El recorrido de la Guía visto desde la posición, como lo devolvería PostGIS
        FakeFinder route(double distanceMeters) {
            route = new TripRoute(7, "Montevideo", "Paysandú", distanceMeters);
            return this;
        }

        FakeFinder vehicle(String plate, LocalDate pncValidUntil, LocalDate itvValidUntil) {
            Vehicle vehicle = new Vehicle();
            vehicle.setLicensePlate(plate);
            vehicle.setPncValidUntil(pncValidUntil);
            vehicle.setItvValidUntil(itvValidUntil);
            vehicles.put(plate, vehicle);
            return this;
        }

        FakeFinder waybillOn(String plate, LocalDate day) {
            waybills.add(plate + "|" + day);
            return this;
        }

        FakeFinder declaredWeights(String plate, double tareWeightKg, double loadCapacityKg) {
            vehicles.get(plate).setTareWeightKg(tareWeightKg);
            vehicles.get(plate).setLoadCapacityKg(loadCapacityKg);
            return this;
        }

        @Override
        public Optional<Vehicle> findVehicle(String licensePlate) {
            return Optional.ofNullable(vehicles.get(licensePlate));
        }

        @Override
        public boolean hasWaybillOn(String licensePlate, LocalDate day) {
            waybillQueries.add(licensePlate + "|" + day);
            return waybills.contains(licensePlate + "|" + day);
        }

        @Override
        public List<ActiveTrip> activeTripsOn(LocalDate day) {
            return List.of();
        }

        @Override
        public Optional<TripRoute> tripRouteOn(String licensePlate, LocalDate day, Coordinates position) {
            routeQueries.add(licensePlate + "|" + day + "|" + position.latitude() + "," + position.longitude());
            return Optional.ofNullable(route);
        }

        @Override
        public Optional<InspectionParameter> inspectionParameter() {
            return Optional.ofNullable(parameter);
        }
    }

    private static final class RecordingCaseOpener implements CaseOpener {

        private final List<Detection> opened = new ArrayList<>();
        private final Set<String> failing = new HashSet<>();
        private Vehicle lastVehicle;

        // Simula que abrir ese caso falla, por ejemplo porque otro hilo lo abrió al mismo tiempo
        RecordingCaseOpener failOn(String rule) {
            failing.add(rule);
            return this;
        }

        @Override
        public void open(Detection detection, Fact fact, Vehicle vehicle) {
            if (failing.contains(detection.rule())) {
                throw new IllegalStateException("duplicate key value violates unique constraint");
            }
            opened.add(detection);
            lastVehicle = vehicle;
        }

        List<String> keys() {
            return opened.stream().map(detection -> detection.key().value()).toList();
        }
    }
}
