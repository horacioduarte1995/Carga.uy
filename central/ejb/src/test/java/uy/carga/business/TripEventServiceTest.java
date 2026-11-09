package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.TripEventCommand;
import uy.carga.business.exception.PhotoException;
import uy.carga.business.exception.TripSyncException;
import uy.carga.domain.Driver;
import uy.carga.domain.TripEvent;
import uy.carga.domain.Vehicle;
import uy.carga.domain.TripEventResult;
import uy.carga.domain.TripEventType;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.persistence.TripConflictDaoLocal;
import uy.carga.persistence.TripEventDaoLocal;
import uy.carga.persistence.WaybillDaoLocal;

class TripEventServiceTest {

    private static final String EVENT_ID = "3f6c1e8a-2b4d-4e7f-9c1a-5d8b2e6f0a17";
    private static final Long TRIP_ID = 42L;

    @Test
    void aStartIsStoredOnceAndMovesTheTripToInProgress() throws Exception {
        Waybill waybill = assignedTrip();
        TripEventServiceBean service = service(waybill, new HashSet<>());

        TripEventOutcome outcome = service.apply(start(EVENT_ID));

        assertEquals(TripEventResult.APPLIED, outcome.result());
        assertEquals(WaybillStatus.IN_PROGRESS, waybill.getStatus());
        assertEquals(1, waybill.getVersion());
    }

    @Test
    void sendingTheSameIdAgainIsADuplicateAndDoesNotChangeTheTrip() throws Exception {
        Waybill waybill = assignedTrip();
        TripEventServiceBean service = service(waybill, new HashSet<>());
        service.apply(start(EVENT_ID));

        TripEventOutcome again = service.apply(start(EVENT_ID));

        assertEquals(TripEventResult.DUPLICATE, again.result());
        assertNull(again.reason());
        assertEquals(WaybillStatus.IN_PROGRESS, waybill.getStatus());
    }

    @Test
    void aSecondStartIsRejectedAndNotStored() throws Exception {
        Waybill waybill = assignedTrip();
        Set<String> stored = new HashSet<>();
        TripEventServiceBean service = service(waybill, stored);
        service.apply(start(EVENT_ID));

        List<String> rejections = new ArrayList<>();
        TripEventOutcome second = service(waybill, stored, rejections)
                .apply(start("aaaaaaaa-bbbb-cccc-dddd-eeeeeeeeeeee"));

        assertEquals(TripEventResult.REJECTED, second.result());
        assertEquals("El viaje ya tiene un inicio.", second.reason());
        assertEquals(1, stored.size());
        assertEquals(List.of("El viaje ya tiene un inicio."), rejections);
    }

    @Test
    void finishingATripAsksTheWeighingNode() throws Exception {
        Waybill waybill = assignedTrip();
        waybill.setStatus(WaybillStatus.IN_PROGRESS);
        Vehicle vehicle = new Vehicle();
        vehicle.setLicensePlate("STP 4521");
        waybill.setVehicle(vehicle);
        waybill.setTripDate(LocalDate.of(2026, 10, 2));
        RecordingWeighings asked = new RecordingWeighings();
        TripEventServiceBean service = service(waybill, new HashSet<>());
        set(service, "weighings", asked);

        TripEventOutcome outcome = service.apply(command(EVENT_ID, TripEventType.TRIP_FINISHED, null));

        assertEquals(TripEventResult.APPLIED, outcome.result());
        assertEquals(WaybillStatus.FINISHED, waybill.getStatus());
        assertEquals(TRIP_ID, asked.waybillId);
        assertEquals("STP 4521", asked.plate);
        assertEquals(LocalDate.of(2026, 10, 2), asked.day);
        assertFalse(waybill.isWeighingPending());
    }

