package uy.carga.business;

import org.junit.jupiter.api.Test;
import uy.carga.business.detection.Detection;
import uy.carga.business.detection.DetectionKey;
import uy.carga.business.detection.Fact;
import uy.carga.business.detection.FactDetector;
import uy.carga.domain.Coordinates;
import uy.carga.domain.InspectionParameter;
import uy.carga.domain.RecordedWeighing;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.integration.weighing.WeighingGateway;
import uy.carga.integration.weighing.WeighingLookup;
import uy.carga.persistence.DetectionFinder;
import uy.carga.persistence.RecordedWeighingDaoLocal;
import uy.carga.persistence.WaybillDaoLocal;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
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
    void aFinishedTripWithBalanzasDownIsDeferred() {
        gateway.unavailable("STP 4521");

        assertTrue(inspector.checkFinished(1L, "STP 4521", OCT_15));
        assertTrue(detector.inspected.isEmpty());
    }

    @Test
    void aFinishedTripWithWeighingsIsNotDeferred() {
        gateway.found("STP 4521", weighing("w1", "STP 4521"));

        assertFalse(inspector.checkFinished(1L, "STP 4521", OCT_15));
        assertEquals(List.of("w1"), detector.inspected);
    }

    @Test
    void aPendingWeighingIsClearedWhenBalanzasAnswers() throws Exception {
        Waybill waybill = pendingWaybill("STP 4521");
        gateway.found("STP 4521", weighing("w1", "STP 4521"));
        MemoryWaybills stored = new MemoryWaybills(waybill);
        set(inspector, "waybills", stored);

        inspector.retryPending();

        assertFalse(waybill.isWeighingPending());
        assertEquals(List.of(waybill), stored.updated);
        assertEquals(List.of("w1"), detector.inspected);
    }

    @Test
    void aPendingWeighingStaysWhenBalanzasIsStillDown() throws Exception {
        Waybill waybill = pendingWaybill("STP 4521");
        gateway.unavailable("STP 4521");
        MemoryWaybills stored = new MemoryWaybills(waybill);
        set(inspector, "waybills", stored);

        inspector.retryPending();

        assertTrue(waybill.isWeighingPending());
        assertTrue(stored.updated.isEmpty());
    }

    @Test
    void aFinishedTripStoresTheWeighingAndASecondLookupDoesNotDuplicateIt() throws Exception {
        gateway.found("STP 4521", weighing("w1", "STP 4521"));
        MemoryRecorded stored = new MemoryRecorded();
        set(inspector, "recorded", stored);

        inspector.checkFinished(1L, "STP 4521", OCT_15);
        inspector.checkFinished(1L, "STP 4521", OCT_15);

        assertEquals(1, stored.rows.size());
        assertEquals(1L, stored.rows.get("w1").getWaybillId());
        assertEquals(30_000d, stored.rows.get("w1").getGrossWeightKg());
    }

    @Test
    void anUnavailableLookupDoesNotStoreAWeighing() throws Exception {
        gateway.unavailable("STP 4521");
        MemoryRecorded stored = new MemoryRecorded();
        set(inspector, "recorded", stored);

        assertTrue(inspector.checkFinished(1L, "STP 4521", OCT_15));
        assertTrue(stored.rows.isEmpty());
    }

    @Test
    void anInProgressTripIsMarkedStaleWhenBalanzasIsDown() throws Exception {
        Waybill waybill = pendingWaybill("STP 4521");
        waybill.setWeighingPending(false);
        waybill.setStatus(WaybillStatus.IN_PROGRESS);
        PollWaybills stored = new PollWaybills(waybill);
        set(inspector, "waybills", stored);
        gateway.unavailable("STP 4521");

        inspector.pollInProgress();

        assertTrue(waybill.isWeighingStale());
        assertEquals(List.of(waybill), stored.updated);
    }

    @Test
    void anInProgressTripStoresTheWeighingWhenBalanzasAnswers() throws Exception {
        Waybill waybill = pendingWaybill("STP 4521");
        waybill.setWeighingPending(false);
        waybill.setWeighingStale(true);
        waybill.setStatus(WaybillStatus.IN_PROGRESS);
        PollWaybills trips = new PollWaybills(waybill);
        MemoryRecorded stored = new MemoryRecorded();
        set(inspector, "waybills", trips);
        set(inspector, "recorded", stored);
        gateway.found("STP 4521", weighing("w1", "STP 4521"));

        inspector.pollInProgress();

        assertFalse(waybill.isWeighingStale());
        assertEquals("w1", stored.rows.get("w1").getId());
        assertTrue(detector.inspected.isEmpty());
    }

    private static Waybill pendingWaybill(String plate) {
        Vehicle vehicle = new Vehicle();
        vehicle.setLicensePlate(plate);
        Waybill waybill = new Waybill();
        waybill.setId(1L);
        waybill.setVehicle(vehicle);
        waybill.setTripDate(OCT_15);
        waybill.setWeighingPending(true);
        return waybill;
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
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

    private static class MemoryWaybills implements WaybillDaoLocal {

        private final List<Waybill> pending;
        final List<Waybill> updated = new ArrayList<>();

        MemoryWaybills(Waybill waybill) {
            pending = List.of(waybill);
        }

        List<Waybill> trips() {
            return pending;
        }

        @Override
        public List<Waybill> pendingWeighings() {
            return pending;
        }

        @Override
        public Waybill update(Waybill waybill) {
            updated.add(waybill);
            return waybill;
        }

        @Override
        public Waybill save(Waybill waybill) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Waybill find(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Waybill> listByCompany(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Waybill> listAssignedToDriver(Long driverId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Waybill> pendingGeocodes() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Waybill> pendingRoutes() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class PollWaybills extends MemoryWaybills {

        private PollWaybills(Waybill waybill) {
            super(waybill);
        }

        @Override
        public List<Waybill> inProgressForWeighing(int limit) {
            return trips();
        }
    }

    private static final class MemoryRecorded implements RecordedWeighingDaoLocal {

        private final Map<String, RecordedWeighing> rows = new LinkedHashMap<>();

        @Override
        public void save(RecordedWeighing weighing) {
            RecordedWeighing current = rows.get(weighing.getId());
            if (current == null) {
                rows.put(weighing.getId(), weighing);
                return;
            }
            current.setGrossWeightKg(weighing.getGrossWeightKg());
            current.setWaybillId(weighing.getWaybillId());
        }

        @Override
        public List<RecordedWeighing> search(String platePattern, java.time.Instant fromInclusive,
                                             java.time.Instant toExclusive, Long waybillId, int offset, int limit) {
            throw new UnsupportedOperationException();
        }

        @Override
        public long count(String platePattern, java.time.Instant fromInclusive, java.time.Instant toExclusive,
                          Long waybillId) {
            throw new UnsupportedOperationException();
        }
    }
}
