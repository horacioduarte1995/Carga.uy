package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.time.Instant;
import uy.carga.domain.AuditEntry;
import uy.carga.domain.TripEvent;

@Stateless
public class TripEventDaoBean implements TripEventDaoLocal {

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public boolean exists(String id) {
        Long count = em.createQuery("SELECT COUNT(e) FROM TripEvent e WHERE e.id = :id", Long.class)
                .setParameter("id", id)
                .getSingleResult();
        return count != null && count > 0;
    }

    @Override
    public boolean insertIfAbsent(TripEvent event) {
        // El id es la clave. ON CONFLICT DO NOTHING deja la fila original si el teléfono reenvía.
        int rows = em.createNativeQuery("""
                insert into trip_event (
                    id, waybill_id, driver_id, known_trip_version, type, occurred_at,
                    latitude, longitude, description, has_photo)
                values (
                    :id, :waybillId, :driverId, :knownTripVersion, :type, :occurredAt,
                    :latitude, :longitude, :description, :hasPhoto)
                on conflict (id) do nothing
                """)
                .setParameter("id", event.getId())
                .setParameter("waybillId", event.getWaybillId())
                .setParameter("driverId", event.getDriverId())
                .setParameter("knownTripVersion", event.getKnownTripVersion())
                .setParameter("type", event.getType().name())
                .setParameter("occurredAt", event.getOccurredAt())
                .setParameter("latitude", event.getLatitude())
                .setParameter("longitude", event.getLongitude())
                .setParameter("description", event.getDescription())
                .setParameter("hasPhoto", event.isHasPhoto())
                .executeUpdate();
        return rows == 1;
    }

    @Override
    public TripEvent find(String id) {
        return em.find(TripEvent.class, id);
    }

    @Override
    public void savePhoto(String id, byte[] photo) {
        TripEvent event = em.find(TripEvent.class, id);
        if (event != null) {
            event.setPhoto(photo);
        }
    }

    @Override
    public void recordRejection(String eventId, Long waybillId, String reason) {
        AuditEntry entry = new AuditEntry();
        entry.setOccurredAt(Instant.now());
        entry.setAction("TRIP_EVENT_REJECTED");
        entry.setDetail(detail(eventId, waybillId, reason));
        em.persist(entry);
    }

    private static String detail(String eventId, Long waybillId, String reason) {
        String text = "Evento " + (eventId == null || eventId.isBlank() ? "sin id" : eventId)
                + (waybillId == null ? "" : " del viaje " + waybillId)
                + " rechazado: " + (reason == null ? "" : reason);
        return text.length() <= 300 ? text : text.substring(0, 300);
    }
}
