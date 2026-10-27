package uy.carga.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;
import uy.carga.domain.Coordinates;
import uy.carga.domain.Vehicle;
import uy.carga.domain.WaybillStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

@ApplicationScoped
public class JPADetectionFinder implements DetectionFinder {

    private static final Logger LOG = Logger.getLogger(JPADetectionFinder.class);

    @PersistenceContext
    private EntityManager em;

    // La matrícula se compara sin espacios ni guiones y en mayúsculas: en el ABM se escribe a mano
    // ("stp4521", "STP 4521"), y cada nodo la puede mandar distinta. El nodo de balanzas la compara
    // igual (WeighingStore.normalize)
    private static final String STORED_PLATE = "upper(replace(replace(%s, ' ', ''), '-', ''))";

    @Override
    public Optional<Vehicle> findVehicle(String licensePlate) {
        List<Vehicle> vehicles = em.createQuery("""
                        select v from Vehicle v
                        where %s = :licensePlate
                        order by v.id
                        """.formatted(STORED_PLATE.formatted("v.licensePlate")), Vehicle.class)
                .setParameter("licensePlate", normalize(licensePlate))
                // Con dos alcanza para saber que es ambiguo
                .setMaxResults(2)
                .getResultList();
        if (vehicles.size() > 1) {
            // Sin saber cuál es, no se sabe a qué empresa notificar: mejor no evaluar
            LOG.warnf("more than one vehicle with license plate %s: the position is not inspected", licensePlate);
            return Optional.empty();
        }
        return vehicles.stream().findFirst();
    }

    @Override
    public boolean hasWaybillOn(String licensePlate, LocalDate day) {
        // Dos Guías ese día no son "sin Guía": alcanza con una asignada o en curso.
        // Pendiente de asignación y finalizada no cuentan (CUC-02, viaje sin guía).
        return !em.createQuery("""
                        select w.id from Waybill w
                        where %s = :licensePlate
                          and w.tripDate = :day
                          and w.status in :statuses
                        """.formatted(STORED_PLATE.formatted("w.vehicle.licensePlate")), Long.class)
                .setParameter("licensePlate", normalize(licensePlate))
                .setParameter("day", day)
                .setParameter("statuses", List.of(WaybillStatus.ASSIGNED, WaybillStatus.IN_PROGRESS))
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }

    @Override
    public List<ActiveTrip> activeTripsOn(LocalDate day) {
        // Los mismos estados que hasWaybillOn: un viaje que cuenta como Guía también se pesa
        return em.createQuery("""
                        select w.id, v.licensePlate from Waybill w
                        join w.vehicle v
                        where w.tripDate = :day
                          and w.status in :statuses
                        order by w.id
                        """, Object[].class)
                .setParameter("day", day)
                .setParameter("statuses", List.of(WaybillStatus.ASSIGNED, WaybillStatus.IN_PROGRESS))
                .getResultList()
                .stream()
                .map(row -> new ActiveTrip((Long) row[0], (String) row[1]))
                .toList();
    }

    @Override
    public Optional<TripRoute> tripRouteOn(String licensePlate, LocalDate day, Coordinates position) {
        // Con PostGIS, sobre geography: distancias sobre la Tierra y en metros
        List<?> rows = em.createNativeQuery("""
                        with pos as (
                            select cast(ST_SetSRID(ST_MakePoint(:longitude, :latitude), 4326) as geography) as point
                        ), trip as (
                            select w.id, o.name as origin, d.name as destination,
                                   cast(ST_SetSRID(ST_MakePoint(o.longitude, o.latitude), 4326) as geography) as origin_point,
                                   cast(ST_SetSRID(ST_MakePoint(d.longitude, d.latitude), 4326) as geography) as destination_point
                            from waybill w
                            join vehicle v on v.id = w.vehicle_id
                            join locality o on o.id = w.origin_locality_id
                            join locality d on d.id = w.destination_locality_id
                            where %s = :licensePlate
                              and w.trip_date = :day
                              and w.status in (:statuses)
                        ), measured as (
                            select trip.id, trip.origin, trip.destination,
                                   ST_Distance(trip.origin_point, trip.destination_point) as direct,
                                   ST_Distance(trip.origin_point, pos.point) + ST_Distance(pos.point, trip.destination_point) as via_position
                            from trip, pos
                        )
                        select id, origin, destination, direct, via_position
                        from measured
                        order by via_position / nullif(direct, 0) asc nulls last, id desc
                        """.formatted(STORED_PLATE.formatted("v.license_plate")))
                .setParameter("longitude", position.longitude())
                .setParameter("latitude", position.latitude())
                .setParameter("licensePlate", normalize(licensePlate))
                .setParameter("day", day)
                .setParameter("statuses", List.of(WaybillStatus.ASSIGNED.name(), WaybillStatus.IN_PROGRESS.name()))
                // Con varias Guías ese día no se sabe de qué viaje es la posición: se mide contra la que
                // queda más cerca, así es desvío solo si se aparta de todas. Si empatan, la más reciente
                .setMaxResults(1)
                .getResultList();
        if (rows.isEmpty()) {
            return Optional.empty();
        }
        Object[] row = (Object[]) rows.get(0);
        return Optional.of(new TripRoute(((Number) row[0]).longValue(), (String) row[1], (String) row[2],
                ((Number) row[3]).doubleValue(), ((Number) row[4]).doubleValue()));
    }

    static String normalize(String licensePlate) {
        return licensePlate.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
