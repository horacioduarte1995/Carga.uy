package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.CaseSummary;
import uy.carga.business.dto.InboxPage;
import uy.carga.domain.Company;
import uy.carga.domain.InspectionCase;
import uy.carga.domain.InspectionCaseStatus;
import uy.carga.domain.InspectionErrorCode;
import uy.carga.domain.InspectionException;
import uy.carga.domain.ResolutionDecision;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.domain.ViolationType;
import uy.carga.domain.Waybill;
import uy.carga.persistence.InspectionAuditDaoLocal;
import uy.carga.persistence.InspectionCaseDaoLocal;
import uy.carga.persistence.InspectionParameterDaoLocal;
import uy.carga.persistence.ResolutionStamp;

/** Filtros, pestañas y autorización de la bandeja, sin base. */
class InspectionServiceBeanTest {

    private static final Actor FUNCIONARIO = new Actor("dev-funcionario", UserRole.OFFICIAL, null);
    private static final Actor CIUDADANO = new Actor("dev-ciudadano-a", UserRole.CITIZEN, 7L);

    @Test
    void elFuncionarioVeElNombreYLosContadoresSinLeerLaAuditoriaDeUnCasoAbierto() throws Exception {
        Casos casos = new Casos();
        casos.rows = List.of(caso(1, InspectionCaseStatus.DETECTADA, "Transportes del Litoral S.A.", "AAA 0001"));
        Auditoria auditoria = new Auditoria();

        InboxPage page = servicio(casos, auditoria).getInbox(FUNCIONARIO,
                new InboxCriteria(InboxTab.BANDEJA, ViolationType.EXCESO_CARGA, null, 7L));

        CaseSummary summary = page.getCases().get(0);
        assertEquals("Transportes del Litoral S.A.", summary.getCompanyName());
        assertEquals(7L, summary.getCompanyId());
        assertEquals("AAA 0001", summary.getLicensePlate());
        assertNull(summary.getResolvedBy());
        assertEquals(4, page.getBandeja());
        assertEquals(2, page.getResueltos());
        assertEquals(List.of(
                "list [DETECTADA, NOTIFICADA, EN_DESCARGO] EXCESO_CARGA 7",
                "count [DETECTADA, NOTIFICADA, EN_DESCARGO] EXCESO_CARGA 7",
                "count [CONFIRMADA, DESESTIMADA] EXCESO_CARGA 7"), casos.calls);
        assertTrue(auditoria.calls.isEmpty());
    }

    @Test
    void laResolucionEsLaUltimaDeLaAuditoria() throws Exception {
        Casos casos = new Casos();
        casos.rows = List.of(caso(4, InspectionCaseStatus.CONFIRMADA, "Transportes del Litoral S.A.", "AAA 0001"));
        Auditoria auditoria = new Auditoria();
        auditoria.stamps = List.of(
                new ResolutionStamp(4L, "ana", Instant.parse("2026-10-01T12:00:00Z")),
                new ResolutionStamp(4L, "beto", Instant.parse("2026-10-02T12:00:00Z")));

        CaseSummary summary = servicio(casos, auditoria)
                .getInbox(FUNCIONARIO, new InboxCriteria(InboxTab.RESUELTOS, null, null, null))
                .getCases().get(0);

        assertEquals("beto", summary.getResolvedBy());
        assertEquals(Instant.parse("2026-10-02T12:00:00Z"), summary.getResolvedAt());
        assertEquals(List.of("resolutions [4]"), auditoria.calls);
    }

    @Test
    void unNombreVacioQuedaNuloParaQueLaPantallaDigaSinEmpresa() throws Exception {
        Casos casos = new Casos();
        casos.rows = List.of(caso(2, InspectionCaseStatus.NOTIFICADA, "  ", "  "));

        CaseSummary summary = servicio(casos, new Auditoria())
                .getInbox(FUNCIONARIO, new InboxCriteria(null, null, null, null))
                .getCases().get(0);

        assertNull(summary.getCompanyName());
        assertNull(summary.getLicensePlate());
        assertEquals(7L, summary.getCompanyId());
    }

    @Test
    void unaEmpresaQueNoExisteEs400YNoSeLista() {
        Casos casos = new Casos();

        InspectionException error = assertThrows(InspectionException.class,
                () -> servicio(casos, new Auditoria()).getInbox(FUNCIONARIO,
                        new InboxCriteria(InboxTab.BANDEJA, null, null, 99L)));

        assertEquals(InspectionErrorCode.DATO_INVALIDO, error.getCode());
        assertEquals(InspectionServiceBean.EMPRESA_INEXISTENTE, error.getMessage());
        assertTrue(casos.calls.isEmpty());
    }

