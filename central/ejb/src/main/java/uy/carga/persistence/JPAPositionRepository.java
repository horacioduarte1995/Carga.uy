package uy.carga.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import uy.carga.domain.Position;

@ApplicationScoped
public class JPAPositionRepository implements PositionRepository {

    @PersistenceContext
    private EntityManager em;

    @Override
    public boolean save(Position position) {
        /* ON CONFLICT DO NOTHING hace atómico "si no existe, guardalo".
         Un duplicado no es un error: con un insert común chocaría con la clave primaria, la
         PersistenceException marcaría la transacción del MDB para rollback y el mensaje se
         reintentaría hasta terminar en la DLQ.
         */
        int rows = em.createNativeQuery("""
                insert into position (id, licensePlate, measuredAt, location, waybill_id)
                values (:id, :licensePlate, :measuredAt,
                        ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)::geography,
                        :waybillId)
                on conflict (id) do nothing
                """)
                .setParameter("id", position.getId())
                .setParameter("licensePlate", position.getLicensePlate())
                .setParameter("measuredAt", position.getMeasuredAt())
                // JTS guarda los puntos como (x, y) = (longitud, latitud)
                .setParameter("lon", position.getLocation().getX())
                .setParameter("lat", position.getLocation().getY())
                .setParameter("waybillId", position.getWaybillId())
                .executeUpdate();
        return rows == 1;
    }

    @Override
    public String routeGeoJson(Long waybillId) {
        /* El GeoJSON lo arma PostGIS: ST_AsGeoJSON ya escribe las coordenadas como
         [longitud, latitud], el orden que pide el RFC 7946 (§3.1.1). El id va como miembro del
         Feature y no en properties, como recomienda el RFC (§3.2). json_agg de cero filas da
         null, de ahí el coalesce: una Guía sin posiciones tiene la ruta vacía.
         La hora va en UTC a mano: sola, saldría en la zona de la sesión, que el driver toma de
         la JVM, y la misma ruta cambiaría de formato según dónde corra el central.
         */
        return (String) em.createNativeQuery("""
                select json_build_object(
                        'type', 'FeatureCollection',
                        'features', coalesce(json_agg(json_build_object(
                                'type', 'Feature',
                                'id', id,
                                'geometry', ST_AsGeoJSON(location)::json,
                                'properties', json_build_object('measuredAt',
                                        to_char(measuredAt at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"'))
                        ) order by measuredAt), '[]'::json))::text
                from position
                where waybill_id = :waybillId
                """)
                .setParameter("waybillId", waybillId)
                .getSingleResult();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<LastPosition> lastPositions(Collection<Long> waybillIds) {
        if (waybillIds == null || waybillIds.isEmpty()) {
            return List.of();
        }
        List<Object[]> rows = em.createNativeQuery("""
                select distinct on (waybill_id)
                    waybill_id,
                    ST_Y(location::geometry),
                    ST_X(location::geometry),
                    to_char(measuredAt at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"')
                from position
                where waybill_id in (:ids)
                order by waybill_id, measuredAt desc
                """)
                .setParameter("ids", waybillIds)
                .getResultList();
        List<LastPosition> positions = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            positions.add(new LastPosition(
                    ((Number) row[0]).longValue(),
                    ((Number) row[1]).doubleValue(),
                    ((Number) row[2]).doubleValue(),
                    Instant.parse(row[3].toString())));
        }
        return positions;
    }

    @Override
    public String plannedRouteGeoJson(Long waybillId) {
        List<?> rows = em.createNativeQuery("""
                select ST_AsGeoJSON(planned_route::geometry)
                from waybill
                where id = :id and planned_route is not null
                """)
                .setParameter("id", waybillId)
                .getResultList();
        if (rows.isEmpty() || rows.get(0) == null) {
            return null;
        }
        return rows.get(0).toString();
    }

    @Override
    @SuppressWarnings("unchecked")
    public List<RouteDeviation> deviations(Long waybillId, double toleranceMeters) {
        List<Object[]> rows = em.createNativeQuery("""
                select ST_Y(p.location::geometry),
                       ST_X(p.location::geometry),
                       to_char(p.measuredAt at time zone 'UTC', 'YYYY-MM-DD"T"HH24:MI:SS.MS"Z"'),
                       ST_Distance(p.location, w.planned_route)
                from position p
                join waybill w on w.id = p.waybill_id
                where p.waybill_id = :waybillId
                  and w.planned_route is not null
                  and ST_Distance(p.location, w.planned_route) > :tolerance
                order by p.measuredAt
                """)
                .setParameter("waybillId", waybillId)
                .setParameter("tolerance", toleranceMeters)
                .getResultList();
        List<RouteDeviation> deviations = new ArrayList<>(rows.size());
        for (Object[] row : rows) {
            deviations.add(new RouteDeviation(
                    ((Number) row[0]).doubleValue(),
                    ((Number) row[1]).doubleValue(),
                    Instant.parse(row[2].toString()),
                    ((Number) row[3]).doubleValue()));
        }
        return deviations;
    }
}
