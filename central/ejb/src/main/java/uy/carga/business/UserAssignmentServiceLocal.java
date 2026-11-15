package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.AssignmentView;
import uy.carga.business.dto.DirectoryEntry;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.UserRole;

/**
 * Quién es quién en carga.uy (RF-07): el funcionario asocia ciudadanos y choferes a una empresa y
 * el administrador da el rol de funcionario, siempre por cédula. Reemplaza al autovínculo, en el
 * que cada uno elegía su empresa y su rol.
 */
@Local
public interface UserAssignmentServiceLocal {

    /** role: CITIZEN o DRIVER. El nombre es obligatorio para un chofer que todavía no entró. */
    AssignmentView assignToCompany(Actor actor, Long companyId, String nationalId, String name, UserRole role)
            throws AccessDeniedException, BusinessException;

    AssignmentView assignOfficial(Actor actor, String nationalId, String name)
            throws AccessDeniedException, BusinessException;

    /** Los funcionarios, los que ya entraron y los pendientes. Solo administradores. */
    List<AssignmentView> listOfficials(Actor actor) throws AccessDeniedException;

    /** Toda persona de gub.uy y toda cédula pendiente, de cualquier rol. Solo administradores. */
    List<DirectoryEntry> listDirectory(Actor actor) throws AccessDeniedException;

    /** Lo llama el login: si la cédula del perfil tenía una asignación pendiente, se la aplica. */
    CitizenProfile applyPending(CitizenProfile profile);
}
