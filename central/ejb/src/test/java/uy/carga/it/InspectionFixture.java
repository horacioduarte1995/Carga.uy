package uy.carga.it;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import jakarta.ejb.TransactionAttribute;
import jakarta.ejb.TransactionAttributeType;
import jakarta.persistence.EntityManager;
import jakarta.persistence.PersistenceContext;
import java.sql.Statement;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.hibernate.Session;
import uy.carga.business.Actor;
import uy.carga.business.InspectionServiceLocal;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.Company;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.InspectionException;
import uy.carga.domain.InspectionParameter;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;

/**
 * Arma casos para los tests. No usa el seed de desarrollo.
 */
@Stateless
public class InspectionFixture {

    public static final String FUNDAMENTO = "Fundamento de prueba suficiente.";
    public static final String DEFENSE = "Descargo de prueba de la empresa.";

    @PersistenceContext(unitName = "centralPersistenceUnit")
    private EntityManager em;

    @EJB
    private InspectionServiceLocal inspection;

    public void plazo(int dias) {
        InspectionParameter parameter = em.find(InspectionParameter.class, InspectionParameter.ID);
        if (parameter == null) {
            parameter = new InspectionParameter();
            parameter.setId(InspectionParameter.ID);
            parameter.setDefenseDeadlineDays(dias);
            em.persist(parameter);
        } else {
            parameter.setDefenseDeadlineDays(dias);
        }
        em.flush();
    }

    public Long company() {
        String sufijo = Long.toUnsignedString(System.nanoTime());
        Company company = new Company();
        company.setName("Empresa IT " + sufijo);
        company.setRut(clip("IT" + sufijo, 30));
        company.setRegistrationNumber(clip(sufijo, 50));
        em.persist(company);
        em.flush();
        return company.getId();
    }

    public BuiltCase inspectionCase(
            Long companyId, InspectionCaseStatus status, ViolationType type, LocalDate fecha) {
        Company company = em.find(Company.class, companyId);
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        vehicle.setLicensePlate(clip("T" + Long.toUnsignedString(System.nanoTime()), 20));
        vehicle.setBrand("Scania");
        vehicle.setModel("R 450");
        vehicle.setTareWeightKg(15_000d);
        vehicle.setLoadCapacityKg(25_000d);
        em.persist(vehicle);
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setCompany(company);
        inspectionCase.setVehicle(vehicle);
        inspectionCase.setStatus(status);
        inspectionCase.setType(type);
        inspectionCase.setNotificationDate(fecha);
        em.persist(inspectionCase);
        em.flush();
        return new BuiltCase(inspectionCase.getId(), inspectionCase.getVersion(), companyId);
    }

    public BuiltCase newCase(InspectionCaseStatus status, ViolationType type, LocalDate fecha) {
        return inspectionCase(company(), status, type, fecha);
    }

    public InspectionCaseStatus status(Long caseId) {
        return em.find(InspectionCase.class, caseId).getStatus();
    }

    public void rejectAuditInserts() {
        sql("""
                CREATE OR REPLACE FUNCTION fn_inspection_audit_falla_test()
                RETURNS trigger
                LANGUAGE plpgsql
                AS $$
                BEGIN
                    RAISE EXCEPTION 'falla forzada de auditoria';
                END;
                $$
                """);
        sql("DROP TRIGGER IF EXISTS trg_inspection_audit_falla_test ON inspection_audit");
        sql("""
                CREATE TRIGGER trg_inspection_audit_falla_test
                BEFORE INSERT ON inspection_audit
                FOR EACH ROW
                EXECUTE FUNCTION fn_inspection_audit_falla_test()
                """);
    }

    public void allowAuditInserts() {
        sql("DROP TRIGGER IF EXISTS trg_inspection_audit_falla_test ON inspection_audit");
    }

    public void updateAudit(Long auditId) {
        em.createNativeQuery("UPDATE inspection_audit SET grounds = 'alterado' WHERE id = :id")
                .setParameter("id", auditId)
                .executeUpdate();
    }

    public void deleteAudit(Long auditId) {
        em.createNativeQuery("DELETE FROM inspection_audit WHERE id = :id")
                .setParameter("id", auditId)
                .executeUpdate();
    }

    /**
     * Dos resoluciones a la vez, fuera de la transacción de este método.
     * Cada una abre la suya. Devuelve {@code OK} o el código de error.
     */
    @TransactionAttribute(TransactionAttributeType.NOT_SUPPORTED)
    public List<String> resolveConcurrently(Actor actor, Long caseId, Long version) {
        CountDownLatch listos = new CountDownLatch(2);
        ExecutorService executor = Executors.newFixedThreadPool(2);
        try {
            List<Future<String>> futuros = List.of(
                    executor.submit(() -> resolver(actor, caseId, version, listos)),
                    executor.submit(() -> resolver(actor, caseId, version, listos)));
            List<String> resultados = new ArrayList<>();
            for (Future<String> futuro : futuros) {
                resultados.add(futuro.get(15, TimeUnit.SECONDS));
            }
            return resultados;
        } catch (Exception ex) {
            throw new IllegalStateException("No terminó la resolución en paralelo.", ex);
        } finally {
            executor.shutdownNow();
        }
    }

    private String resolver(Actor actor, Long caseId, Long version, CountDownLatch listos) {
        listos.countDown();
        try {
            if (!listos.await(10, TimeUnit.SECONDS)) {
                return "TIMEOUT";
            }
            inspection.resolveCase(
                    actor, caseId, ResolutionDecision.CONFIRMAR, FUNDAMENTO, version);
            return "OK";
        } catch (InspectionException ex) {
            return ex.getCode().name();
        } catch (RuntimeException ex) {
            return ex.getClass().getSimpleName();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return "INTERRUPTED";
        }
    }

    private void sql(String sql) {
        Session session = em.unwrap(Session.class);
        session.doWork(connection -> {
            try (Statement statement = connection.createStatement()) {
                statement.execute(sql);
            }
        });
    }

    private static String clip(String valor, int maximo) {
        return valor.length() <= maximo ? valor : valor.substring(0, maximo);
    }
}
