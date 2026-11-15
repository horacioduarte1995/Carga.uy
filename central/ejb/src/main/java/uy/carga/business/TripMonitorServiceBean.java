package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import uy.carga.business.dto.DeviationView;
import uy.carga.business.dto.TripDetail;
import uy.carga.business.dto.TripPage;
import uy.carga.business.dto.TripSummary;
import uy.carga.business.dto.WeighingPage;
import uy.carga.business.dto.WeighingView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.InspectionParameter;
import uy.carga.domain.RecordedWeighing;
import uy.carga.domain.UserRole;
import uy.carga.domain.WaybillStatus;
import uy.carga.persistence.InspectionParameterDaoLocal;
import uy.carga.persistence.LastPosition;
import uy.carga.persistence.PositionRepository;
import uy.carga.persistence.RecordedWeighingDaoLocal;
import uy.carga.persistence.RouteDeviation;
import uy.carga.persistence.TripRow;
import uy.carga.persistence.WaybillDaoLocal;

/**
 * Viajes en curso y realizados, y los pesajes guardados, para el funcionario (letra,
 * Funcionalidades Funcionarios - Frontoffice, monitoreo de viajes y pesajes).
 * El rol se controla acá. Los pesajes se leen de la tabla del central, no del nodo.
 */
@Stateless
public class TripMonitorServiceBean implements TripMonitorServiceLocal {

    static final int DEFAULT_PAGE_SIZE = 20;
    static final int MAX_PAGE_SIZE = 50;
    private static final int WEIGHINGS_ON_A_TRIP = 100;
    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    @EJB
    private WaybillDaoLocal waybills;

    @EJB
    private RecordedWeighingDaoLocal recorded;

    @EJB
    private InspectionParameterDaoLocal parameters;

    @Inject
    private PositionRepository positions;

    @Override
    public TripPage list(Actor actor, String status, String from, String to, String companyId, String licensePlate,
                         String pageText, String sizeText) throws AccessDeniedException, BusinessException {
        requireOfficial(actor);
        WaybillStatus tripStatus = statusOf(status);
        LocalDate desde = day(from, "Desde");
        LocalDate hasta = day(to, "Hasta");
        checkRange(desde, hasta);
        Long empresa = companyId(companyId);
        String plate = platePattern(licensePlate);
        int page = page(pageText);
        int size = size(sizeText);
        long total = waybills.countTrips(tripStatus, desde, hasta, empresa, plate);
        List<TripRow> rows = total == 0
                ? List.of()
                : waybills.searchTrips(tripStatus, desde, hasta, empresa, plate, offset(page, size), size);
        Map<Long, LastPosition> latest = latestOf(rows);
        List<TripSummary> trips = new ArrayList<>(rows.size());
        for (TripRow row : rows) {
            trips.add(summary(row, latest.get(row.getId())));
        }
        return new TripPage(trips, total, page, size);
    }

    @Override
    public Optional<TripDetail> detail(Actor actor, Long waybillId) throws AccessDeniedException {
        requireOfficial(actor);
        if (waybillId == null) {
            return Optional.empty();
        }
        TripRow row = waybills.findTrip(waybillId);
        if (row == null) {
            return Optional.empty();
        }
        LastPosition latest = positions == null ? null : only(positions.lastPositions(List.of(waybillId)));
        double tolerance = toleranceMeters();
        double excessTolerance = excessTolerance();
        List<RecordedWeighing> stored = recorded == null
                ? List.of()
                : recorded.search(null, null, null, waybillId, 0, WEIGHINGS_ON_A_TRIP);
        boolean stale = stale(row);
        List<WeighingView> weighings = new ArrayList<>(stored.size());
        for (RecordedWeighing weighing : stored) {
            weighings.add(view(weighing, excess(weighing.getGrossWeightKg(), row, excessTolerance), stale));
        }
        String tracked = positions == null ? emptyRoute() : positions.routeGeoJson(waybillId);
        String planned = positions == null ? null : positions.plannedRouteGeoJson(waybillId);
        List<DeviationView> deviations = new ArrayList<>();
        if (positions != null) {
            for (RouteDeviation deviation : positions.deviations(waybillId, tolerance)) {
                deviations.add(new DeviationView(deviation.latitude(), deviation.longitude(), deviation.measuredAt(),
                        deviation.meters()));
            }
        }
        return Optional.of(new TripDetail(summary(row, latest), weighings, tracked, planned, deviations, tolerance));
    }

