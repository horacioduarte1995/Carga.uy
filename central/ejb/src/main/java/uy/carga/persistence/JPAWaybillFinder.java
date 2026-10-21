package uy.carga.persistence;

import jakarta.enterprise.context.ApplicationScoped;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import org.jboss.logging.Logger;

import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;

/**
 * La Guía que tiene asignado el vehículo y cuya fecha de viaje es el día de measuredAt. La Guía
 * del CUC-05 tiene la fecha del viaje pero no la hora de inicio ni de fin que pide R4.1. Cuando el
 * chofer marque desde el celular que el viaje empieza y termina (letra, Componente Móvil, punto
 * 3), la regla pasa a ser esa ventana, y cambia solo acá.
 */
@ApplicationScoped
public class JPAWaybillFinder implements WaybillFinder {

    private static final Logger LOG = Logger.getLogger(JPAWaybillFinder.class);

    // fechaViaje es el día como lo declara la empresa, en hora de Uruguay; measuredAt es un
    // instante. Entre las 21 y las 24 de Uruguay, en UTC ya es el día siguiente
    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");

    @PersistenceContext
    private EntityManager em;

    @Override
    public Optional<Long> findWaybillAt(String licensePlate, Instant measuredAt) {
        LocalDate day = LocalDate.ofInstant(measuredAt, URUGUAY);
        // Sin mirar el estado: asignar pone el vehículo y el estado juntos, y los estados que se
        // agreguen después (en curso, terminado) también tienen que asociar
        List<Long> waybills = em.createQuery("""
                        select w.id from Waybill w
                        where w.vehicle.licensePlate = :licensePlate and w.tripDate = :day
                        order by w.id
                        """, Long.class)
                .setParameter("licensePlate", licensePlate)
                .setParameter("day", day)
                // Con dos alcanza para saber que es ambiguo
                .setMaxResults(2)
                .getResultList();
        if (waybills.size() > 1) {
            // Con solo la fecha no se sabe cuál de las dos es: mejor sin Guía que en la equivocada
            LOG.warnf("vehicle %s has more than one waybill on %s (%s): the position is left without a waybill",
                    licensePlate, day, waybills);
            return Optional.empty();
        }
        return waybills.stream().findFirst();
    }
}
