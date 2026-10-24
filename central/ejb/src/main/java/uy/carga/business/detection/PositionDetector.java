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
 * Evalúa una posición nueva contra las reglas (CUC-02, pasos 3 a 5): arma lo que el central
 * sabe del vehículo en ese momento, corre el motor y le pasa cada infracción al generador de
 * casos. Devuelve las infracciones para poder probarlo.
 *
 * "Viaje asignado y en curso" es una Guía de ese día en estado asignada o en curso.
 */
@ApplicationScoped
public class PositionDetector {

    private static final Logger LOG = Logger.getLogger(PositionDetector.class);

    private final DetectionEngine engine = DetectionEngine.withDefaultRules();

    private final DetectionContext.Thresholds thresholds;

    private DetectionFinder finder;
    private CaseOpener caseOpener;

    // Para el proxy de CDI
    protected PositionDetector() {
        this.thresholds = DetectionThresholds.fromEnvironment();
    }

    @Inject
    public PositionDetector(DetectionFinder finder, CaseOpener caseOpener) {
        this(finder, caseOpener, DetectionThresholds.fromEnvironment());
    }

    PositionDetector(DetectionFinder finder, CaseOpener caseOpener, DetectionContext.Thresholds thresholds) {
        this.finder = finder;
        this.caseOpener = caseOpener;
        this.thresholds = thresholds;
    }

    public List<Detection> inspect(PositionEvent event) {
        Optional<Vehicle> vehicle = finder.findVehicle(event.licensePlate());
        if (vehicle.isEmpty()) {
            // Sin vehículo registrado no hay empresa a la que notificar el caso
            LOG.debug("position of an unregistered vehicle: not inspected");
            return List.of();
        }
        Fact fact = new Fact.Position(event.id(), event.licensePlate(), event.measuredAt());
        LocalDate day = DetectionFormats.dayInUruguay(event.measuredAt());
        DetectionContext context = new DetectionContext(snapshot(vehicle.get()),
                finder.hasWaybillOn(event.licensePlate(), day), thresholds);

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

    // El peso y la capacidad de carga todavía no están en Vehicle: sin ellos, la regla de exceso
    // de carga no evalúa
    static VehicleSnapshot snapshot(Vehicle vehicle) {
        return new VehicleSnapshot(vehicle.getLicensePlate(), vehicle.getPncValidUntil(), vehicle.getItvValidUntil(),
                null, null);
    }
}
