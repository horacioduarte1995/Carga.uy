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

    CitizenProfile linkCompany(Long profileId, Long companyId, UserRole role) throws BusinessException;

    void recordLoginEvent(String identifier, String result, String detail);

    List<Company> listCompanies();
}
