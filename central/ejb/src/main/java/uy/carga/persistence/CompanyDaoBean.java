package uy.carga.persistence;

import jakarta.ejb.Stateless;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import jakarta.persistence.TypedQuery;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;
import uy.carga.business.dto.PermitOverview;
import uy.carga.domain.CitizenProfile;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.UserAssignment;
import uy.carga.domain.Vehicle;

@Stateless
public class CompanyDaoBean implements CompanyDaoLocal {

    // RF-08. Cada vehículo cuenta una vez, por su peor documento, con el criterio de PermitStatus:
    // sin fecha o vencido antes de hoy es un problema; si no, vence hasta expiringUntil, por vencer.
    // Con LEFT JOIN, una empresa sin vehículos trae una fila con v en null: cuenta cero.
    private static final String PROBLEM = "v.pncValidUntil IS NULL OR v.itvValidUntil IS NULL"
            + " OR v.pncValidUntil < :today OR v.itvValidUntil < :today";
    private static final String EXPIRING = "v.pncValidUntil <= :expiringUntil OR v.itvValidUntil <= :expiringUntil";
    private static final String WITH_PROBLEMS =
            "SUM(CASE WHEN v.id IS NULL THEN 0 WHEN " + PROBLEM + " THEN 1 ELSE 0 END)";
    private static final String EXPIRING_ONLY =
            "SUM(CASE WHEN v.id IS NULL THEN 0 WHEN " + PROBLEM + " THEN 0 WHEN " + EXPIRING + " THEN 1 ELSE 0 END)";
    // El nombre público si lo tiene; si no, la razón social
    private static final String DISPLAY_NAME = "COALESCE(NULLIF(TRIM(c.publicName), ''), c.name)";
    private static final String MATCHES = " WHERE LOWER(c.name) LIKE :text OR LOWER(c.publicName) LIKE :text"
            + " OR LOWER(c.registrationNumber) LIKE :text OR c.rut LIKE :compact"
            + " OR EXISTS (SELECT w.id FROM Vehicle w WHERE w.company = c"
            + " AND REPLACE(REPLACE(LOWER(w.licensePlate), ' ', ''), '-', '') LIKE :compact)";

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @Override
    public List<Company> list() {
        return em.createQuery("SELECT c FROM Company c ORDER BY c.name", Company.class).getResultList();
    }

    @Override
    public Company find(Long id) {
        return em.find(Company.class, id);
    }

    @Override
    public Company findByRut(String rut) {
        return em.createQuery("SELECT c FROM Company c WHERE c.rut = :rut", Company.class)
                .setParameter("rut", rut)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public Company findByRegistrationNumber(String registrationNumber) {
        return em.createQuery(
                        "SELECT c FROM Company c WHERE LOWER(c.registrationNumber) = LOWER(:number)", Company.class)
                .setParameter("number", registrationNumber)
                .getResultStream()
                .findFirst()
                .orElse(null);
    }

    @Override
    public Company save(Company company) {
        if (company.getId() == null) {
            em.persist(company);
            return company;
        }
        return em.merge(company);
    }

    @Override
    public List<CitizenProfile> listCitizens(Long companyId) {
        return em.createQuery("SELECT p FROM CitizenProfile p WHERE p.company.id = :companyId ORDER BY p.name",
                        CitizenProfile.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<UserAssignment> listPendingUsers(Long companyId) {
        return em.createQuery("SELECT a FROM UserAssignment a WHERE a.company.id = :companyId ORDER BY a.id",
                        UserAssignment.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Driver> listDrivers(Long companyId) {
        return em.createQuery("SELECT d FROM Driver d WHERE d.company.id = :companyId ORDER BY d.name", Driver.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<Vehicle> listVehicles(Long companyId) {
        return em.createQuery("SELECT v FROM Vehicle v WHERE v.company.id = :companyId ORDER BY v.licensePlate",
                        Vehicle.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }

    @Override
    public List<PermitOverview.CompanyRow> permitCounts(String search, LocalDate today, LocalDate expiringUntil,
                                                        int first, int max) {
        TypedQuery<Object[]> query = em.createQuery(
                        "SELECT c.id, " + DISPLAY_NAME + ", c.rut, COUNT(v.id), " + EXPIRING_ONLY + ", " + WITH_PROBLEMS
                                + " FROM Company c LEFT JOIN Vehicle v ON v.company = c"
                                + (search == null ? "" : MATCHES)
                                + " GROUP BY c.id, c.name, c.publicName, c.rut"
                                + " ORDER BY LOWER(" + DISPLAY_NAME + "), c.id",
                        Object[].class)
                .setParameter("today", today)
                .setParameter("expiringUntil", expiringUntil)
                .setFirstResult(first)
                .setMaxResults(max);
        searchParameters(query, search);
        return query.getResultList().stream()
                .map(row -> new PermitOverview.CompanyRow((Long) row[0], (String) row[1], (String) row[2],
                        PermitOverview.Counts.of(number(row[3]), number(row[4]), number(row[5]))))
                .toList();
    }

    @Override
    public long countCompanies(String search) {
        TypedQuery<Long> query = em.createQuery(
                "SELECT COUNT(c) FROM Company c" + (search == null ? "" : MATCHES), Long.class);
        searchParameters(query, search);
        return query.getSingleResult();
    }

    @Override
    public PermitOverview.Counts permitTotals(LocalDate today, LocalDate expiringUntil) {
        Object[] row = em.createQuery(
                        "SELECT COUNT(v.id), " + EXPIRING_ONLY + ", " + WITH_PROBLEMS + " FROM Vehicle v", Object[].class)
                .setParameter("today", today)
                .setParameter("expiringUntil", expiringUntil)
                .getSingleResult();
        return PermitOverview.Counts.of(number(row[0]), number(row[1]), number(row[2]));
    }

    // Nombre y Nro. de empresa contienen el texto; el RUT y las matrículas, sin espacios, puntos ni
    // guiones, así "stp1001" encuentra "STP 1001" y "21.000" un RUT
    private static void searchParameters(TypedQuery<?> query, String search) {
        if (search == null) {
            return;
        }
        String text = search.toLowerCase(Locale.ROOT);
        query.setParameter("text", "%" + text + "%");
        query.setParameter("compact", "%" + text.replaceAll("[\\s.-]", "") + "%");
    }

    // SUM no devuelve filas en null por el CASE, pero sobre una tabla vacía sí
    private static long number(Object value) {
        return value == null ? 0 : ((Number) value).longValue();
    }

    @Override
    public List<InspectionCase> listCases(Long companyId) {
        // Los más nuevos primero: el funcionario busca lo que acaba de pasar
        return em.createQuery("SELECT c FROM InspectionCase c WHERE c.company.id = :companyId ORDER BY c.id DESC",
                        InspectionCase.class)
                .setParameter("companyId", companyId)
                .getResultList();
    }
}
