package uy.carga.business.detection;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;
import uy.carga.domain.PositionEvent;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.DetectionFinder;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * Evalúa un hecho nuevo contra las reglas (CUC-02, pasos 3 a 5): arma lo que el central sabe del
 * vehículo en ese momento, corre el motor y le pasa cada infracción al generador de casos.
 * Devuelve las infracciones para poder probarlo.
 *
 * Los hechos son las posiciones que llegan del nodo de tracking y los pesajes que el central le
 * pide al nodo de balanzas (WeighingInspector).
 *
 * "Viaje asignado y en curso" es una Guía de ese día en estado asignada o en curso.
 */
@ApplicationScoped
public class FactDetector {

    private static final Logger LOG = Logger.getLogger(FactDetector.class);

    private final DetectionEngine engine = DetectionEngine.withDefaultRules();

    private final DetectionContext.Thresholds thresholds;

    private DetectionFinder finder;
    private CaseOpener caseOpener;

    // Para el proxy de CDI
    protected FactDetector() {
        this.thresholds = DetectionThresholds.fromEnvironment();
    }

    @Inject
    public FactDetector(DetectionFinder finder, CaseOpener caseOpener) {
        this(finder, caseOpener, DetectionThresholds.fromEnvironment());
    }

    FactDetector(DetectionFinder finder, CaseOpener caseOpener, DetectionContext.Thresholds thresholds) {
        this.finder = finder;
        this.caseOpener = caseOpener;
        this.thresholds = thresholds;
    }

    public List<Detection> inspect(PositionEvent event) {
        return inspect(new Fact.Position(event.id(), event.licensePlate(), event.measuredAt(), event.coordinates()));
    }

    public List<Detection> inspect(Fact fact) {
        Optional<Vehicle> vehicle = finder.findVehicle(fact.licensePlate());
        if (vehicle.isEmpty()) {
            // Sin vehículo registrado no hay empresa a la que notificar el caso
            LOG.debug("fact of an unregistered vehicle: not inspected");
            return List.of();
        }
        LocalDate day = DetectionFormats.dayInUruguay(fact.measuredAt());
        DetectionContext context = new DetectionContext(snapshot(vehicle.get()),
                finder.hasWaybillOn(fact.licensePlate(), day), thresholds, route(fact, day));

        List<Detection> detections = engine.detect(fact, context);
        for (Detection detection : detections) {
            try {
                caseOpener.open(detection, fact, vehicle.get());
            } catch (RuntimeException e) {
                // Cada caso va en su propia transacción: si uno falla, los demás se abren igual
                LOG.errorf(e, "could not open the case %s", detection.key().value());
            }
        }
        return detections;
    }

    // Solo las posiciones tienen dónde estaba el camión
    private DetectionContext.RouteDetour route(Fact fact, LocalDate day) {
        if (!(fact instanceof Fact.Position position) || position.coordinates() == null) {
            return null;
        }
        return finder.tripRouteOn(fact.licensePlate(), day, position.coordinates())
                .map(trip -> new DetectionContext.RouteDetour(trip.waybillId(), trip.origin(), trip.destination(),
                        trip.directMeters(), trip.viaPositionMeters()))
                .orElse(null);
    }

    static VehicleSnapshot snapshot(Vehicle vehicle) {
        return new VehicleSnapshot(vehicle.getLicensePlate(), vehicle.getPncValidUntil(), vehicle.getItvValidUntil(),
                vehicle.getTareWeightKg(), vehicle.getLoadCapacityKg());
    }
}
