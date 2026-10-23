package uy.carga.persistence;

import jakarta.ejb.Local;

@Local
public interface TripConflictDaoLocal {

    /** Abre el conflicto y deja el asiento de auditoría, una sola vez por viaje. */
    void open(Long waybillId, int knownVersion, int currentVersion);
}
