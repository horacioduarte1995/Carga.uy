package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Driver;
import uy.carga.domain.Company;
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

    @Override
    public Waybill createWaybill(Long companyId, String user, CreateWaybillRequest request) throws BusinessException {
        validateRequest(request);

        Company company = catalogDao.findCompany(companyId);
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

        // Origen y destino siguen viajando como nombres, pero tienen que ser del catálogo: sus
        // coordenadas son las que usa la regla de desvío de ruta (CUC-02)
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
        waybill.setOrigin(origin.getName());
        waybill.setOriginLocality(origin);
        waybill.setDestination(destination.getName());
        waybill.setDestinationLocality(destination);
        waybill.setStatus(WaybillStatus.PENDING_ASSIGNMENT);
        waybill.setVersion(0);
        waybill.setCreatedBy(user);
        waybill.setCreatedAt(LocalDateTime.now());

        return waybillDao.save(waybill);
    }

    @Override
    public Waybill assignVehicleAndDriver(Long waybillId, Long vehicleId, Long driverId) throws BusinessException {
        Waybill waybill = waybillDao.find(waybillId);
        if (waybill == null) {
            throw new BusinessException("Guia no encontrada.");
        }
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

        // Mock: en el futuro aqui se notifica al componente movil del chofer.
        return waybillDao.update(waybill);
    }

    @Override
    public List<Waybill> listByCompany(Long companyId) {
        return waybillDao.listByCompany(companyId);
    }

    @Override
    public Waybill get(Long waybillId) throws BusinessException {
        Waybill waybill = waybillDao.find(waybillId);
        if (waybill == null) {
            throw new BusinessException("Guia no encontrada.");
        }
        return waybill;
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
    public List<Vehicle> listAuthorizedVehicles(Long companyId, Long waybillId) throws BusinessException {
        Waybill waybill = get(waybillId);
        return catalogDao.listVehiclesByCompany(companyId).stream()
                .filter(v -> v.isAuthorizedOn(waybill.getTripDate()))
                .toList();
    }

    @Override
    public List<Driver> listDrivers(Long companyId) {
        return catalogDao.listDriversByCompany(companyId);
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
    }
}
