package uy.carga.business;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.lang.reflect.Field;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.locationtech.jts.geom.LineString;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.UserRole;
import uy.carga.domain.CargoType;
import uy.carga.domain.Company;
import uy.carga.domain.Driver;
import uy.carga.domain.Industry;
import uy.carga.domain.Locality;
import uy.carga.domain.TripEventType;
import uy.carga.domain.Vehicle;
import uy.carga.domain.Waybill;
import uy.carga.domain.WaybillStatus;
import uy.carga.integration.route.PlaceGeocoder;
import uy.carga.integration.route.PlannedRouteClient;
import uy.carga.persistence.CatalogDaoLocal;
import uy.carga.persistence.WaybillDaoLocal;

/**
 * La versión de la guía sube solo cuando la cambia el frontoffice.
 * Aplicar un evento del chofer no la toca.
 */
class WaybillFrontOfficeVersionTest {

    private static final Long COMPANY_ID = 1L;

    @Test
    void aNewWaybillStartsAtVersionZero() throws Exception {
        Waybill saved = service().createWaybill(citizen(), "Ana", request());
        assertEquals(0, saved.getVersion());
    }

    // Origen y destino salen del catálogo de localidades: sus coordenadas las usa el desvío de ruta
    @Test
    void theWaybillKeepsTheLocalitiesOfTheCatalog() throws Exception {
        Waybill saved = service().createWaybill(citizen(), "Ana", request());

        assertEquals("Montevideo", saved.getOriginLocality().getName());
        assertEquals("Paysandu", saved.getDestinationLocality().getName());
    }

    @Test
    void anOriginOutsideTheCatalogIsRejected() {
        CreateWaybillRequest request = request();
        request.setOrigin("Atlántida");

        BusinessException error = assertThrows(BusinessException.class,
                () -> service().createWaybill(citizen(), "Ana", request));
        assertEquals("El origen tiene que ser una localidad del catalogo.", error.getMessage());
    }

    @Test
    void assigningTheDriverBumpsTheVersion() throws Exception {
        Waybill waybill = new Waybill();
        waybill.setStatus(WaybillStatus.PENDING_ASSIGNMENT);
        waybill.setCompany(company());
        waybill.setTripDate(LocalDate.now().plusDays(1));

        Waybill updated = service(waybill).assignVehicleAndDriver(citizen(), 10L, 20L, 30L);

        assertEquals(WaybillStatus.ASSIGNED, updated.getStatus());
        assertEquals(1, updated.getVersion());
    }

    @Test
    void assigningLeavesTheRouteForLater() throws Exception {
        Waybill waybill = new Waybill();
        waybill.setStatus(WaybillStatus.PENDING_ASSIGNMENT);
        waybill.setCompany(company());
        waybill.setTripDate(LocalDate.now().plusDays(1));
        waybill.setOriginLatitude(-34.9);
        waybill.setOriginLongitude(-56.2);
        waybill.setDestinationLatitude(-32.3);
        waybill.setDestinationLongitude(-58.1);

        WaybillServiceBean service = service(waybill);
        WaybillRouteBean routes = new WaybillRouteBean();
        set(routes, "routes", new PlannedRouteClient() {
            @Override
            public Optional<LineString> route(double originLat, double originLon, double destinationLat,
                                               double destinationLon, double weightKg) {
                throw new AssertionError("la asignación no calcula la ruta");
            }
        });
        set(service, "routes", routes);

        Waybill updated = service.assignVehicleAndDriver(citizen(), 10L, 20L, 30L);

        assertEquals(WaybillStatus.ASSIGNED, updated.getStatus());
        assertNull(updated.getPlannedRoute());
    }

    @Test
    void applyingATripEventDoesNotBumpTheVersion() throws BusinessException {
        Waybill waybill = new Waybill();
        waybill.setVersion(1);
        waybill.setStatus(WaybillStatus.ASSIGNED);

        WaybillStatus next = TripEventRules.nextStatus(waybill.getStatus(), TripEventType.TRIP_STARTED);

        assertEquals(WaybillStatus.IN_PROGRESS, next);
        assertEquals(1, waybill.getVersion());
    }

