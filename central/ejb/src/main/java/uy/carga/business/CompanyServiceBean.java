package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.util.ArrayList;
import java.util.List;
import java.util.logging.Logger;
import uy.carga.business.dto.CompanyDetailView;
import uy.carga.business.dto.CompanyView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.UserRole;
import uy.carga.persistence.CompanyDaoLocal;

/**
 * El funcionario da de alta empresas transportistas y consulta su información de fiscalización
 * (letra, Funcionalidades Funcionarios, 2; RF-07). La asociación de usuarios por cédula está en
 * UserAssignmentServiceBean.
 */
@Stateless
public class CompanyServiceBean implements CompanyServiceLocal {

    private static final Logger LOG = Logger.getLogger(CompanyServiceBean.class.getName());

    @EJB
    private CompanyDaoLocal dao;

    @Override
    public List<CompanyView> list(Actor actor) throws AccessDeniedException {
        requireOfficial(actor);
        return dao.list().stream().map(CompanyServiceBean::view).toList();
    }

    @Override
    public CompanyView create(Actor actor, String rut, String name, String publicName, String registrationNumber,
                              String address) throws AccessDeniedException, BusinessException {
        requireOfficial(actor);
        String cleanRut = rut(rut);
        if (dao.findByRut(cleanRut) != null) {
            throw new BusinessException("Ya hay una empresa con el RUT " + cleanRut + ".");
        }
        Company company = new Company();
        company.setRut(cleanRut);
        if (name == null || name.isBlank()) {
            throw new BusinessException("La razón social es obligatoria.");
        }
        company.setName(limited(name, "La razón social", 200));
        company.setPublicName(limited(publicName, "El nombre público", 200));
        company.setRegistrationNumber(limited(registrationNumber, "El Nro. de empresa", 50));
        company.setAddress(limited(address, "La dirección", 300));
        Company saved = dao.save(company);
        LOG.info("company " + saved.getRut() + " created by " + actor.getUserId());
        return view(saved);
    }

    @Override
    public CompanyDetailView detail(Actor actor, Long companyId) throws AccessDeniedException, BusinessException {
        requireOfficial(actor);
        Company company = companyId == null ? null : dao.find(companyId);
        if (company == null) {
            throw new BusinessException("La empresa no existe.");
        }
        List<CompanyDetailView.User> users = new ArrayList<>();
        dao.listCitizens(companyId).forEach(profile -> users.add(user(profile)));
        dao.listPendingUsers(companyId).forEach(assignment -> users.add(pendingUser(assignment)));
        return new CompanyDetailView(view(company), users,
                dao.listDrivers(companyId).stream().map(CompanyServiceBean::driver).toList(),
                dao.listVehicles(companyId).stream().map(VehicleServiceBean::view).toList(),
                dao.listCases(companyId).stream().map(CompanyServiceBean::inspectionCase).toList());
    }

    /** El RUT uruguayo tiene 12 dígitos; se aceptan con espacios, puntos o guiones. */
    static String rut(String value) throws BusinessException {
        String digits = value == null ? "" : value.replaceAll("[\\s.-]", "");
        if (!digits.matches("\\d{12}")) {
            throw new BusinessException("El RUT tiene que tener 12 dígitos.");
        }
        return digits;
    }

    // Sin espacios de más; vacío queda null
    private static String limited(String value, String label, int max) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new BusinessException(label + " no puede tener más de " + max + " caracteres.");
        }
        return trimmed;
    }

    private static void requireOfficial(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.OFFICIAL) {
            throw new AccessDeniedException("Solo un funcionario puede gestionar las empresas de transporte.");
        }
    }

    static CompanyView view(Company company) {
        return new CompanyView(company.getId(), company.getRut(), company.getName(), company.getPublicName(),
                company.getRegistrationNumber(), company.getAddress());
    }

    private static CompanyDetailView.User user(CitizenProfile profile) {
        return new CompanyDetailView.User(profile.getId(), profile.getName(), profile.getNationalId(),
                profile.getRole() == null ? null : profile.getRole().name(), false);
    }

    private static CompanyDetailView.User pendingUser(UserAssignment assignment) {
        return new CompanyDetailView.User(null, assignment.getName(), assignment.getNationalId(),
                assignment.getRole().name(), true);
    }

    private static CompanyDetailView.Driver driver(Driver driver) {
        return new CompanyDetailView.Driver(driver.getId(), driver.getName(), driver.getNationalId());
    }

    private static CompanyDetailView.Case inspectionCase(InspectionCase inspectionCase) {
        return new CompanyDetailView.Case(inspectionCase.getId(), inspectionCase.getType().name(),
                inspectionCase.getStatus().name(),
                inspectionCase.getVehicle() == null ? null : inspectionCase.getVehicle().getLicensePlate(),
                inspectionCase.getDetectedAt());
    }
}
