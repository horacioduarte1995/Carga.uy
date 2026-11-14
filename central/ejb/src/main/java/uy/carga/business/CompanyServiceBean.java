package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.logging.Logger;
import uy.carga.business.dto.CompanyDetailView;
import uy.carga.business.dto.CompanyView;
import uy.carga.business.dto.PermitOverview;
import uy.carga.business.dto.PublicPermitView;
import uy.carga.business.dto.VehiclePermitView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.CompanyDaoLocal;

/**
 * El funcionario da de alta empresas transportistas y consulta su información de fiscalización
 * (letra, Funcionalidades Funcionarios, 2; RF-07), y fiscaliza los permisos y el estado de sus
 * vehículos (letra, Funcionalidades Funcionarios, 3; RF-08). La asociación de usuarios por
 * cédula está en UserAssignmentServiceBean.
 */
@Stateless
public class CompanyServiceBean implements CompanyServiceLocal {

    private static final Logger LOG = Logger.getLogger(CompanyServiceBean.class.getName());
    private static final ZoneId URUGUAY = ZoneId.of("America/Montevideo");
    /** RF-08: empresas por página en el panorama de permisos. */
    static final int PERMIT_PAGE_SIZE = 20;
    private static final int SEARCH_MAX = 100;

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
        LocalDate today = today();
        return new CompanyDetailView(view(company), users,
                dao.listDrivers(companyId).stream().map(CompanyServiceBean::driver).toList(),
                dao.listVehicles(companyId).stream().map(vehicle -> permit(vehicle, today)).toList(),
                dao.listCases(companyId).stream().map(CompanyServiceBean::inspectionCase).toList());
    }

    @Override
    public PermitOverview permitOverview(Actor actor, String search, int page) throws AccessDeniedException {
        return permitOverview(actor, search, page, today());
    }

    // La fecha aparte para que las pruebas no dependan del día en que corren
    PermitOverview permitOverview(Actor actor, String search, int page, LocalDate today)
            throws AccessDeniedException {
        requireOfficial(actor);
        String cleanSearch = search(search);
        int cleanPage = Math.max(page, 0);
        LocalDate expiringUntil = today.plusDays(PermitStatus.EXPIRING_DAYS);
        return new PermitOverview(dao.permitTotals(today, expiringUntil),
                dao.permitCounts(cleanSearch, today, expiringUntil, cleanPage * PERMIT_PAGE_SIZE, PERMIT_PAGE_SIZE),
                dao.countCompanies(cleanSearch), cleanPage, PERMIT_PAGE_SIZE);
    }

    // Vacía es sin búsqueda; larga se corta, que nadie escribe 100 letras para buscar una empresa
    private static String search(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.length() > SEARCH_MAX ? trimmed.substring(0, SEARCH_MAX) : trimmed;
    }

    @Override
    public PublicPermitView publicPermit(String query) throws BusinessException {
        return publicPermit(query, today());
    }

    // Sin actor: la consulta es pública. La fecha aparte para las pruebas.
    PublicPermitView publicPermit(String query, LocalDate today) throws BusinessException {
        String trimmed = query == null ? "" : query.trim();
        if (trimmed.isEmpty()) {
            throw new BusinessException("Indicá el RUT o el Nro. de empresa.");
        }
        Company company = findPublic(trimmed);
        if (company == null) {
            throw new BusinessException("No hay una empresa transportista con ese dato.");
        }
        List<VehiclePermitView> vehicles = dao.listVehicles(company.getId()).stream()
                .filter(vehicle -> vehicle.getCompany() != null && company.getId().equals(vehicle.getCompany().getId()))
                .map(vehicle -> permit(vehicle, today))
                .sorted(Comparator.comparing(VehiclePermitView::licensePlate,
                        Comparator.nullsLast(String.CASE_INSENSITIVE_ORDER)))
                .toList();
        boolean current = !vehicles.isEmpty() && vehicles.stream()
                .allMatch(vehicle -> inForce(vehicle.pncStatus()) && inForce(vehicle.itvStatus()));
        return new PublicPermitView(company.getRut(), company.getName(), company.getPublicName(),
                company.getRegistrationNumber(), current, vehicles);
    }

    private Company findPublic(String query) {
        String digits = query.replaceAll("[\\s.-]", "");
        Company byRut = digits.matches("\\d{12}") ? dao.findByRut(digits) : null;
        if (byRut != null) {
            return byRut;
        }
        return dao.findByRegistrationNumber(query);
    }

    private static boolean inForce(PermitStatus status) {
        return status == PermitStatus.VALID || status == PermitStatus.EXPIRING;
    }

    private static LocalDate today() {
        return LocalDate.now(URUGUAY);
    }

    static VehiclePermitView permit(Vehicle vehicle, LocalDate today) {
        Company company = vehicle.getCompany();
        return new VehiclePermitView(vehicle.getId(),
                company == null ? null : company.getId(),
                company == null ? null : displayName(company),
                vehicle.getLicensePlate(), vehicle.getBrand(), vehicle.getModel(), vehicle.getPncNumber(),
                vehicle.getPncValidUntil(), PermitStatus.of(vehicle.getPncValidUntil(), today),
                vehicle.getItvValidUntil(), PermitStatus.of(vehicle.getItvValidUntil(), today));
    }

    private static String displayName(Company company) {
        String publicName = company.getPublicName();
        return publicName == null || publicName.isBlank() ? company.getName() : publicName;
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
