package uy.carga.persistence;

import java.util.Collection;
import java.util.List;
import uy.carga.domain.Position;

public interface PositionRepository {
    boolean save (Position position);

    /** La ruta de una Guía en GeoJSON: un FeatureCollection con sus puntos ordenados por measuredAt (R6). */
    String routeGeoJson(Long waybillId);

    /** La última posición de cada guía. Vacío si no hay ids o ninguna tiene posiciones. */
    default List<LastPosition> lastPositions(Collection<Long> waybillIds) {
        return List.of();
    }

    /** La ruta prevista, como GeoJSON LineString, o null si la guía no la tiene. */
    default String plannedRouteGeoJson(Long waybillId) {
        return null;
    }

    /** Puntos del tracking más lejos de la ruta prevista que {@code toleranceMeters}. */
    default List<RouteDeviation> deviations(Long waybillId, double toleranceMeters) {
        return List.of();
    }
}