    @Test
    void finishingWhileBalanzasIsDownDefersTheWeighing() throws Exception {
        Waybill waybill = assignedTrip();
        waybill.setStatus(WaybillStatus.IN_PROGRESS);
        Vehicle vehicle = new Vehicle();
        vehicle.setLicensePlate("STP 4521");
        waybill.setVehicle(vehicle);
        waybill.setTripDate(LocalDate.of(2026, 10, 2));
        RecordingWeighings asked = new RecordingWeighings();
        asked.deferred = true;
        TripEventServiceBean service = service(waybill, new HashSet<>());
        set(service, "weighings", asked);

        TripEventOutcome outcome = service.apply(command(EVENT_ID, TripEventType.TRIP_FINISHED, null));

        assertEquals(TripEventResult.APPLIED, outcome.result());
        assertEquals(WaybillStatus.FINISHED, waybill.getStatus());
        assertTrue(waybill.isWeighingPending());
    }

    @Test
    void anEndWithoutStartIsRejectedAndNotStored() throws Exception {
        Waybill waybill = assignedTrip();
        Set<String> stored = new HashSet<>();

        TripEventOutcome outcome = service(waybill, stored).apply(command(EVENT_ID, TripEventType.TRIP_FINISHED, null));

        assertEquals(TripEventResult.REJECTED, outcome.result());
        assertEquals("El viaje no admite un fin sin un inicio.", outcome.reason());
        assertEquals(WaybillStatus.ASSIGNED, waybill.getStatus());
        assertEquals(0, stored.size());
    }

    @Test
    void aStaleVersionIsAppliedAndMarksTheTrip() throws Exception {
        Waybill waybill = assignedTrip();
        TripEventCommand stale = new TripEventCommand(
                EVENT_ID, TRIP_ID, 7L, 0, TripEventType.TRIP_STARTED,
                Instant.parse("2026-10-02T12:15:00Z"), null, null, null, false);

        TripEventOutcome outcome = service(waybill, new HashSet<>()).apply(stale);

        assertEquals(TripEventResult.CONFLICT, outcome.result());
        assertEquals(WaybillStatus.IN_PROGRESS, waybill.getStatus());
        assertEquals(1, waybill.getVersion());
        assertTrue(waybill.isConflict());
    }

    @Test
    void theBatchFollowsThePhoneClock() throws Exception {
        Waybill waybill = assignedTrip();
        TripEventCommand end = new TripEventCommand(
                "bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb", TRIP_ID, 7L, 1, TripEventType.TRIP_FINISHED,
                Instant.parse("2026-10-02T13:00:00Z"), null, null, null, false);
        TripEventCommand start = new TripEventCommand(
                EVENT_ID, TRIP_ID, 7L, 1, TripEventType.TRIP_STARTED,
                Instant.parse("2026-10-02T12:00:00Z"), null, null, null, false);

        List<TripEventOutcome> results = service(waybill, new HashSet<>()).sync(7L, List.of(end, start));

        assertEquals(EVENT_ID, results.get(0).eventId());
        assertEquals(TripEventResult.APPLIED, results.get(0).result());
        assertEquals(TripEventResult.APPLIED, results.get(1).result());
        assertEquals(WaybillStatus.FINISHED, waybill.getStatus());
    }

    @Test
    void anotherDriverRejectsTheWholeBatch() throws Exception {
        Waybill waybill = assignedTrip();
        Set<String> stored = new HashSet<>();
        TripEventCommand foreign = new TripEventCommand(
                EVENT_ID, TRIP_ID, 99L, 1, TripEventType.TRIP_STARTED,
                Instant.parse("2026-10-02T12:00:00Z"), null, null, null, false);

        TripSyncException error = assertThrows(TripSyncException.class,
                () -> service(waybill, stored).sync(7L, List.of(foreign)));

        assertEquals(403, error.getStatus());
        assertEquals(WaybillStatus.ASSIGNED, waybill.getStatus());
        assertEquals(0, stored.size());
    }

