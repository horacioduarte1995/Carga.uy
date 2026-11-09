package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import uy.carga.business.dto.AddressMatch;
import uy.carga.business.dto.AddressSearch;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.integration.route.PlaceGeocoder;
import uy.carga.domain.Driver;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.domain.WaybillStatus;
import uy.carga.domain.Waybill;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.CatalogDaoLocal;
import uy.carga.persistence.WaybillDaoLocal;

@Stateless
public class WaybillServiceBean implements WaybillServiceLocal, WaybillServiceRemote {

    @EJB
    private WaybillDaoLocal waybillDao;

    @EJB
    private CatalogDaoLocal catalogDao;

    @EJB
    private WaybillRouteBean routes;

    @EJB
    private PlaceGeocoder geocoder;

    public static final String NOT_FOUND = "Guia no encontrada.";
    public static final String MAP_DOWN = "No se pudo consultar el mapa. Probá de nuevo en unos segundos.";

    @Override
    public Waybill createWaybill(Actor actor, String createdBy, CreateWaybillRequest request)
            throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        validateRequest(request);

        Company company = catalogDao.findCompany(actor.getCompanyId());
        if (company == null) {
            throw new BusinessException("Empresa no encontrada.");
        }

        Industry industry = catalogDao.findIndustry(request.getIndustryId());
        if (industry == null) {
            throw new BusinessException("Rubro inexistente en el catalogo.");
        }

        CargoType cargoType = catalogDao.findCargoType(request.getCargoTypeId());
        if (cargoType == null) {
            throw new BusinessException("Tipo de carga inexistente en el catalogo.");
        }

        // Origen y destino se eligen del catálogo. Las coordenadas las pide Nominatim; si no
        // responde, la Guía se crea igual (RNF-03).
        Locality origin = catalogDao.findLocalityByName(request.getOrigin());
        if (origin == null) {
            throw new BusinessException("El origen tiene que ser una localidad del catalogo.");
        }
        Locality destination = catalogDao.findLocalityByName(request.getDestination());
        if (destination == null) {
            throw new BusinessException("El destino tiene que ser una localidad del catalogo.");
        }

        Waybill waybill = new Waybill();
        waybill.setCompany(company);
        waybill.setIndustry(industry);
        waybill.setCargoType(cargoType);
        waybill.setVolume(request.getVolume());
        waybill.setTripDate(request.getTripDate());
        waybill.setOrigin(request.getOrigin().trim());
        waybill.setOriginAddress(request.getOriginAddress().trim());
        waybill.setOriginLocality(origin);
        waybill.setDestination(request.getDestination().trim());
        waybill.setDestinationAddress(request.getDestinationAddress().trim());
        waybill.setDestinationLocality(destination);
        waybill.setStatus(WaybillStatus.PENDING_ASSIGNMENT);
        waybill.setVersion(0);
        waybill.setCreatedBy(createdBy);
        waybill.setCreatedAt(LocalDateTime.now());
        applyConfirmed(waybill, request.getOriginLatitude(), request.getOriginLongitude(), true);
        applyConfirmed(waybill, request.getDestinationLatitude(), request.getDestinationLongitude(), false);
        routes.geocodeForCreate(waybill);

