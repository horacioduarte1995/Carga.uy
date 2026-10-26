package uy.carga.business;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.inject.Inject;
import org.jboss.logging.Logger;
import uy.carga.business.detection.Detection;
import uy.carga.business.detection.FactDetector;
import uy.carga.integration.weighing.WeighingGateway;
import uy.carga.integration.weighing.WeighingLookup;
import uy.carga.persistence.DetectionFinder;
import uy.carga.persistence.DetectionFinder.ActiveTrip;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/**
 * Pide los pesajes de los viajes de un día y los evalúa con las reglas (CUC-02, exceso de carga).
 * La letra define la consulta a Balanzas como "las pesadas de un vehículo para un viaje, en una
 * fecha", así que se pregunta viaje por viaje. Un camión sin Guía que pasa por una balanza no
 * aparece por acá: ese caso lo detecta el tracking (viaje sin Guía).
 *
 * En cada vuelta se vuelven a pedir todos los pesajes del día. La clave de cada caso evita
 * duplicarlos, y así no se pierde un pesaje que llegó tarde al nodo.
 */
@ApplicationScoped
public class WeighingInspector {

    private static final Logger LOG = Logger.getLogger(WeighingInspector.class);

    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    private DetectionFinder finder;
    private WeighingGateway gateway;
    private FactDetector detector;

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
                // Si Balanzas no respondió (Unavailable), el motivo ya quedó en el log y se pide de
                // nuevo en la próxima vuelta
                if (gateway.lookup(trip.licensePlate(), day, trip.waybillId()) instanceof WeighingLookup.Found found) {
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
     * Los días a revisar en una vuelta: hoy y, en la primera vuelta del día, también ayer, para no
     * perder los pesajes de sus últimos minutos.
     */
    static List<LocalDate> daysToCheck(Instant now, Duration sinceLastRun) {
        LocalDate today = LocalDate.ofInstant(now, URUGUAY);
        LocalDate dayOfLastRun = LocalDate.ofInstant(now.minus(sinceLastRun), URUGUAY);
        return dayOfLastRun.equals(today) ? List.of(today) : List.of(dayOfLastRun, today);
    }
}
