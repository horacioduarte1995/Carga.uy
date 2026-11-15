package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.UserRole;

/**
 * Lo que necesita la asociación de usuarios por cédula (RF-07): los perfiles que ya entraron, las
 * asignaciones pendientes y los choferes.
 */
@Local
public interface UserAssignmentDaoLocal {

    Company findCompany(Long id);

    /** El perfil de esa cédula, o null si nunca entró con gub.uy. */
    CitizenProfile findProfile(String nationalId);

    /** La asignación pendiente de esa cédula, o null. */
    UserAssignment findPending(String nationalId);

    List<UserAssignment> listPendingByCompany(Long companyId);

    List<UserAssignment> listPendingByRole(UserRole role);

    List<CitizenProfile> listProfilesByRole(UserRole role);

    List<CitizenProfile> listProfiles();

    List<UserAssignment> listPending();

    UserAssignment savePending(UserAssignment assignment);

    void deletePending(UserAssignment assignment);

    /** El chofer de esa cédula, en cualquier empresa, o null. */
    Driver findDriver(String nationalId);

    Driver saveDriver(Driver driver);
}
