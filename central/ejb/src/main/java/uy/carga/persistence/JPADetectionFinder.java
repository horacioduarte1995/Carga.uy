package uy.carga.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;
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

    static String normalize(String licensePlate) {
        return licensePlate.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
    }
}
