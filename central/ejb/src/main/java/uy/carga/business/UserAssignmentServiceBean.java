package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Logger;
import uy.carga.business.dto.AssignmentView;
import uy.carga.business.dto.DirectoryEntry;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.UserRole;
import uy.carga.persistence.UserAssignmentDaoLocal;

/**
 * Asociación de usuarios por cédula (RF-07; letra: los funcionarios dan de alta empresas y les
 * asocian usuarios, y los administradores gestionan usuarios y roles).
 *
 * Si la cédula ya entró con gub.uy, el rol se aplica al perfil en el momento. Si no, queda una
 * asignación pendiente que el login aplica en su primer ingreso. Asociar un chofer además crea
 * su registro de chofer, que es el que usan la asignación de Guías y la app.
 *
 * Las excepciones de negocio no deshacen la transacción, así que todo se valida antes de escribir.
 */
@Stateless
public class UserAssignmentServiceBean implements UserAssignmentServiceLocal {

    private static final Logger LOG = Logger.getLogger(UserAssignmentServiceBean.class.getName());

    @EJB
    private UserAssignmentDaoLocal dao;

    @Override
    public AssignmentView assignToCompany(Actor actor, Long companyId, String nationalId, String name, UserRole role)
            throws AccessDeniedException, BusinessException {
        require(actor, UserRole.OFFICIAL, "Solo un funcionario asocia usuarios a una empresa.");
        if (role != UserRole.CITIZEN && role != UserRole.DRIVER) {
            throw new BusinessException("El rol tiene que ser ciudadano o chofer.");
        }
        Company company = dao.findCompany(companyId);
        if (company == null) {
            throw new BusinessException("La empresa no existe.");
        }
        String cedula = nationalId(nationalId);
        String cleanName = name(name);
        CitizenProfile profile = dao.findProfile(cedula);
        UserAssignment pending = profile == null ? dao.findPending(cedula) : null;

        if (profile != null) {
            if (profile.getRole() == UserRole.OFFICIAL) {
                throw new BusinessException("La cédula " + cedula + " es de un funcionario.");
            }
            otherCompany(profile.getCompany(), company, cedula);
        } else if (pending != null) {
            if (pending.getCompany() == null) {
                throw new BusinessException("La cédula " + cedula + " ya está asignada como funcionario.");
            }
            otherCompany(pending.getCompany(), company, cedula);
        }
        Driver driver = null;
        if (role == UserRole.DRIVER) {
            driver = dao.findDriver(cedula);
            if (driver != null && !driver.getCompany().getId().equals(company.getId())) {
                throw new BusinessException("El chofer " + cedula + " ya es de otra empresa: " + driver.getCompany().getName());
            }
            if (driver == null && cleanName == null && (profile == null || profile.getName() == null)) {
                throw new BusinessException("El nombre del chofer es obligatorio.");
            }
        }

        // Validado todo: ahora se escribe
        if (driver == null && role == UserRole.DRIVER) {
            Driver created = new Driver();
            created.setCompany(company);
            created.setName(cleanName != null ? cleanName : profile.getName());
            created.setNationalId(cedula);
            dao.saveDriver(created);
        }
        AssignmentView view;
        if (profile != null) {
            profile.setCompany(company);
            profile.setRole(role);
            view = new AssignmentView(cedula, profile.getName(), role.name(), company.getId(), false);
        } else {
            UserAssignment saved = pending(pending, cedula, cleanName, role, company, actor);
            view = new AssignmentView(cedula, saved.getName(), role.name(), company.getId(), true);
        }
        LOG.info("national id " + cedula + " assigned as " + role + " of company " + company.getId() + " by "
                + actor.getUserId() + (view.pending() ? " (pending first login)" : ""));
        return view;
    }

    @Override
    public AssignmentView assignOfficial(Actor actor, String nationalId, String name)
            throws AccessDeniedException, BusinessException {
        require(actor, UserRole.ADMIN, "Solo un administrador da el rol de funcionario.");
        String cedula = nationalId(nationalId);
        String cleanName = name(name);
        CitizenProfile profile = dao.findProfile(cedula);
        UserAssignment pending = profile == null ? dao.findPending(cedula) : null;
        Company company = profile != null ? profile.getCompany() : pending != null ? pending.getCompany() : null;
        if (company != null) {
            throw new BusinessException("La cédula " + cedula + " ya es de una empresa: " + company.getName());
        }

        AssignmentView view;
        if (profile != null) {
            profile.setRole(UserRole.OFFICIAL);
            view = new AssignmentView(cedula, profile.getName(), UserRole.OFFICIAL.name(), null, false);
        } else {
            UserAssignment saved = pending(pending, cedula, cleanName, UserRole.OFFICIAL, null, actor);
            view = new AssignmentView(cedula, saved.getName(), UserRole.OFFICIAL.name(), null, true);
        }
        LOG.info("national id " + cedula + " assigned as OFFICIAL by " + actor.getUserId()
                + (view.pending() ? " (pending first login)" : ""));
        return view;
    }

