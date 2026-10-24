package uy.carga.persistence;

import jakarta.ejb.Local;
import uy.carga.domain.TripEvent;

@Local
public interface TripEventDaoLocal {

    boolean exists(String id);

    /** Inserta el evento. Devuelve false si el id ya estaba, sin pisar la fila. */
    boolean insertIfAbsent(TripEvent event);

    TripEvent find(String id);

    void savePhoto(String id, byte[] photo);

    /** Deja el rechazo en la pista de auditoría. No guarda el evento. */
    void recordRejection(String eventId, Long waybillId, String reason);
}
