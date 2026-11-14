package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;
import uy.carga.business.dto.Granularity;
import uy.carga.business.dto.ReportFile;
import uy.carga.business.dto.ReportFilter;
import uy.carga.business.dto.ReportSummary;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.Locality;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.CatalogDaoLocal;
import uy.carga.persistence.ReportDaoLocal;

/** La autorización por rol y cómo se arma el tablero, sin base: el DAO es uno falso. */
class ReportServiceBeanTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 11, 1);

    @Test
    void laAutoridadVeElReporteConLoQueDevuelveElDao() throws Exception {
        DaoFalso dao = new DaoFalso();
        ReportFilter filter = new ReportFilter(3L, "Montevideo", LocalDate.of(2026, 10, 1), LocalDate.of(2026, 10, 31));

        ReportSummary summary = servicio(dao).summary(autoridad(), filter, Granularity.WEEK, TODAY);

        assertSame(dao.enabled, summary.enabled());
        assertSame(dao.trips, summary.trips());
        assertSame(dao.volume, summary.volumeByIndustry());
        assertSame(dao.infractions, summary.infractions());
        assertEquals(List.of("enabled " + TODAY, "trips " + filter + " WEEK", "volume " + filter,
                "infractions " + filter), dao.calls);
    }

    @Test
    void soloLaAutoridadPuedeVerElReporte() {
        for (UserRole role : UserRole.values()) {
            if (role == UserRole.AUTHORITY) {
                continue;
            }
            DaoFalso dao = new DaoFalso();
            Actor actor = new Actor("usuario", role, role == UserRole.CITIZEN || role == UserRole.DRIVER ? 1L : null);

            AccessDeniedException error = assertThrows(AccessDeniedException.class,
                    () -> servicio(dao).summary(actor, ReportFilter.none(), Granularity.DAY, TODAY), role.name());

            assertEquals(ReportServiceBean.SOLO_AUTORIDAD, error.getMessage());
            // La autorización va antes de leer: el DAO no se toca
            assertTrue(dao.calls.isEmpty(), role.name());
        }
    }

    @Test
    void sinActorSeRechaza() {
        DaoFalso dao = new DaoFalso();

        assertThrows(AccessDeniedException.class,
                () -> servicio(dao).summary(null, ReportFilter.none(), Granularity.DAY, TODAY));
        assertTrue(dao.calls.isEmpty());
    }

    @Test
    void sinFiltroNiGranularidadSeUsaSinFiltrosYPorMes() throws Exception {
        DaoFalso dao = new DaoFalso();

        servicio(dao).summary(autoridad(), null, null, TODAY);

        ReportFilter none = ReportFilter.none();
        assertEquals(List.of("enabled " + TODAY, "trips " + none + " MONTH", "volume " + none,
                "infractions " + none), dao.calls);
    }

    @Test
    void unRangoInvertidoSeRechazaSinLeerNada() {
        DaoFalso dao = new DaoFalso();
        ReportFilter invertido = new ReportFilter(null, null, LocalDate.of(2026, 10, 31), LocalDate.of(2026, 10, 1));

        BusinessException error = assertThrows(BusinessException.class,
                () -> servicio(dao).summary(autoridad(), invertido, Granularity.DAY, TODAY));

        assertEquals(ReportServiceBean.RANGO_INVERTIDO, error.getMessage());
        assertTrue(dao.calls.isEmpty());
    }

    @Test
    void unRangoDeUnSoloDiaOConUnExtremoAbiertoEsValido() throws Exception {
        LocalDate day = LocalDate.of(2026, 10, 5);

        servicio(new DaoFalso()).summary(autoridad(), new ReportFilter(null, null, day, day), Granularity.DAY, TODAY);
        servicio(new DaoFalso()).summary(autoridad(), new ReportFilter(null, null, day, null), Granularity.DAY, TODAY);
        servicio(new DaoFalso()).summary(autoridad(), new ReportFilter(null, null, null, day), Granularity.DAY, TODAY);
    }

    // Quien no es autoridad no se entera de si el rango estaba bien
    @Test
    void laAutorizacionVaAntesQueLaValidacionDelRango() {
        ReportFilter invertido = new ReportFilter(null, null, LocalDate.of(2026, 10, 31), LocalDate.of(2026, 10, 1));

        assertThrows(AccessDeniedException.class, () -> servicio(new DaoFalso())
                .summary(new Actor("admin", UserRole.ADMIN, null), invertido, Granularity.DAY, TODAY));
    }

    // La exportación: misma autorización y validación que el tablero, y el documento sale del mismo resumen
    private static final LocalDateTime ISSUED_AT = LocalDateTime.of(2026, 11, 2, 15, 30);

    @Test
    void laAutoridadExportaUnCsvConElNombreYLaFechaDeEmision() throws Exception {
        DaoFalso dao = new DaoFalso();
        ReportFilter filter = new ReportFilter(3L, "Montevideo", null, null);

        ReportFile file = servicio(dao, new CatalogoFalso(3L, "Granos"))
                .export(autoridad(), filter, Granularity.MONTH, "csv", ISSUED_AT);

        assertEquals("indicadores-2026-11-02.csv", file.fileName());
        assertEquals("text/csv; charset=UTF-8", file.contentType());
        String text = new String(file.content(), 3, file.content().length - 3, StandardCharsets.UTF_8);
        assertEquals((byte) 0xEF, file.content()[0]);
        assertTrue(text.contains("Fecha de emisión;02/11/2026 15:30"), text);
        // El nombre del catálogo, no el id; y el departamento y la agrupación pedidos
        assertTrue(text.contains("Tipo de carga;Granos"), text);
        assertTrue(text.contains("Departamento;Montevideo"), text);
        assertTrue(text.contains("Agrupación de viajes;Mes"), text);
        // Lo que lee el exportador es lo que devuelve el DAO, leído con el filtro y el "hoy" de la emisión
        assertEquals(List.of("enabled " + ISSUED_AT.toLocalDate(), "trips " + filter + " MONTH", "volume " + filter,
                "infractions " + filter), dao.calls);
    }

    @Test
    void laAutoridadExportaUnPdf() throws Exception {
        ReportFile file = servicio(new DaoFalso()).export(autoridad(), null, null, "pdf", ISSUED_AT);

        assertEquals("indicadores-2026-11-02.pdf", file.fileName());
        assertEquals("application/pdf", file.contentType());
        assertEquals("%PDF-", new String(file.content(), 0, 5, StandardCharsets.ISO_8859_1));
    }

    @Test
    void elFormatoNoDistingueMayusculasNiEspacios() throws Exception {
        assertEquals("indicadores-2026-11-02.csv",
                servicio(new DaoFalso()).export(autoridad(), null, null, " CSV ", ISSUED_AT).fileName());
        assertEquals("indicadores-2026-11-02.pdf",
                servicio(new DaoFalso()).export(autoridad(), null, null, "Pdf", ISSUED_AT).fileName());
    }

    @Test
    void sinFormatoOConUnoDesconocidoSeRechazaSinLeerNada() {
        for (String format : new String[] {null, "", "  ", "xls", "csv;pdf"}) {
            DaoFalso dao = new DaoFalso();

            BusinessException error = assertThrows(BusinessException.class,
                    () -> servicio(dao).export(autoridad(), null, null, format, ISSUED_AT), String.valueOf(format));

            assertEquals(ReportServiceBean.FORMATO_INVALIDO, error.getMessage());
            assertTrue(dao.calls.isEmpty());
        }
    }

    @Test
    void soloLaAutoridadPuedeExportarYLaAutorizacionVaAntesQueElFormato() {
        for (UserRole role : UserRole.values()) {
            if (role == UserRole.AUTHORITY) {
                continue;
            }
            DaoFalso dao = new DaoFalso();
            CatalogoFalso catalog = new CatalogoFalso(3L, "Granos");
            Actor actor = new Actor("usuario", role, role == UserRole.CITIZEN || role == UserRole.DRIVER ? 1L : null);

            // Con un formato inválido: quien no es autoridad no se entera de si estaba bien
            AccessDeniedException error = assertThrows(AccessDeniedException.class, () -> servicio(dao, catalog)
                    .export(actor, new ReportFilter(3L, null, null, null), Granularity.DAY, "xls", ISSUED_AT),
                    role.name());

            assertEquals(ReportServiceBean.SOLO_AUTORIDAD, error.getMessage());
            assertTrue(dao.calls.isEmpty(), role.name());
            assertTrue(catalog.queried.isEmpty(), role.name());
        }
        assertThrows(AccessDeniedException.class,
                () -> servicio(new DaoFalso()).export(null, null, null, "csv", ISSUED_AT));
    }

    @Test
    void unRangoInvertidoSeRechazaAlExportarComoEnElTablero() {
        DaoFalso dao = new DaoFalso();
        ReportFilter invertido = new ReportFilter(null, null, LocalDate.of(2026, 10, 31), LocalDate.of(2026, 10, 1));

        BusinessException error = assertThrows(BusinessException.class,
                () -> servicio(dao).export(autoridad(), invertido, Granularity.DAY, "csv", ISSUED_AT));

        assertEquals(ReportServiceBean.RANGO_INVERTIDO, error.getMessage());
        assertTrue(dao.calls.isEmpty());
    }

    @Test
    void unaEmpresaInexistenteEnElListadoDeVehiculosEs400() {
        ReportFilter filter = new ReportFilter(null, null, null, null, null, 44L);

        BusinessException error = assertThrows(BusinessException.class,
                () -> servicio(new DaoFalso()).summary(autoridad(), filter, Granularity.MONTH, TODAY));

        assertEquals(ReportServiceBean.EMPRESA_INEXISTENTE, error.getMessage());
    }

    @Test
    void elListadoDeVehiculosSeAcotaSinCambiarLosTotales() throws Exception {
        ReportSummary summary = servicio(new DaoFalso(), new CatalogoFalso(7L, "Transportes A S.A."))
                .summary(autoridad(), new ReportFilter(null, null, null, null, null, 7L), Granularity.MONTH, TODAY);

        assertEquals(2, summary.enabled().companies());
        assertEquals(2, summary.enabled().vehicles());
        assertEquals(List.of("AAA 0001"),
                summary.enabled().vehicleRows().stream().map(ReportSummary.EnabledVehicle::licensePlate).toList());
    }

    @Test
    void losListadosSeExportanConLasFilasQueVeLaPantalla() throws Exception {
        ReportFile companies = servicio(new DaoFalso()).export(autoridad(), ReportFilter.none(), Granularity.MONTH,
                "csv", "companies", ISSUED_AT);
        String companiesCsv = new String(companies.content(), StandardCharsets.UTF_8);

        assertEquals("empresas-habilitadas-2026-11-02.csv", companies.fileName());
        assertTrue(companiesCsv.contains("Transportes A S.A."));
        assertFalse(companiesCsv.contains("Viajes finalizados"));

        ReportFile vehicles = servicio(new DaoFalso(), new CatalogoFalso(7L, "Transportes A S.A."))
                .export(autoridad(), new ReportFilter(null, null, null, null, null, 7L), Granularity.MONTH, "csv",
                        "vehicles", ISSUED_AT);
        String vehiclesCsv = new String(vehicles.content(), StandardCharsets.UTF_8);

        assertEquals("vehiculos-habilitados-2026-11-02.csv", vehicles.fileName());
        assertTrue(vehiclesCsv.contains("AAA 0001"));
        assertTrue(vehiclesCsv.contains("Empresa;Transportes A S.A."));
        assertFalse(vehiclesCsv.contains("BBB 0001"));
    }

    @Test
    void unTipoDeCargaQueNoExisteSeNombraPorSuId() throws Exception {
        CatalogoFalso catalog = new CatalogoFalso(3L, "Granos");

        ReportFile file = servicio(new DaoFalso(), catalog)
                .export(autoridad(), new ReportFilter(99L, null, null, null), Granularity.DAY, "csv", ISSUED_AT);

        assertEquals(List.of(99L), catalog.queried);
        assertTrue(new String(file.content(), StandardCharsets.UTF_8).contains("Tipo de carga;Tipo de carga N°99"));
    }

    @Test
    void sinFiltroDeCargaNoSeConsultaElCatalogo() throws Exception {
        CatalogoFalso catalog = new CatalogoFalso(3L, "Granos");

        ReportFile file = servicio(new DaoFalso(), catalog).export(autoridad(), null, null, "csv", ISSUED_AT);

        assertTrue(catalog.queried.isEmpty());
        assertTrue(new String(file.content(), StandardCharsets.UTF_8).contains("Tipo de carga;Todos"));
    }

    private static Actor autoridad() {
        return new Actor("autoridad", UserRole.AUTHORITY, null);
    }

    private static ReportServiceBean servicio(ReportDaoLocal dao) {
        return servicio(dao, new CatalogoFalso(null, null));
    }

    private static ReportServiceBean servicio(ReportDaoLocal dao, CatalogDaoLocal catalog) {
        try {
            ReportServiceBean bean = new ReportServiceBean();
            inject(bean, "reportDao", dao);
            inject(bean, "catalog", catalog);
            return bean;
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void inject(ReportServiceBean bean, String name, Object value) throws ReflectiveOperationException {
        Field field = ReportServiceBean.class.getDeclaredField(name);
        field.setAccessible(true);
        field.set(bean, value);
    }

    // Solo findCargoType: el resto del catálogo no lo usa el reporte. Anota qué ids se buscaron
    private static final class CatalogoFalso implements CatalogDaoLocal {

        private final List<Long> queried = new ArrayList<>();
        private final Long knownId;
        private final String knownName;

        CatalogoFalso(Long knownId, String knownName) {
            this.knownId = knownId;
            this.knownName = knownName;
        }

        @Override
        public CargoType findCargoType(Long id) {
            queried.add(id);
            if (!id.equals(knownId)) {
                return null;
            }
            CargoType cargoType = new CargoType();
            cargoType.setName(knownName);
            return cargoType;
        }

        @Override
        public Company findCompany(Long id) {
            if (id == null || !id.equals(knownId)) {
                return null;
            }
            Company company = new Company();
            company.setName(knownName);
            return company;
        }

        @Override
        public Company save(Company company) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Industry findIndustry(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Vehicle findVehicle(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Driver findDriver(Long id) {
            throw new UnsupportedOperationException();
        }

        @Override
        public Driver findDriverByNationalId(String nationalId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Industry> listIndustries() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<CargoType> listCargoTypes() {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Locality> listLocalities() {
            throw new UnsupportedOperationException();
        }

        @Override
        public Locality findLocalityByName(String name) {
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
        public List<Driver> listDriversByCompany(Long companyId) {
            throw new UnsupportedOperationException();
        }

        @Override
        public List<Company> listCompanies() {
            throw new UnsupportedOperationException();
        }
    }

    private static final class DaoFalso implements ReportDaoLocal {

        final List<String> calls = new ArrayList<>();
        final ReportSummary.EnabledTotals enabled = new ReportSummary.EnabledTotals(2, 2,
                List.of(new ReportSummary.EnabledCompany(7L, "Transportes A S.A.", 1),
                        new ReportSummary.EnabledCompany(8L, "Transportes B S.A.", 1)),
                List.of(new ReportSummary.EnabledVehicle(1L, 7L, "AAA 0001", "Transportes A S.A.", TODAY, TODAY),
                        new ReportSummary.EnabledVehicle(2L, 8L, "BBB 0001", "Transportes B S.A.", TODAY, TODAY)));
        final List<ReportSummary.TripsInPeriod> trips = List.of(new ReportSummary.TripsInPeriod(TODAY, 4));
        final List<ReportSummary.IndustryVolume> volume =
                List.of(new ReportSummary.IndustryVolume(1L, "Agropecuario", new BigDecimal("85.00")));
        final ReportSummary.InfractionBlock empty =
                new ReportSummary.InfractionBlock(List.of(), 0, 0, BigDecimal.ZERO.setScale(4));
        final ReportSummary.Infractions infractions = new ReportSummary.Infractions(empty, empty, empty);

        @Override
        public ReportSummary.EnabledTotals enabledTotals(LocalDate today) {
            return enabledTotals(today, null);
        }

        @Override
        public ReportSummary.EnabledTotals enabledTotals(LocalDate today, Long companyId) {
            calls.add("enabled " + today);
            if (companyId == null) {
                return enabled;
            }
            List<ReportSummary.EnabledVehicle> rows = enabled.vehicleRows().stream()
                    .filter(vehicle -> companyId.equals(vehicle.companyId()))
                    .toList();
            return new ReportSummary.EnabledTotals(enabled.companies(), enabled.vehicles(), enabled.companyRows(), rows);
        }

        @Override
        public List<ReportSummary.TripsInPeriod> tripsByPeriod(ReportFilter filter, Granularity granularity) {
            calls.add("trips " + filter + " " + granularity);
            return trips;
        }

        @Override
        public List<ReportSummary.IndustryVolume> volumeByIndustry(ReportFilter filter) {
            calls.add("volume " + filter);
            return volume;
        }

        @Override
        public ReportSummary.Infractions infractions(ReportFilter filter) {
            calls.add("infractions " + filter);
            return infractions;
        }
    }
}