    @Override
    public List<AssignmentView> listOfficials(Actor actor) throws AccessDeniedException {
        require(actor, UserRole.ADMIN, "Solo un administrador ve los funcionarios.");
        List<AssignmentView> officials = new ArrayList<>();
        for (CitizenProfile profile : dao.listProfilesByRole(UserRole.OFFICIAL)) {
            officials.add(new AssignmentView(profile.getNationalId(), profile.getName(), UserRole.OFFICIAL.name(),
                    null, false));
        }
        for (UserAssignment assignment : dao.listPendingByRole(UserRole.OFFICIAL)) {
            officials.add(new AssignmentView(assignment.getNationalId(), assignment.getName(),
                    UserRole.OFFICIAL.name(), null, true));
        }
        return officials;
    }

    @Override
    public List<DirectoryEntry> listDirectory(Actor actor) throws AccessDeniedException {
        require(actor, UserRole.ADMIN, "Solo un administrador ve los usuarios.");
        List<DirectoryEntry> people = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (CitizenProfile profile : dao.listProfiles()) {
            if (profile.getNationalId() != null) {
                seen.add(profile.getNationalId());
            }
            Company company = profile.getCompany();
            people.add(new DirectoryEntry(profile.getNationalId(), profile.getName(),
                    profile.getRole() == null ? null : profile.getRole().name(),
                    company == null ? null : company.getId(),
                    company == null ? null : company.getName(), false));
        }
        for (UserAssignment assignment : dao.listPending()) {
            if (seen.contains(assignment.getNationalId())) {
                continue;
            }
            Company company = assignment.getCompany();
            people.add(new DirectoryEntry(assignment.getNationalId(), assignment.getName(), assignment.getRole().name(),
                    company == null ? null : company.getId(),
                    company == null ? null : company.getName(), true));
        }
        return people;
    }

    @Override
    public CitizenProfile applyPending(CitizenProfile profile) {
        if (profile == null || profile.getNationalId() == null || profile.getRole() != null) {
            return profile;
        }
        UserAssignment pending = dao.findPending(profile.getNationalId());
        if (pending == null) {
            return profile;
        }
        profile.setRole(pending.getRole());
        profile.setCompany(pending.getCompany());
        dao.deletePending(pending);
        LOG.info("pending assignment applied to national id " + profile.getNationalId() + ": " + pending.getRole());
        return profile;
    }

    /** Cédula uruguaya: de 6 a 8 dígitos; se aceptan puntos, guiones y espacios. */
    static String nationalId(String value) throws BusinessException {
        String digits = value == null ? "" : value.replaceAll("[\\s.-]", "");
        if (!digits.matches("\\d{6,8}")) {
            throw new BusinessException("La cédula tiene que tener entre 6 y 8 dígitos.");
        }
        return digits;
    }

    private static String name(String value) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > 150) {
            throw new BusinessException("El nombre no puede tener más de 150 caracteres.");
        }
        return trimmed;
    }

    private static void otherCompany(Company current, Company wanted, String cedula) throws BusinessException {
        if (current != null && !current.getId().equals(wanted.getId())) {
            throw new BusinessException("La cédula " + cedula + " ya es de otra empresa: " + current.getName());
        }
    }

    private UserAssignment pending(UserAssignment existing, String cedula, String name, UserRole role, Company company,
                                   Actor actor) {
        UserAssignment assignment = existing != null ? existing : new UserAssignment();
        assignment.setNationalId(cedula);
        if (name != null) {
            assignment.setName(name);
        }
        assignment.setRole(role);
        assignment.setCompany(company);
        assignment.setCreatedBy(actor.getUserId());
        assignment.setCreatedAt(Instant.now());
        return dao.savePending(assignment);
    }

    private static void require(Actor actor, UserRole role, String message) throws AccessDeniedException {
        if (actor == null || actor.getRole() != role) {
            throw new AccessDeniedException(message);
        }
    }
}
