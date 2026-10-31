package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Company;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.UserRole;

@Local
public interface AuthServiceLocal {

    CitizenProfile findByUid(String uid);

    CitizenProfile createProfile(String uid, String name, String email, String nationalId);

    /** Vuelve a preguntar a la DNIC si este perfil quedó pendiente. */
    CitizenProfile refreshPending(String uid);

    /** Perfiles cuyo login siguió porque la PDI no respondió. */
    void completePendingProfiles();

    CitizenProfile linkCompany(Long profileId, Long companyId, UserRole role) throws BusinessException;

    void recordLoginEvent(String identifier, String result, String detail);

    List<Company> listCompanies();
}
