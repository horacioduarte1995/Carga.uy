package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import uy.carga.domain.AuditEntry;
import uy.carga.domain.TripConflict;

@Stateless
public class TripConflictDaoBean implements TripConflictDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public void open(Long waybillId, int knownVersion, int currentVersion) {
        Long open = em.createQuery(
                        "SELECT COUNT(c) FROM TripConflict c WHERE c.waybillId = :waybillId AND c.open = true",
                        Long.class)
                .setParameter("waybillId", waybillId)
                .getSingleResult();
        if (open != null && open > 0) {
            return;
        }
        TripConflict conflict = new TripConflict();
        conflict.setWaybillId(waybillId);
        conflict.setKnownVersion(knownVersion);
        conflict.setCurrentVersion(currentVersion);
        conflict.setOpenedAt(Instant.now());
        conflict.setOpen(true);
        em.persist(conflict);

        AuditEntry entry = new AuditEntry();
        entry.setOccurredAt(conflict.getOpenedAt());
        entry.setAction("TRIP_CONFLICT");
        entry.setDetail("Viaje " + waybillId + " marcado con conflicto: el telefono tenia la version "
                + knownVersion + " y el central la " + currentVersion + ".");
        em.persist(entry);
    }
}
