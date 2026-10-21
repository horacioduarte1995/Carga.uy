package uy.carga.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;
import uy.carga.domain.Vehicle;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

@ApplicationScoped
public class JPAInspectionFinder implements InspectionFinder {

    private static final Logger LOG = Logger.getLogger(JPAInspectionFinder.class);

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
        // La misma búsqueda que WaybillFinder, pero dos Guías el mismo día no son "sin Guía":
        // para la regla de viaje sin guía alcanza con que haya una. Sin mirar el estado, por lo
        // mismo que WaybillFinder: asignar pone el vehículo y el estado juntos
        return !em.createQuery("""
                        select w.id from Waybill w
                        where w.vehicle.licensePlate = :licensePlate and w.tripDate = :day
                        """, Long.class)
                .setParameter("licensePlate", licensePlate)
                .setParameter("day", day)
                .setMaxResults(1)
                .getResultList()
                .isEmpty();
    }
}
