package uy.carga.business.dto;

import jakarta.json.bind.annotation.JsonbProperty;
import java.util.List;

/** El viaje, su mapa (recorrida, prevista y desvíos) y los pesajes guardados. */
public class TripDetail extends TripSummary {

    private final List<WeighingView> weighings;
    private final String trackedRoute;
    private final String plannedRoute;
    private final List<DeviationView> deviations;
    private final double toleranceMeters;

    public TripDetail(TripSummary summary, List<WeighingView> weighings, String trackedRoute, String plannedRoute,
                      List<DeviationView> deviations, double toleranceMeters) {
        super(summary.getId(), summary.getStatus(), summary.getTripDate(), summary.getOrigin(), summary.getDestination(),
                summary.getCompanyId(), summary.getCompanyName(), summary.getLicensePlate(), summary.getLatitude(),
                summary.getLongitude(), summary.getLastPositionAt(), summary.isWeighingsStale());
        this.weighings = weighings;
        this.trackedRoute = trackedRoute;
        this.plannedRoute = plannedRoute;
        this.deviations = deviations;
        this.toleranceMeters = toleranceMeters;
    }

    public List<WeighingView> getPesajes() {
        return weighings;
    }

    /** FeatureCollection GeoJSON de las posiciones, en texto. */
    @JsonbProperty("recorrida")
    public String getTrackedRoute() {
        return trackedRoute;
    }

    /** LineString GeoJSON de la ruta prevista, o null si todavía no está. */
    @JsonbProperty("prevista")
    public String getPlannedRoute() {
        return plannedRoute;
    }

    @JsonbProperty("desvios")
    public List<DeviationView> getDeviations() {
        return deviations;
    }

    @JsonbProperty("toleranciaMetros")
    public double getToleranceMeters() {
        return toleranceMeters;
    }
}