        return waybillDao.save(waybill);
    }

    @Override
    public Waybill assignVehicleAndDriver(Actor actor, Long waybillId, Long vehicleId, Long driverId)
            throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        Waybill waybill = owned(actor, waybillId);
        if (waybill.getStatus() != WaybillStatus.PENDING_ASSIGNMENT) {
            throw new BusinessException("La guia no esta pendiente de asignacion.");
        }

        Vehicle vehicle = catalogDao.findVehicle(vehicleId);
        if (vehicle == null || !vehicle.getCompany().getId().equals(waybill.getCompany().getId())) {
            throw new BusinessException("Vehiculo no pertenece a la empresa de la guia.");
        }
        if (!vehicle.isAuthorizedOn(waybill.getTripDate())) {
            throw new BusinessException("El vehiculo no tiene PNC e ITV vigentes a la fecha del viaje.");
        }

        Driver driver = catalogDao.findDriver(driverId);
        if (driver == null || !driver.getCompany().getId().equals(waybill.getCompany().getId())) {
            throw new BusinessException("Chofer no pertenece a la empresa de la guia.");
        }

        waybill.setVehicle(vehicle);
        waybill.setDriver(driver);
        waybill.setStatus(WaybillStatus.ASSIGNED);
        waybill.changedFromFrontOffice();
        // La ruta por peso recién se puede calcular con el vehículo asignado. Si GraphHopper
        // falla, la asignación queda hecha y el aviso queda en la Guía.
        routes.plan(waybill);

        // Mock: en el futuro aqui se notifica al componente movil del chofer.
        return waybillDao.update(waybill);
    }

    @Override
    public List<Waybill> listByCompany(Actor actor) throws AccessDeniedException {
        requireCitizen(actor);
        return waybillDao.listByCompany(actor.getCompanyId());
    }

    @Override
    public Waybill get(Actor actor, Long waybillId) throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        return owned(actor, waybillId);
    }

    @Override
    public List<Industry> listIndustries() {
        return catalogDao.listIndustries();
    }

    @Override
    public List<CargoType> listCargoTypes() {
        return catalogDao.listCargoTypes();
    }

    @Override
    public List<Locality> listLocalities() {
        return catalogDao.listLocalities();
    }

    @Override
    public AddressSearch searchAddresses(String localityName, String query) throws BusinessException {
        if (localityName == null || localityName.isBlank()) {
            throw new BusinessException("Elegí la localidad antes de buscar la dirección.");
        }
        if (query == null || query.trim().length() < 3) {
            throw new BusinessException("Escribí al menos 3 caracteres de la dirección.");
        }
        if (query.trim().length() > 200) {
            throw new BusinessException("La dirección admite hasta 200 caracteres.");
        }
        Locality locality = catalogDao.findLocalityByName(localityName.trim());
        if (locality == null) {
            throw new BusinessException("La localidad tiene que ser una del catalogo.");
        }
        PlaceGeocoder.Suggestions suggestions = geocoder.suggest(query.trim(), localityName.trim(), locality.getDepartment());
        if (suggestions.status() == PlaceGeocoder.Status.UNAVAILABLE) {
            return new AddressSearch(false, List.of());
        }
        List<AddressMatch> matches = suggestions.hits().stream()
                .map(hit -> new AddressMatch(hit.label(), hit.latitude(), hit.longitude()))
                .toList();
        return new AddressSearch(true, matches);
    }

    /** El punto que eligió en la lista, si cae en Uruguay. Si no, Nominatim lo resuelve al guardar. */
    private static void applyConfirmed(Waybill waybill, Double latitude, Double longitude, boolean origin) {
        if (latitude == null || longitude == null) {
            return;
        }
        if (latitude < -35.5 || latitude > -30.0 || longitude < -58.6 || longitude > -53.0) {
            return;
        }
        if (origin) {
            waybill.setOriginLatitude(latitude);
            waybill.setOriginLongitude(longitude);
        } else {
            waybill.setDestinationLatitude(latitude);
            waybill.setDestinationLongitude(longitude);
        }
    }

    @Override
    public List<Vehicle> listAuthorizedVehicles(Actor actor, Long waybillId)
            throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        Waybill waybill = owned(actor, waybillId);
        return catalogDao.listVehiclesByCompany(actor.getCompanyId()).stream()
                .filter(v -> v.isAuthorizedOn(waybill.getTripDate()))
                .toList();
    }

    @Override
    public List<Driver> listDrivers(Actor actor) throws AccessDeniedException {
        requireCitizen(actor);
        return catalogDao.listDriversByCompany(actor.getCompanyId());
    }

    /** Una guía de otra empresa se responde como inexistente, igual que un id que no está. */
    private Waybill owned(Actor actor, Long id) throws BusinessException {
        Waybill waybill = id == null ? null : waybillDao.find(id);
        if (waybill == null || waybill.getCompany() == null
                || !actor.getCompanyId().equals(waybill.getCompany().getId())) {
            throw new BusinessException(NOT_FOUND);
        }
        return waybill;
    }

    private static void requireCitizen(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.CITIZEN || actor.getCompanyId() == null) {
            throw new AccessDeniedException("Solo el ciudadano responsable de la empresa puede gestionar guias.");
        }
    }

    private void validateRequest(CreateWaybillRequest request) throws BusinessException {
        if (request == null) {
            throw new BusinessException("Datos de la guia requeridos.");
        }
        if (request.getIndustryId() == null) {
            throw new BusinessException("Rubro obligatorio.");
        }
        if (request.getCargoTypeId() == null) {
            throw new BusinessException("Tipo de carga obligatorio.");
        }
        if (request.getVolume() == null || request.getVolume().compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException("El volumen debe ser mayor a cero.");
        }
        if (request.getTripDate() == null) {
            throw new BusinessException("Fecha del viaje obligatoria.");
        }
        if (request.getTripDate().isBefore(LocalDate.now())) {
            throw new BusinessException("La fecha del viaje no puede ser anterior a hoy.");
        }
        if (request.getOrigin() == null || request.getOrigin().isBlank()) {
            throw new BusinessException("Origen obligatorio.");
        }
        if (request.getDestination() == null || request.getDestination().isBlank()) {
            throw new BusinessException("Destino obligatorio.");
        }
        if (request.getOriginAddress() == null || request.getOriginAddress().isBlank()) {
            throw new BusinessException("La dirección de origen es obligatoria.");
        }
        if (request.getDestinationAddress() == null || request.getDestinationAddress().isBlank()) {
            throw new BusinessException("La dirección de destino es obligatoria.");
        }
        if (request.getOriginAddress().trim().length() > 200 || request.getDestinationAddress().trim().length() > 200) {
            throw new BusinessException("La dirección admite hasta 200 caracteres.");
        }
    }
}
