package uy.carga.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;
import uy.carga.domain.Vehicle;
import uy.carga.domain.WaybillStatus;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class JPADetectionFinder implements DetectionFinder {

    private static final Logger LOG = Logger.getLogger(JPADetectionFinder.class);

    @PersistenceContext
    private EntityManager em;

    @Override
    public Optional<Vehicle> findVehicle(String licensePlate) {
        List<Vehicle> vehicles = em.createQuery("""
                        select v from Vehicle v
                        where v.licensePlate = :licensePlate
                        order by v.id
                        """, Vehicle.class)
                .setParameter("licensePlate", licensePlate)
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
                        where w.vehicle.licensePlate = :licensePlate
                          and w.tripDate = :day
                          and w.status in :statuses
                        """, Long.class)
                .setParameter("licensePlate", licensePlate)
                .setParameter("day", day)
                .setParameter("statuses", List.of(WaybillStatus.ASSIGNED, WaybillStatus.IN_PROGRESS))
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }
}
