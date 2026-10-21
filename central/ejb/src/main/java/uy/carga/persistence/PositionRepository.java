package uy.carga.persistence;

import uy.carga.domain.Position;

public interface PositionRepository {
    boolean save (Position position);

    /** La ruta de una Guía en GeoJSON: un FeatureCollection con sus puntos ordenados por measuredAt (R6). */
    String routeGeoJson(Long waybillId);
}
