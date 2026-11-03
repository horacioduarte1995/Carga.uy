package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.detection.Detection;
import uy.carga.business.detection.DetectionKey;
import uy.carga.business.detection.Fact;
import uy.carga.business.detection.FactDetector;
import uy.carga.domain.Coordinates;
import uy.carga.domain.InspectionParameter;
import uy.carga.domain.Vehicle;
import uy.carga.integration.weighing.WeighingGateway;
import uy.carga.integration.weighing.WeighingLookup;
import uy.carga.persistence.DetectionFinder;

import java.time.Duration;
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
 * Qué se le pide a Balanzas y qué le llega al motor, sin servidor ni nodo: los viajes, las
 * respuestas del nodo y el detector son de mentira.
 */
class WeighingInspectorTest {

    private static final LocalDate OCT_15 = LocalDate.of(2026, 10, 15);
    private static final Instant OCT_15_MORNING = Instant.parse("2026-10-15T12:00:00Z");

    private final FakeFinder finder = new FakeFinder();
    private final FakeGateway gateway = new FakeGateway();
    private final RecordingDetector detector = new RecordingDetector();
    private final WeighingInspector inspector = new WeighingInspector(finder, gateway, detector);

    @Test
    void asksForTheWeighingsOfEachTripOfTheDay() {
        finder.trip(1, "STP 4521").trip(2, "STP 9999");

        inspector.check(OCT_15);

        assertEquals(List.of("STP 4521|2026-10-15|1", "STP 9999|2026-10-15|2"), gateway.queries);
    }

    @Test
    void eachWeighingGoesToTheRules() {
        finder.trip(1, "STP 4521");
        gateway.found("STP 4521", weighing("w1", "STP 4521"), weighing("w2", "STP 4521"));

        List<Detection> detections = inspector.check(OCT_15);

        assertEquals(List.of("w1", "w2"), detector.inspected);
        assertEquals(2, detections.size());
    }

    @Test
    void withoutTripsNothingIsAsked() {
        assertTrue(inspector.check(OCT_15).isEmpty());
        assertTrue(gateway.queries.isEmpty());
    }

    @Test
    void ifBalanzasIsUnavailableTheOtherTripsAreStillChecked() {
        finder.trip(1, "STP 4521").trip(2, "STP 9999");
        gateway.unavailable("STP 4521");
        gateway.found("STP 9999", weighing("w9", "STP 9999"));

        inspector.check(OCT_15);

        assertEquals(List.of("w9"), detector.inspected);
    }

    @Test
    void aTripThatFailsDoesNotStopTheOthers() {
        finder.trip(1, "STP 4521").trip(2, "STP 9999");
        gateway.found("STP 4521", weighing("w1", "STP 4521"));
        gateway.found("STP 9999", weighing("w9", "STP 9999"));
        detector.failOn("w1");

        inspector.check(OCT_15);

        assertEquals(List.of("w9"), detector.inspected);
    }

    @Test
    void duringTheDayOnlyTodayIsChecked() {
        // 14:00 en Uruguay
        assertEquals(List.of(OCT_15),
                WeighingInspector.daysToCheck(Instant.parse("2026-10-15T17:00:00Z"), Duration.ofMinutes(5)));
    }

    @Test
    void theFirstRunOfTheDayAlsoChecksYesterday() {
        // 00:02 del 16/10 en Uruguay: la vuelta anterior fue a las 23:57 del 15
        assertEquals(List.of(OCT_15, OCT_15.plusDays(1)),
                WeighingInspector.daysToCheck(Instant.parse("2026-10-16T03:02:00Z"), Duration.ofMinutes(5)));
    }

    private static Fact.Weighing weighing(String id, String plate) {
        return new Fact.Weighing(id, plate, OCT_15_MORNING, "Peaje Santa Lucía", 30_000);
    }

    private static final class FakeFinder implements DetectionFinder {

        private final List<ActiveTrip> trips = new ArrayList<>();

        FakeFinder trip(long waybillId, String plate) {
            trips.add(new ActiveTrip(waybillId, plate));
            return this;
        }

        @Override
        public List<ActiveTrip> activeTripsOn(LocalDate day) {
            return trips;
        }

        @Override
        public Optional<Vehicle> findVehicle(String licensePlate) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean hasWaybillOn(String licensePlate, LocalDate day) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<TripRoute> tripRouteOn(String licensePlate, LocalDate day, Coordinates position) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Optional<InspectionParameter> inspectionParameter() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class FakeGateway extends WeighingGateway {

        private final Map<String, WeighingLookup> answers = new HashMap<>();
        private final List<String> queries = new ArrayList<>();

        void found(String plate, Fact.Weighing... weighings) {
            answers.put(plate, new WeighingLookup.Found(List.of(weighings)));
        }

        void unavailable(String plate) {
            answers.put(plate, new WeighingLookup.Unavailable("el nodo no respondió a tiempo"));
        }

        @Override
        public WeighingLookup lookup(String licensePlate, LocalDate date, Long tripId) {
            queries.add(licensePlate + "|" + date + "|" + tripId);
            return answers.getOrDefault(licensePlate, new WeighingLookup.Found(List.of()));
        }
    }

    // Abre un caso por cada pesaje, para ver que las detecciones vuelven
    private static final class RecordingDetector extends FactDetector {

        private final List<String> inspected = new ArrayList<>();
        private final Set<String> failing = new HashSet<>();

        void failOn(String factId) {
            failing.add(factId);
        }

        @Override
        public List<Detection> inspect(Fact fact) {
            if (failing.contains(fact.id())) {
                throw new IllegalStateException("the database is not available");
            }
            inspected.add(fact.id());
            return List.of(new Detection("EXCESS_WEIGHT", DetectionKey.perFact("EXCESS_WEIGHT", fact.id()), ""));
        }
    }
}
