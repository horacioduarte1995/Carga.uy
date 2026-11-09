package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.AddressSearch;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Driver;
import uy.carga.domain.Waybill;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;

/**
 * Guías de la empresa del ciudadano. El rol y la empresa se controlan en el servicio
 * (AC017, AD-05): el REST, las pantallas y el EJB remoto pasan por los mismos métodos.
 */
@Local
public interface WaybillServiceLocal {

    Waybill createWaybill(Actor actor, String createdBy, CreateWaybillRequest request)
            throws AccessDeniedException, BusinessException;

    Waybill assignVehicleAndDriver(Actor actor, Long waybillId, Long vehicleId, Long driverId)
            throws AccessDeniedException, BusinessException;

    List<Waybill> listByCompany(Actor actor) throws AccessDeniedException;

    Waybill get(Actor actor, Long waybillId) throws AccessDeniedException, BusinessException;

    List<Industry> listIndustries();

    List<CargoType> listCargoTypes();

    List<Locality> listLocalities();

    AddressSearch searchAddresses(String localityName, String query) throws BusinessException;

    List<Vehicle> listAuthorizedVehicles(Actor actor, Long waybillId)
            throws AccessDeniedException, BusinessException;

    List<Driver> listDrivers(Actor actor) throws AccessDeniedException;
}
