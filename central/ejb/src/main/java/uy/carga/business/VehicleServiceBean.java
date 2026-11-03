package uy.carga.business;

import jakarta.ejb.EJB;
import jakarta.ejb.Stateless;
import java.util.List;
import uy.carga.business.dto.VehicleData;
import uy.carga.business.dto.VehicleView;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Company;
import uy.carga.domain.UserRole;
import uy.carga.domain.Vehicle;
import uy.carga.persistence.CatalogDaoLocal;

@Stateless
public class VehicleServiceBean implements VehicleServiceLocal {

    public static final String NOT_FOUND = "Vehiculo no encontrado.";

    @EJB
    private CatalogDaoLocal catalogDao;

    @Override
    public List<VehicleView> list(Actor actor) throws AccessDeniedException {
        requireCitizen(actor);
        return catalogDao.listVehiclesByCompany(actor.getCompanyId()).stream().map(VehicleServiceBean::view).toList();
    }

    @Override
    public VehicleView get(Actor actor, Long id) throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        return view(owned(actor, id));
    }

    @Override
    public VehicleView create(Actor actor, VehicleData data) throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        Company company = catalogDao.findCompany(actor.getCompanyId());
        if (company == null) {
            throw new BusinessException("Empresa no encontrada.");
        }
        Vehicle vehicle = new Vehicle();
        vehicle.setCompany(company);
        apply(vehicle, data, null);
        return view(catalogDao.save(vehicle));
    }

    @Override
    public VehicleView update(Actor actor, Long id, VehicleData data) throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        Vehicle vehicle = owned(actor, id);
        apply(vehicle, data, id);
        return view(catalogDao.save(vehicle));
    }

    @Override
    public void delete(Actor actor, Long id) throws AccessDeniedException, BusinessException {
        requireCitizen(actor);
        Vehicle vehicle = owned(actor, id);
        if (catalogDao.isInUse(id)) {
            throw new BusinessException("El vehiculo tiene guias o casos y no se puede dar de baja.");
        }
        catalogDao.delete(vehicle);
    }

    private Vehicle owned(Actor actor, Long id) throws BusinessException {
        Vehicle vehicle = id == null ? null : catalogDao.findVehicle(id);
        if (vehicle == null || vehicle.getCompany() == null
                || !actor.getCompanyId().equals(vehicle.getCompany().getId())) {
            throw new BusinessException(NOT_FOUND);
        }
        return vehicle;
    }

    private void apply(Vehicle vehicle, VehicleData data, Long currentId) throws BusinessException {
        if (data == null) {
            throw new BusinessException("Datos del vehiculo requeridos.");
        }
        String plate = required(data.getLicensePlate(), "Matricula obligatoria.", 20);
        String brand = required(data.getBrand(), "Marca obligatoria.", 100);
        String model = required(data.getModel(), "Modelo obligatorio.", 100);
        if (data.getTareWeightKg() == null || data.getTareWeightKg() <= 0) {
            throw new BusinessException("El peso del vehiculo debe ser mayor a cero.");
        }
        if (data.getLoadCapacityKg() == null || data.getLoadCapacityKg() <= 0) {
            throw new BusinessException("La capacidad de carga debe ser mayor a cero.");
        }
        Vehicle samePlate = catalogDao.findByLicensePlate(plate);
        if (samePlate != null && (currentId == null || !currentId.equals(samePlate.getId()))) {
            throw new BusinessException("Ya existe un vehiculo con esa matricula.");
        }
        vehicle.setLicensePlate(plate);
        vehicle.setBrand(brand);
        vehicle.setModel(model);
        vehicle.setTareWeightKg(data.getTareWeightKg());
        vehicle.setLoadCapacityKg(data.getLoadCapacityKg());
        vehicle.setConfiguration(optional(data.getConfiguration(), 100, "La configuracion supera los 100 caracteres."));
        vehicle.setPncNumber(optional(data.getPncNumber(), 50, "El numero de permiso supera los 50 caracteres."));
        vehicle.setPncValidUntil(data.getPncValidUntil());
        vehicle.setItvValidUntil(data.getItvValidUntil());
    }

    private static void requireCitizen(Actor actor) throws AccessDeniedException {
        if (actor == null || actor.getRole() != UserRole.CITIZEN || actor.getCompanyId() == null) {
            throw new AccessDeniedException("Solo el ciudadano responsable de la empresa puede gestionar vehiculos.");
        }
    }

    private static String required(String value, String message, int max) throws BusinessException {
        if (value == null || value.isBlank()) {
            throw new BusinessException(message);
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new BusinessException(message);
        }
        return trimmed;
    }

    private static String optional(String value, int max, String tooLong) throws BusinessException {
        if (value == null || value.isBlank()) {
            return null;
        }
        String trimmed = value.trim();
        if (trimmed.length() > max) {
            throw new BusinessException(tooLong);
        }
        return trimmed;
    }

    static VehicleView view(Vehicle vehicle) {
        return new VehicleView(
                vehicle.getId(),
                vehicle.getCompany() == null ? null : vehicle.getCompany().getId(),
                vehicle.getLicensePlate(),
                vehicle.getBrand(),
                vehicle.getModel(),
                vehicle.getTareWeightKg(),
                vehicle.getLoadCapacityKg(),
                vehicle.getConfiguration(),
                vehicle.getPncNumber(),
                vehicle.getPncValidUntil(),
                vehicle.getItvValidUntil());
    }
}
