package uy.carga.business;

import io.micrometer.core.instrument.MeterRegistry;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;
import uy.carga.business.detection.Detection;
import uy.carga.business.detection.Fact;
import uy.carga.business.detection.FactDetector;
import uy.carga.domain.RecordedWeighing;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.integration.weighing.WeighingGateway;
import uy.carga.integration.weighing.WeighingLookup;
import uy.carga.persistence.DetectionFinder;
import uy.carga.persistence.DetectionFinder.ActiveTrip;
import uy.carga.persistence.RecordedWeighingDaoLocal;
import uy.carga.persistence.WaybillDaoLocal;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/**
 * Pide los pesajes de un viaje y los evalúa con las reglas (CUC-02, exceso de carga).
 * La consulta de las reglas se hace cuando el viaje termina. Cada respuesta se guarda para
 * el listado del funcionario. Los viajes en curso los pide {@link WeighingPollerBean}.
 * Si Balanzas no responde, queda pendiente y se vuelve a pedir después. Un camión sin Guía
 * que pasa por una balanza no aparece por acá:
 * ese caso lo detecta el tracking (viaje sin Guía).
 * La clave de cada caso evita duplicar el mismo pesaje si se vuelve a pedir.
 */
@ApplicationScoped
public class WeighingInspector {

    private static final Logger LOG = Logger.getLogger(WeighingInspector.class);

    private DetectionFinder finder;
    private WeighingGateway gateway;
    private FactDetector detector;

    @Inject
    private WaybillDaoLocal waybills;

    @Inject
    private RecordedWeighingDaoLocal recorded;

    /** Por dónde va el lote de viajes en curso. El poller no le pide los pesajes a todos a la vez. */
    private int pollCursor;

    // Null en las pruebas que arman el inspector a mano
    @Inject
    private MeterRegistry metrics;

    // Para el proxy de CDI
    protected WeighingInspector() {
    }

    @Inject
    public WeighingInspector(DetectionFinder finder, WeighingGateway gateway, FactDetector detector) {
        this.finder = finder;
        this.gateway = gateway;
        this.detector = detector;
    }

    public List<Detection> check(LocalDate day) {
        List<Detection> detections = new ArrayList<>();
        for (ActiveTrip trip : finder.activeTripsOn(day)) {
            try {
                if (lookup(trip.licensePlate(), day, trip.waybillId()) instanceof WeighingLookup.Found found) {
                    remember(trip.waybillId(), found.weighings());
                    found.weighings().forEach(weighing -> detections.addAll(detector.inspect(weighing)));
                }
            } catch (RuntimeException e) {
                // Un viaje con problemas no deja sin revisar a los demás
                LOG.errorf(e, "could not check the weighings of waybill %d", trip.waybillId());
            }
        }
        return detections;
    }

    /**
     * La consulta de cuando el viaje terminó. Devuelve true si Balanzas no respondió: la regla
     * de exceso queda diferida y {@link #retryPending()} la vuelve a pedir.
     */
    public boolean checkFinished(Long waybillId, String licensePlate, LocalDate day) {
        if (waybillId == null || licensePlate == null || licensePlate.isBlank() || day == null) {
            return false;
        }
        try {
            if (lookup(licensePlate, day, waybillId) instanceof WeighingLookup.Found found) {
                remember(waybillId, found.weighings());
                found.weighings().forEach(weighing -> detector.inspect(weighing));
                return false;
            }
            return true;
        } catch (RuntimeException e) {
            LOG.errorf(e, "could not check the weighings of finished waybill %d", waybillId);
            return true;
        }
    }

    /** Vuelve a pedir los pesajes que quedaron pendientes. Una lista vacía cierra el pendiente. */
    public void retryPending() {
        if (waybills == null) {
            return;
        }
        for (Waybill waybill : waybills.pendingWeighings()) {
            Vehicle vehicle = waybill.getVehicle();
            if (vehicle == null || vehicle.getLicensePlate() == null || vehicle.getLicensePlate().isBlank()) {
                continue;
            }
            if (!checkFinished(waybill.getId(), vehicle.getLicensePlate(), waybill.getTripDate())) {
                waybill.setWeighingPending(false);
                waybills.update(waybill);
            }
        }
    }

    /**
     * Pide los pesajes de un lote de viajes en curso y los guarda. Si Balanzas no responde,
     * deja los que ya estaban y marca el viaje para que la pantalla avise.
     */
    public void pollInProgress() {
        if (waybills == null) {
            return;
        }
        List<Waybill> trips = waybills.inProgressForWeighing(100);
        if (trips.isEmpty()) {
            pollCursor = 0;
            return;
        }
        int batch = Math.min(20, trips.size());
        int start = Math.floorMod(pollCursor, trips.size());
        for (int i = 0; i < batch; i++) {
            pollOne(trips.get((start + i) % trips.size()));
        }
        pollCursor = start + batch;
    }

    private void pollOne(Waybill waybill) {
        Vehicle vehicle = waybill.getVehicle();
        if (vehicle == null || vehicle.getLicensePlate() == null || vehicle.getLicensePlate().isBlank()) {
            return;
        }
        try {
            if (lookup(vehicle.getLicensePlate(), waybill.getTripDate(), waybill.getId()) instanceof WeighingLookup.Found found) {
                remember(waybill.getId(), found.weighings());
                markStale(waybill, false);
                return;
            }
            markStale(waybill, true);
        } catch (RuntimeException e) {
            LOG.errorf(e, "could not poll the weighings of waybill %d", waybill.getId());
            markStale(waybill, true);
        }
    }

    private void markStale(Waybill waybill, boolean stale) {
        if (waybills == null || waybill.isWeighingStale() == stale) {
            return;
        }
        waybill.setWeighingStale(stale);
        waybills.update(waybill);
    }

    private void remember(Long waybillId, List<Fact.Weighing> weighings) {
        if (recorded == null || weighings == null) {
            return;
        }
        for (Fact.Weighing weighing : weighings) {
            if (weighing.id() == null || weighing.id().isBlank() || weighing.measuredAt() == null) {
                continue;
            }
            RecordedWeighing row = new RecordedWeighing();
            row.setId(limit(weighing.id(), 80));
            row.setLicensePlate(limit(weighing.licensePlate(), 20));
            row.setTollStation(limit(weighing.tollStation() == null ? "" : weighing.tollStation(), 200));
            row.setMeasuredAt(weighing.measuredAt());
            row.setGrossWeightKg(weighing.grossWeightKg());
            row.setWaybillId(waybillId);
            recorded.save(row);
        }
    }

    private static String limit(String value, int max) {
        if (value == null) {
            return "";
        }
        String trimmed = value.trim();
        return trimmed.length() <= max ? trimmed : trimmed.substring(0, max);
    }

    /** Una consulta a Balanzas: procesada si hubo respuesta, error si no se pudo pedir. */
    private WeighingLookup lookup(String licensePlate, LocalDate day, Long waybillId) {
        long start = System.nanoTime();
        try {
            WeighingLookup result = gateway.lookup(licensePlate, day, waybillId);
            String outcome = result instanceof WeighingLookup.Found ? "found" : "unavailable";
            EventMetrics.processed(metrics, "weighings", outcome);
            return result;
        } catch (RuntimeException e) {
            EventMetrics.error(metrics, "weighings", e.getClass().getSimpleName());
            throw e;
        } finally {
            EventMetrics.processing(metrics, "weighings", start);
        }
    }
}
