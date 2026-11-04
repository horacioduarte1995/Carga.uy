package uy.carga.business;

import jakarta.ejb.Local;
import uy.carga.domain.CitizenProfile;

@Local
public interface AuthServiceLocal {

    CitizenProfile findByUid(String uid);

    CitizenProfile createProfile(String uid, String name, String email, String nationalId);

    /** Vuelve a preguntar a la DNIC si este perfil quedó pendiente. */
    CitizenProfile refreshPending(String uid);

    /** Perfiles cuyo login siguió porque la PDI no respondió. */
    void completePendingProfiles();

    void recordLoginEvent(String identifier, String result, String detail);
}