    @Override
    public WeighingPage weighings(Actor actor, String from, String to, String licensePlate, String pageText,
                                  String sizeText) throws AccessDeniedException, BusinessException {
        requireOfficial(actor);
        LocalDate desde = day(from, "Desde");
        LocalDate hasta = day(to, "Hasta");
        checkRange(desde, hasta);
        String plate = platePattern(licensePlate);
        int page = page(pageText);
        int size = size(sizeText);
        Instant fromInstant = desde == null ? null : desde.atStartOfDay(URUGUAY).toInstant();
        Instant toInstant = hasta == null ? null : hasta.plusDays(1).atStartOfDay(URUGUAY).toInstant();
        long total = recorded.count(plate, fromInstant, toInstant, null);
        List<RecordedWeighing> rows = total == 0
                ? List.of()
                : recorded.search(plate, fromInstant, toInstant, null, offset(page, size), size);
        Map<Long, TripRow> trips = tripsOf(rows);
        double excessTolerance = excessTolerance();
        List<WeighingView> weighings = new ArrayList<>(rows.size());
        for (RecordedWeighing weighing : rows) {
            TripRow trip = weighing.getWaybillId() == null ? null : trips.get(weighing.getWaybillId());
            Boolean excess = trip == null ? null : excess(weighing.getGrossWeightKg(), trip, excessTolerance);
            weighings.add(view(weighing, excess, trip != null && stale(trip)));
        }
        return new WeighingPage(weighings, total, page, size);
    }

    private Map<Long, TripRow> tripsOf(List<RecordedWeighing> rows) {
        List<Long> ids = new ArrayList<>();
        for (RecordedWeighing weighing : rows) {
            if (weighing.getWaybillId() != null && !ids.contains(weighing.getWaybillId())) {
                ids.add(weighing.getWaybillId());
            }
        }
        Map<Long, TripRow> trips = new HashMap<>();
        if (waybills != null) {
            for (TripRow row : waybills.findTrips(ids)) {
                trips.put(row.getId(), row);
            }
        }
        return trips;
    }

    private Map<Long, LastPosition> latestOf(List<TripRow> rows) {
        Map<Long, LastPosition> latest = new HashMap<>();
        if (positions == null || rows.isEmpty()) {
            return latest;
        }
        List<Long> ids = new ArrayList<>(rows.size());
        for (TripRow row : rows) {
            ids.add(row.getId());
        }
        for (LastPosition position : positions.lastPositions(ids)) {
            latest.put(position.waybillId(), position);
        }
        return latest;
    }

    private static LastPosition only(List<LastPosition> positions) {
        return positions == null || positions.isEmpty() ? null : positions.get(0);
    }

    private double toleranceMeters() {
        InspectionParameter parameter = parameters == null ? null : parameters.find();
        if (parameter == null) {
            return InspectionParameter.DEFAULT_ROUTE_DEVIATION_TOLERANCE_METERS;
        }
        return parameter.getRouteDeviationToleranceMeters();
    }

    private double excessTolerance() {
        InspectionParameter parameter = parameters == null ? null : parameters.find();
        if (parameter == null) {
            return InspectionParameter.DEFAULT_EXCESS_WEIGHT_TOLERANCE_PERCENT;
        }
        return parameter.getExcessWeightTolerancePercent();
    }