    @Test
    void unEstadoDeOtraPestanaEs400YNoSeLista() {
        Casos casos = new Casos();

        InspectionException error = assertThrows(InspectionException.class,
                () -> servicio(casos, new Auditoria()).getInbox(FUNCIONARIO,
                        new InboxCriteria(InboxTab.BANDEJA, null, InspectionCaseStatus.CONFIRMADA, null)));

        assertEquals(InspectionServiceBean.ESTADO_DE_OTRA_PESTANA, error.getMessage());
        assertTrue(casos.calls.isEmpty());
    }

    @Test
    void sinCriterioEsLaBandejaCompleta() throws Exception {
        Casos casos = new Casos();

        servicio(casos, new Auditoria()).getInbox(FUNCIONARIO, null);

        assertEquals("list [DETECTADA, NOTIFICADA, EN_DESCARGO] null null", casos.calls.get(0));
    }

    @Test
    void elListadoDeLaEmpresaTraeGuiaYPlazoCalculadoConElParametro() throws Exception {
        LocalDate hoy = LocalDate.now();
        Casos casos = new Casos();
        InspectionCase vigente = caso(1, InspectionCaseStatus.NOTIFICADA, "Transportes del Litoral S.A.", "AAA 0001");
        vigente.setNotificationDate(hoy);
        vigente.setWaybill(guia(15L));
        InspectionCase vencido = caso(2, InspectionCaseStatus.NOTIFICADA, "Transportes del Litoral S.A.", "BBB 0002");
        vencido.setNotificationDate(hoy.minusDays(11));
        InspectionCase enDescargo = caso(3, InspectionCaseStatus.EN_DESCARGO, "Transportes del Litoral S.A.", "CCC 0003");
        enDescargo.setNotificationDate(hoy);
        enDescargo.setWaybill(guia(16L));
        casos.rows = List.of(vigente, vencido, enDescargo);

        List<CaseSummary> listado = servicio(casos, new Auditoria()).listMyCases(CIUDADANO);

        assertEquals(List.of("company 7"), casos.calls);
        assertEquals(15L, listado.get(0).getWaybillId());
        assertEquals(hoy.plusDays(10), listado.get(0).getDeadlineDate());
        assertTrue(listado.get(0).isDeadlineOpen());
        assertEquals(hoy.minusDays(1), listado.get(1).getDeadlineDate());
        assertFalse(listado.get(1).isDeadlineOpen());
        assertFalse(listado.get(2).isDeadlineOpen());
        assertEquals(16L, listado.get(2).getWaybillId());
    }

    @Test
    void unCiudadanoSinEmpresaNoListaCasos() {
        Casos casos = new Casos();

        InspectionException error = assertThrows(InspectionException.class,
                () -> servicio(casos, new Auditoria()).listMyCases(new Actor("sin-empresa", UserRole.CITIZEN, null)));

        assertEquals(InspectionErrorCode.NO_AUTORIZADO, error.getCode());
        assertTrue(casos.calls.isEmpty());
    }

    @Test
    void unCiudadanoNoEntraALaBandeja() {
        Casos casos = new Casos();

        InspectionException error = assertThrows(InspectionException.class,
                () -> servicio(casos, new Auditoria()).getInbox(CIUDADANO, null));

        assertEquals(InspectionErrorCode.NO_AUTORIZADO, error.getCode());
        assertTrue(casos.calls.isEmpty());
    }

    @Test
    void unCasoYaResueltoNoSeVuelveAResolver() {
        Casos casos = new Casos();
        casos.found = caso(4, InspectionCaseStatus.CONFIRMADA, "Transportes del Litoral S.A.", "AAA 0001");
        Auditoria auditoria = new Auditoria();

        InspectionException error = assertThrows(InspectionException.class,
                () -> servicio(casos, auditoria).resolveCase(
                        FUNCIONARIO, 4L, ResolutionDecision.CONFIRMAR, "Fundamento de la prueba.", 1L));

        assertEquals(InspectionErrorCode.ESTADO_INVALIDO, error.getCode());
        assertTrue(auditoria.saved.isEmpty());
        assertEquals(List.of("find"), casos.calls);
    }