    @Test
    void aTripAssignedToAnotherDriverIsRejected() throws Exception {
        Waybill waybill = assignedTrip();
        Driver other = new Driver();
        other.setId(8L);
        waybill.setDriver(other);
        Set<String> stored = new HashSet<>();

        TripEventOutcome outcome = service(waybill, stored).apply(start(EVENT_ID));

        assertEquals(TripEventResult.REJECTED, outcome.result());
        assertEquals("El viaje no esta asignado a este chofer.", outcome.reason());
        assertEquals(WaybillStatus.ASSIGNED, waybill.getStatus());
        assertEquals(0, stored.size());
    }

    @Test
    void anIncidentPhotoIsStoredForThatDriver() throws Exception {
        Waybill waybill = assignedTrip();
        waybill.setStatus(WaybillStatus.IN_PROGRESS);
        Set<String> stored = new HashSet<>();
        TripEventServiceBean service = service(waybill, stored);
        service.apply(new TripEventCommand(
                EVENT_ID, TRIP_ID, 7L, 1, TripEventType.INCIDENT,
                Instant.parse("2026-10-02T12:30:00Z"), null, null, "Pinchadura", true));

        service.savePhoto(7L, EVENT_ID, new byte[] {1, 2, 3});

        PhotoException otherDriver = assertThrows(PhotoException.class,
                () -> service.savePhoto(8L, EVENT_ID, new byte[] {1}));
        assertEquals(404, otherDriver.getStatus());
    }

    private static final class RecordingWeighings extends WeighingInspector {
        private Long waybillId;
        private String plate;
        private LocalDate day;
        private boolean deferred;

        @Override
        public boolean checkFinished(Long waybillId, String licensePlate, LocalDate day) {
            this.waybillId = waybillId;
            this.plate = licensePlate;
            this.day = day;
            return deferred;
        }
    }

    private static Waybill assignedTrip() {
        Waybill waybill = new Waybill();
        waybill.setId(TRIP_ID);
        waybill.setStatus(WaybillStatus.ASSIGNED);
        waybill.setVersion(1);
        Driver driver = new Driver();
        driver.setId(7L);
        waybill.setDriver(driver);
        return waybill;
    }

    private static TripEventCommand start(String id) {
        return command(id, TripEventType.TRIP_STARTED, null);
    }

    private static TripEventCommand command(String id, TripEventType type, String description) {
        return new TripEventCommand(id, TRIP_ID, 7L, 1, type, Instant.parse("2026-10-02T12:15:00Z"),
                -33.52, -57.41, description, false);
    }

    private static TripEventServiceBean service(Waybill waybill, Set<String> stored) throws Exception {
        return service(waybill, stored, new ArrayList<>());
    }

    private static TripEventServiceBean service(Waybill waybill, Set<String> stored, List<String> rejections)
            throws Exception {
        WaybillDaoLocal waybills = new WaybillDaoLocal() {
            @Override
            public Waybill save(Waybill waybill) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Waybill update(Waybill updated) {
                return updated;
            }

            @Override
            public Waybill find(Long id) {
                return TRIP_ID.equals(id) ? waybill : null;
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
                return List.of();
            }

            @Override
            public List<Waybill> pendingRoutes() {
                return List.of();
            }
        };
        Map<String, TripEvent> saved = new HashMap<>();
        TripEventDaoLocal events = new TripEventDaoLocal() {
            @Override
            public boolean exists(String id) {
                return stored.contains(id);
            }

            @Override
            public boolean insertIfAbsent(TripEvent event) {
                if (!stored.add(event.getId())) {
                    return false;
                }
                saved.put(event.getId(), event);
                return true;
            }

            @Override
            public TripEvent find(String id) {
                return saved.get(id);
            }

            @Override
            public void savePhoto(String id, byte[] photo) {
                saved.get(id).setPhoto(photo);
            }

            @Override
            public void recordRejection(String eventId, Long waybillId, String reason) {
                rejections.add(reason);
            }
        };
        TripConflictDaoLocal conflicts = (waybillId, knownVersion, currentVersion) -> {
        };
        TripEventServiceBean service = new TripEventServiceBean();
        set(service, "waybills", waybills);
        set(service, "tripEvents", events);
        set(service, "conflicts", conflicts);
        return service;
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
