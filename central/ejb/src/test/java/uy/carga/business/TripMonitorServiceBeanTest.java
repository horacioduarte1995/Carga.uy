package uy.carga.business;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import uy.carga.business.dto.TripDetail;
import uy.carga.business.dto.TripPage;
import uy.carga.business.dto.WeighingPage;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Position;
import uy.carga.domain.RecordedWeighing;
import uy.carga.domain.UserRole;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.persistence.LastPosition;
import uy.carga.persistence.PositionRepository;
import uy.carga.persistence.RecordedWeighingDaoLocal;
import uy.carga.persistence.RouteDeviation;
import uy.carga.persistence.TripRow;
import uy.carga.persistence.WaybillDaoLocal;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** El rol y el armado de la pantalla, sin base ni nodo. */
class TripMonitorServiceBeanTest {

    private static final LocalDate DAY = LocalDate.of(2026, 11, 14);
    private static final Instant AT = Instant.parse("2026-11-14T15:00:00Z");

    private final MemoryWaybills waybills = new MemoryWaybills();
    private final MemoryWeighings recorded = new MemoryWeighings();
    private final MemoryPositions positions = new MemoryPositions();
    private final TripMonitorServiceLocal service = service();

    @Test
    void withoutAnActorIsDenied() {
        assertThrows(AccessDeniedException.class,
                () -> service.list(null, "IN_PROGRESS", null, null, null, null, null, null));
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"CITIZEN", "DRIVER", "ADMIN"})
    void onlyAnOfficialListsTrips(String role) {
        Actor actor = role == null || role.isEmpty() ? new Actor("uid", null, null) : actor(role);
        assertThrows(AccessDeniedException.class,
                () -> service.list(actor, "IN_PROGRESS", null, null, null, null, null, null));
        assertThrows(AccessDeniedException.class,
                () -> service.weighings(actor, null, null, null, null, null));
        assertThrows(AccessDeniedException.class, () -> service.detail(actor, 1L));
    }

    @Test
    void anOfficialGetsThePageWithTheLastPosition() throws Exception {
        waybills.rows.add(row(1L, WaybillStatus.IN_PROGRESS, "STP 4521", false, false));
        positions.latest.add(new LastPosition(1L, -34.9, -56.16, AT));

        TripPage page = service.list(official(), "IN_PROGRESS", "2026-11-01", "2026-11-14", "4", "stp", "1", "20");

        assertEquals(1, page.getTotal());
        assertEquals(1, page.getViajes().size());
        assertEquals("STP 4521", page.getViajes().get(0).getLicensePlate());
        assertEquals(-34.9, page.getViajes().get(0).getLatitude());
        assertEquals("Transporte Sur", page.getViajes().get(0).getCompanyName());
        assertEquals(WaybillStatus.IN_PROGRESS, waybills.lastStatus);
        assertEquals("%STP%", waybills.lastPlate);
        assertEquals(4L, waybills.lastCompany);
    }

    @Test
    void aStatusOtherThanInProgressOrFinishedIsRejected() {
        assertThrows(BusinessException.class,
                () -> service.list(official(), "ASSIGNED", null, null, null, null, null, null));
    }

    @Test
    void aRangeThatGoesBackwardsIsRejected() {
        assertThrows(BusinessException.class,
                () -> service.list(official(), "FINISHED", "2026-11-14", "2026-11-01", null, null, null, null));
    }

    @Test
    void aMissingTripHasNoDetail() throws AccessDeniedException {
        assertTrue(service.detail(official(), 99L).isEmpty());
    }

    @Test
    void theDetailMarksExcessDeviationsAndStaleWeighings() throws AccessDeniedException {
        waybills.rows.add(row(1L, WaybillStatus.IN_PROGRESS, "STP 4521", true, false));
        positions.latest.add(new LastPosition(1L, -34.9, -56.16, AT));
        positions.deviations.add(new RouteDeviation(-34.95, -56.2, AT, 1800));
        recorded.rows.add(weighing("w1", "STP 4521", 50_000));

        TripDetail detail = service.detail(official(), 1L).orElseThrow();

        assertTrue(detail.isWeighingsStale());
        assertEquals(1, detail.getPesajes().size());
        assertEquals(Boolean.TRUE, detail.getPesajes().get(0).getExcess());
        assertTrue(detail.getPesajes().get(0).isStale());
        assertEquals(1, detail.getDeviations().size());
        assertEquals(500, detail.getToleranceMeters());
        assertEquals("{\"type\":\"FeatureCollection\",\"features\":[]}", detail.getTrackedRoute());
    }

    @Test
    void aWeightInsideTheDeclaredLimitIsNotExcess() throws Exception {
        waybills.rows.add(row(1L, WaybillStatus.FINISHED, "STP 4521", false, false));
        recorded.rows.add(weighing("w1", "STP 4521", 30_000));

        WeighingPage page = service.weighings(official(), null, null, "4521", null, null);

        assertEquals(1, page.getTotal());
        assertEquals(Boolean.FALSE, page.getPesajes().get(0).getExcess());
        assertFalse(page.getPesajes().get(0).isStale());
    }

    @Test
    void withoutDeclaredWeightsTheExcessIsUnknown() {
        TripRow row = new TripRow(1L, WaybillStatus.FINISHED, DAY, "Montevideo", "Paysandú", 4L, "Transporte Sur",
                null, "STP 4521", false, false, 0d, 25_000d);
        assertNull(TripMonitorServiceBean.excess(50_000, row, 5));
    }

    private static Actor official() {
        return actor("OFFICIAL");
    }

    private static Actor actor(String role) {
        return new Actor("uid", UserRole.valueOf(role), null);
    }

    private static TripRow row(Long id, WaybillStatus status, String plate, boolean pending, boolean stale) {
        return new TripRow(id, status, DAY, "Montevideo", "Paysandú", 4L, "Transporte Sur S.A.", "Transporte Sur",
                plate, pending, stale, 15_000d, 25_000d);
    }

    private static RecordedWeighing weighing(String id, String plate, double kilos) {
        RecordedWeighing weighing = new RecordedWeighing();
        weighing.setId(id);
        weighing.setLicensePlate(plate);
        weighing.setTollStation("Peaje Santa Lucía");
        weighing.setMeasuredAt(AT);
        weighing.setGrossWeightKg(kilos);
        weighing.setWaybillId(1L);
        return weighing;
    }

    private TripMonitorServiceLocal service() {
        try {
            TripMonitorServiceBean service = new TripMonitorServiceBean();
            set(service, "waybills", waybills);
            set(service, "recorded", recorded);
            set(service, "positions", positions);
            return service;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }

    private static final class MemoryWaybills implements WaybillDaoLocal {

        private final List<TripRow> rows = new ArrayList<>();
        private WaybillStatus lastStatus;
        private String lastPlate;
        private Long lastCompany;

        @Override
        public List<TripRow> searchTrips(WaybillStatus status, LocalDate from, LocalDate to, Long companyId,
                                         String platePattern, int offset, int limit) {
            lastStatus = status;
            lastPlate = platePattern;
            lastCompany = companyId;
            return rows;
        }

        @Override
        public long countTrips(WaybillStatus status, LocalDate from, LocalDate to, Long companyId, String platePattern) {
            lastStatus = status;
            lastPlate = platePattern;
            lastCompany = companyId;
            return rows.size();
        }

        @Override
        public TripRow findTrip(Long id) {
            return rows.stream().filter(row -> row.getId().equals(id)).findFirst().orElse(null);
        }

        @Override
        public List<TripRow> findTrips(Collection<Long> ids) {
            return rows.stream().filter(row -> ids.contains(row.getId())).toList();
        }

        @Override
        public Waybill save(Waybill waybill) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Waybill update(Waybill waybill) {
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
            return List.of();
        }

        @Override
        public List<Waybill> pendingRoutes() {
            return List.of();
        }
    }

    private static final class MemoryWeighings implements RecordedWeighingDaoLocal {

        private final List<RecordedWeighing> rows = new ArrayList<>();

        @Override
        public void save(RecordedWeighing weighing) {
            rows.add(weighing);
        }

        @Override
        public List<RecordedWeighing> search(String platePattern, Instant fromInclusive, Instant toExclusive,
                                             Long waybillId, int offset, int limit) {
            return rows;
        }

        @Override
        public long count(String platePattern, Instant fromInclusive, Instant toExclusive, Long waybillId) {
            return rows.size();
        }
    }

    private static final class MemoryPositions implements PositionRepository {

        private final List<LastPosition> latest = new ArrayList<>();
        private final List<RouteDeviation> deviations = new ArrayList<>();

        @Override
        public boolean save(Position position) {
            throw new UnsupportedOperationException();
        }

        @Override
        public String routeGeoJson(Long waybillId) {
            return "{\"type\":\"FeatureCollection\",\"features\":[]}";
        }

        @Override
        public List<LastPosition> lastPositions(Collection<Long> waybillIds) {
            return latest;
        }

        @Override
        public String plannedRouteGeoJson(Long waybillId) {
            return null;
        }

        @Override
        public List<RouteDeviation> deviations(Long waybillId, double toleranceMeters) {
            return deviations;
        }
    }
}