    private static TripSummary summary(TripRow row, LastPosition position) {
        return new TripSummary(row.getId(), row.getStatus(), row.getTripDate(), row.getOrigin(), row.getDestination(),
                row.getCompanyId(), companyName(row), row.getLicensePlate(),
                position == null ? null : position.latitude(),
                position == null ? null : position.longitude(),
                position == null ? null : position.measuredAt(),
                stale(row));
    }

    private static WeighingView view(RecordedWeighing weighing, Boolean excess, boolean stale) {
        return new WeighingView(weighing.getId(), weighing.getLicensePlate(), weighing.getTollStation(),
                weighing.getMeasuredAt(), weighing.getGrossWeightKg(), excess, weighing.getWaybillId(), stale);
    }

    private static boolean stale(TripRow row) {
        return row.isWeighingPending() || row.isWeighingStale();
    }

    private static String companyName(TripRow row) {
        String publicName = row.getPublicName();
        if (publicName != null && !publicName.isBlank()) {
            return publicName;
        }
        return row.getCompanyName();
    }

    /**
     * La misma cuenta que {@code ExcessWeightRule}. Cero en la tara o en la capacidad es un dato
     * que no se cargó: no se marca exceso.
     */
    static Boolean excess(double grossWeightKg, TripRow row, double tolerancePercent) {
        Double tare = row.getTareWeightKg();
        Double capacity = row.getLoadCapacityKg();
        if (tare == null || capacity == null || tare <= 0 || capacity <= 0) {
            return null;
        }
        double declared = tare + capacity;
        return grossWeightKg * 100 > declared * (100 + tolerancePercent);
    }

    private static void requireOfficial(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.OFFICIAL) {
            throw new AccessDeniedException("Solo un funcionario puede monitorear viajes y pesajes.");
        }
    }

    static WaybillStatus statusOf(String value) throws BusinessException {
        if ("IN_PROGRESS".equals(value) || "FINISHED".equals(value)) {
            return WaybillStatus.valueOf(value);
        }
        throw new BusinessException("El estado tiene que ser en curso o realizado.");
    }

    static LocalDate day(String value, String label) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(value.trim());
        } catch (DateTimeParseException e) {
            throw new BusinessException(label + " tiene que ser una fecha (aaaa-mm-dd).");
        }
    }

    private static void checkRange(LocalDate from, LocalDate to) throws BusinessException {
        if (from != null && to != null && from.isAfter(to)) {
            throw new BusinessException("La fecha desde no puede ser posterior a la fecha hasta.");
        }
    }

    static Long companyId(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            long id = Long.parseLong(value.trim());
            if (id <= 0) {
                throw new NumberFormatException();
            }
            return id;
        } catch (NumberFormatException e) {
            throw new BusinessException("La empresa tiene que ser un número.");
        }
    }

    static String platePattern(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim().toUpperCase(Locale.ROOT).replace("%", "").replace("_", "");
        if (trimmed.isEmpty()) {
            return null;
        }
        if (trimmed.length() > 20) {
            trimmed = trimmed.substring(0, 20);
        }
        return "%" + trimmed + "%";
    }

    static int page(String value) throws BusinessException {
        return positive(value, 1, 10_000, "La página");
    }

    private static int offset(int page, int size) {
        long offset = (page - 1L) * size;
        return offset > Integer.MAX_VALUE ? Integer.MAX_VALUE : (int) offset;
    }

    static int size(String value) throws BusinessException {
        return positive(value, DEFAULT_PAGE_SIZE, MAX_PAGE_SIZE, "El tamaño de página");
    }

    private static int positive(String value, int whenBlank, int max, String label) throws BusinessException {
        if (value == null || value.isBlank()) {
            return whenBlank;
        }
        try {
            int parsed = Integer.parseInt(value.trim());
            if (parsed < 1) {
                throw new NumberFormatException();
            }
            return Math.min(parsed, max);
        } catch (NumberFormatException e) {
            throw new BusinessException(label + " tiene que ser un entero mayor que cero.");
        }
    }

    private static String emptyRoute() {
        return "{\"type\":\"FeatureCollection\",\"features\":[]}";
    }
}