    private static WaybillServiceBean service() throws Exception {
        return service(null);
    }

    private static WaybillServiceBean service(Waybill stored) throws Exception {
        WaybillDaoLocal waybills = new WaybillDaoLocal() {
            @Override
            public Waybill save(Waybill waybill) {
                return waybill;
            }

            @Override
            public Waybill update(Waybill waybill) {
                return waybill;
            }

            @Override
            public Waybill find(Long id) {
                return stored;
            }

            @Override
            public List<Waybill> listByCompany(Long companyId) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<Waybill> listAssignedToDriver(Long driverId) {
                throw new UnsupportedOperationException();
            }

            @Override
            public List<Waybill> pendingGeocodes() {
                return List.of();
            }

            @Override
            public List<Waybill> pendingRoutes() {
                return List.of();
            }
        };
        CatalogDaoLocal catalog = new CatalogDaoLocal() {
            @Override
            public Company findCompany(Long id) {
                return COMPANY_ID.equals(id) ? company() : null;
            }

            @Override
            public Company save(Company company) {
                throw new UnsupportedOperationException();
            }

            @Override
            public Industry findIndustry(Long id) {
                Industry industry = new Industry();
                industry.setId(id);
                return industry;
            }

            @Override
            public CargoType findCargoType(Long id) {
                CargoType cargoType = new CargoType();
                cargoType.setId(id);
                return cargoType;
            }

            @Override
            public Locality findLocalityByName(String name) {
                if (name.equals("Atlántida")) {
                    // No está en el catálogo
                    return null;
                }
                Locality locality = new Locality();
                locality.setName(name);
                return locality;
            }

            @Override
            public List<Locality> listLocalities() {
                throw new UnsupportedOperationException();
            }

            @Override
            public Vehicle findVehicle(Long id) {
                Vehicle vehicle = new Vehicle();
                vehicle.setId(id);
                vehicle.setCompany(company());
                vehicle.setPncValidUntil(LocalDate.now().plusYears(1));
                vehicle.setItvValidUntil(LocalDate.now().plusYears(1));
                return vehicle;
            }

            @Override
            public Driver findDriver(Long id) {
                Driver driver = new Driver();
                driver.setId(id);
                driver.setCompany(company());
                return driver;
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
        };
        WaybillRouteBean routes = new WaybillRouteBean();
        set(routes, "geocoder", new PlaceGeocoder() {
            @Override
            public PlaceGeocoder.Outcome locate(String address, String name, String department) {
                return PlaceGeocoder.Outcome.unavailable();
            }
        });
        set(routes, "routes", new PlannedRouteClient() {
        });
        set(routes, "waybillDao", waybills);
        WaybillServiceBean service = new WaybillServiceBean();
        set(service, "waybillDao", waybills);
        set(service, "catalogDao", catalog);
        set(service, "routes", routes);
        return service;
    }

    private static CreateWaybillRequest request() {
        CreateWaybillRequest request = new CreateWaybillRequest();
        request.setIndustryId(2L);
        request.setCargoTypeId(3L);
        request.setVolume(new BigDecimal("10"));
        request.setTripDate(LocalDate.now().plusDays(1));
        request.setOrigin("Montevideo");
        request.setDestination("Paysandu");
        request.setOriginAddress("Rambla 25 de Agosto 123");
        request.setDestinationAddress("18 de Julio 500");
        return request;
    }

    private static Actor citizen() {
        return new Actor("ana", UserRole.CITIZEN, COMPANY_ID);
    }

    private static Company company() {
        Company company = new Company();
        company.setId(COMPANY_ID);
        return company;
    }

    private static void set(Object target, String name, Object value) throws ReflectiveOperationException {
        Field field = target.getClass().getDeclaredField(name);
        field.setAccessible(true);
        field.set(target, value);
    }
}
