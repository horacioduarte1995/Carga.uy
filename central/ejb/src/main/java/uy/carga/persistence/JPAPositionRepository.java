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
                insert into position (id, licensePlate, measuredAt, location, tripId)
                values (:id, :licensePlate, :measuredAt,
                        ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)::geography,
                        :tripId)
                on conflict (id) do nothing
                """)
                .setParameter("id", position.getId())
                .setParameter("licensePlate", position.getLicensePlate())
                .setParameter("measuredAt", position.getMeasuredAt())
                // JTS guarda los puntos como (x, y) = (longitud, latitud)
                .setParameter("lon", position.getLocation().getX())
                .setParameter("lat", position.getLocation().getY())
                .setParameter("tripId", position.getTripId())
                .executeUpdate();
        return rows == 1;
    }
}
