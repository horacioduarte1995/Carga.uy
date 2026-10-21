package uy.carga.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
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
}