    private static InspectionServiceBean servicio(Casos casos, Auditoria auditoria) {
        try {
            InspectionServiceBean bean = new InspectionServiceBean();
            inject(bean, "caseDao", casos);
            inject(bean, "auditDao", auditoria);
            inject(bean, "catalog", new Catalogo(7L));
            inject(bean, "parameterDao", new Parametros());
            return bean;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void inject(InspectionServiceBean bean, String name, Object value) throws ReflectiveOperationException {
        Field field = InspectionServiceBean.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(bean, value);
    }

    private static InspectionCase caso(long id, InspectionCaseStatus status, String companyName, String plate) {
        Company company = new Company();
        company.setId(7L);
        company.setName(companyName);
        Vehicle vehicle = new Vehicle();
        vehicle.setId(3L);
        vehicle.setLicensePlate(plate);
        InspectionCase inspectionCase = new InspectionCase();
        inspectionCase.setId(id);
        inspectionCase.setType(ViolationType.EXCESO_CARGA);
        inspectionCase.setStatus(status);
        inspectionCase.setVersion(1L);
        inspectionCase.setCompany(company);
        inspectionCase.setVehicle(vehicle);
        return inspectionCase;
    }

    private static Waybill guia(long id) {
        Waybill waybill = new Waybill();
        waybill.setId(id);
        return waybill;
    }

    private static final class Casos implements InspectionCaseDaoLocal {

        final List<String> calls = new ArrayList<>();
        List<InspectionCase> rows = List.of();
        InspectionCase found;

        @Override
        public InspectionCase find(Long id) {
            calls.add("find");
            return found;
        }

        @Override
        public List<InspectionCase> listByCompany(Long companyId) {
            calls.add("company " + companyId);
            return rows;
        }

        @Override
        public List<InspectionCase> listByStatuses(List<InspectionCaseStatus> statuses) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<InspectionCase> listForInbox(List<InspectionCaseStatus> statuses, ViolationType type, Long companyId) {
            calls.add("list " + statuses + " " + type + " " + companyId);
            return rows;
        }

        @Override
        public long countForInbox(List<InspectionCaseStatus> statuses, ViolationType type, Long companyId) {
            calls.add("count " + statuses + " " + type + " " + companyId);
            return statuses.contains(InspectionCaseStatus.CONFIRMADA) ? 2 : 4;
        }
    }

    private static final class Auditoria implements InspectionAuditDaoLocal {

        final List<String> calls = new ArrayList<>();
        final List<uy.carga.domain.InspectionAudit> saved = new ArrayList<>();
        List<ResolutionStamp> stamps = List.of();

        @Override
        public uy.carga.domain.InspectionAudit save(uy.carga.domain.InspectionAudit audit) {
            saved.add(audit);
            return audit;
        }

        @Override
        public List<uy.carga.domain.InspectionAudit> listByCase(Long caseId) {
            return List.of();
        }

        @Override
        public List<ResolutionStamp> listResolutions(List<Long> caseIds) {
            calls.add("resolutions " + caseIds);
            return stamps;
        }
    }

    private static final class Parametros implements InspectionParameterDaoLocal {

        @Override
        public Integer defenseDeadlineDays() {
            return 10;
        }

        @Override
        public uy.carga.domain.InspectionParameter find() {
            throw new UnsupportedOperationException();
        }

        @Override
        public uy.carga.domain.InspectionParameter save(uy.carga.domain.InspectionParameter parameter) {
            throw new UnsupportedOperationException();
        }
    }

    private static final class Catalogo implements uy.carga.persistence.CatalogDaoLocal {

        private final Long knownId;

        Catalogo(Long knownId) {
            this.knownId = knownId;
        }

        @Override
        public Company findCompany(Long id) {
            if (id == null || !id.equals(knownId)) {
                return null;
            }
            Company company = new Company();
            company.setId(id);
            company.setName("Transportes del Litoral S.A.");
            return company;
        }

        @Override
        public Company save(Company company) {
            throw new UnsupportedOperationException();
        }

        @Override
        public uy.carga.domain.Industry findIndustry(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public uy.carga.domain.CargoType findCargoType(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Vehicle findVehicle(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public uy.carga.domain.Driver findDriver(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public uy.carga.domain.Driver findDriverByNationalId(String nationalId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<uy.carga.domain.Industry> listIndustries() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<uy.carga.domain.CargoType> listCargoTypes() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<uy.carga.domain.Locality> listLocalities() {
            throw new UnsupportedOperationException();
        }

        @Override
        public uy.carga.domain.Locality findLocalityByName(String name) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Vehicle> listVehiclesByCompany(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Vehicle findByLicensePlate(String licensePlate) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Vehicle save(Vehicle vehicle) {
            throw new UnsupportedOperationException();
        }

        @Override
        public void delete(Vehicle vehicle) {
            throw new UnsupportedOperationException();
        }

        @Override
        public boolean isInUse(Long vehicleId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<uy.carga.domain.Driver> listDriversByCompany(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Company> listCompanies() {
            throw new UnsupportedOperationException();
        }
    }
}
