package uy.carga.business;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.inject.Inject;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import uy.carga.business.dto.TripEventCommand;
import uy.carga.business.exception.BusinessException;
import uy.carga.business.exception.PhotoException;
import uy.carga.business.exception.TripSyncException;
import uy.carga.domain.TripEvent;
import uy.carga.domain.TripEventType;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.persistence.TripConflictDaoLocal;
import uy.carga.persistence.TripEventDaoLocal;
import uy.carga.persistence.WaybillDaoLocal;

@Stateless
public class TripEventServiceBean implements TripEventServiceLocal {

    static final int MAX_BATCH = 100;
    static final int MAX_PHOTO_BYTES = 5 * 1024 * 1024;
    private static final String CONFLICT_REASON = "El viaje cambio mientras el telefono no tenia senal.";

    @EJB
    private WaybillDaoLocal waybills;

    @EJB
    private TripEventDaoLocal tripEvents;

    @EJB
    private TripConflictDaoLocal conflicts;

    @Inject
    private WeighingInspector weighings;

    // Null en las pruebas que arman el bean a mano
    @Inject
    private MeterRegistry metrics;

    @Override
    public TripEventOutcome apply(TripEventCommand command) {
        long start = System.nanoTime();
        try {
            TripEventOutcome outcome = store(command);
            EventMetrics.processed(metrics, "trip_events", outcome.result().name().toLowerCase());
            return outcome;
        } catch (RuntimeException e) {
            EventMetrics.error(metrics, "trip_events", e.getClass().getSimpleName());
            throw e;
        } finally {
            EventMetrics.processing(metrics, "trip_events", start);
        }
    }

    private TripEventOutcome store(TripEventCommand command) {
        String invalid = invalid(command);
        if (invalid != null) {
            return reject(command, invalid);
        }
        if (tripEvents.exists(command.id())) {
            return TripEventOutcome.duplicate(command.id());
        }

        Waybill waybill = waybills.find(command.tripId());
        if (waybill == null) {
            return reject(command, "El viaje no existe.");
        }
        if (waybill.getDriver() == null || command.driverId() == null
                || !command.driverId().equals(waybill.getDriver().getId())) {
            return reject(command, "El viaje no esta asignado a este chofer.");
        }

        WaybillStatus next;
        try {
            next = TripEventRules.nextStatus(waybill.getStatus(), command.type());
        } catch (BusinessException ex) {
            return reject(command, ex.getMessage());
        }

        if (!tripEvents.insertIfAbsent(event(command))) {
            return TripEventOutcome.duplicate(command.id());
        }
        boolean stale = command.knownTripVersion() != waybill.getVersion();
        waybill.setStatus(next);
        if (stale) {
            waybill.markConflict();
            conflicts.open(waybill.getId(), command.knownTripVersion(), waybill.getVersion());
        }
        waybills.update(waybill);
        if (next == WaybillStatus.FINISHED) {
            askWeighings(waybill);
        }
        if (stale) {
            return TripEventOutcome.conflict(command.id(), CONFLICT_REASON);
        }
        return TripEventOutcome.applied(command.id());
    }

    private void askWeighings(Waybill waybill) {
        if (weighings == null || waybill.getVehicle() == null) {
            return;
        }
        boolean deferred = weighings.checkFinished(
                waybill.getId(), waybill.getVehicle().getLicensePlate(), waybill.getTripDate());
        waybill.setWeighingPending(deferred);
        waybills.update(waybill);
    }

    private TripEventOutcome reject(TripEventCommand command, String reason) {
        String eventId = command == null ? null : command.id();
        Long tripId = command == null ? null : command.tripId();
        tripEvents.recordRejection(eventId, tripId, reason);
        return TripEventOutcome.rejected(eventId, reason);
    }

    @Override
    public List<TripEventOutcome> sync(long driverId, List<TripEventCommand> events) throws TripSyncException {
        if (events == null || events.isEmpty() || events.size() > MAX_BATCH) {
            throw new TripSyncException(400, "El lote tiene que traer entre 1 y 100 eventos.");
        }
        for (TripEventCommand event : events) {
            if (event != null && event.driverId() != null && event.driverId() != driverId) {
                throw new TripSyncException(403, "El chofer autenticado no es el de los eventos.");
            }
        }
        List<TripEventOutcome> results = new ArrayList<>();
        for (TripEventCommand event : ordered(events)) {
            results.add(apply(event));
        }
        return results;
    }

    @Override
    public List<Waybill> listAssigned(long driverId) {
        return waybills.listAssignedToDriver(driverId);
    }

    @Override
    public void savePhoto(long driverId, String eventId, byte[] jpeg) throws PhotoException {
        if (jpeg == null || jpeg.length == 0) {
            throw new PhotoException(400, "La foto esta vacia.");
        }
        if (jpeg.length > MAX_PHOTO_BYTES) {
            throw new PhotoException(413, "La foto supera los 5 MB.");
        }
        TripEvent event = tripEvents.find(eventId);
        if (event == null || event.getDriverId() == null || event.getDriverId() != driverId) {
            throw new PhotoException(404, "No hay un evento aplicado con ese id.");
        }
        if (event.getType() != TripEventType.INCIDENT || !event.isHasPhoto()) {
            throw new PhotoException(409, "El evento no admite una foto.");
        }
        tripEvents.savePhoto(eventId, jpeg);
    }

    private static List<TripEventCommand> ordered(List<TripEventCommand> events) {
        Map<Long, List<TripEventCommand>> byTrip = new LinkedHashMap<>();
        for (TripEventCommand event : events) {
            Long tripId = event == null ? null : event.tripId();
            byTrip.computeIfAbsent(tripId, ignored -> new ArrayList<>()).add(event);
        }
        List<TripEventCommand> ordered = new ArrayList<>();
        for (List<TripEventCommand> group : byTrip.values()) {
            group.sort(Comparator.comparing(
                    event -> event == null ? null : event.occurredAt(),
                    Comparator.nullsLast(Comparator.naturalOrder())));
            ordered.addAll(group);
        }
        return ordered;
    }

    private static String invalid(TripEventCommand command) {
        if (command == null || command.id() == null || command.id().isBlank()) {
            return "El evento no trae id.";
        }
        if (command.tripId() == null) {
            return "El evento no trae viaje.";
        }
        if (command.driverId() == null) {
            return "El evento no trae chofer.";
        }
        if (command.knownTripVersion() == null) {
            return "El evento no trae la version del viaje.";
        }
        if (command.type() == null) {
            return "El evento no trae tipo.";
        }
        if (command.occurredAt() == null) {
            return "El evento no trae marca de tiempo.";
        }
        if (command.type() == TripEventType.INCIDENT
                && (command.description() == null || command.description().isBlank())) {
            return "El incidente necesita una descripcion.";
        }
        return null;
    }

    private static TripEvent event(TripEventCommand command) {
        TripEvent event = new TripEvent();
        event.setId(command.id());
        event.setWaybillId(command.tripId());
        event.setDriverId(command.driverId());
        event.setKnownTripVersion(command.knownTripVersion());
        event.setType(command.type());
        event.setOccurredAt(command.occurredAt());
        event.setLatitude(command.latitude());
        event.setLongitude(command.longitude());
        event.setDescription(command.description());
        event.setHasPhoto(command.hasPhoto());
        return event;
    }
}
