package uy.carga.business;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.business.dto.AddressSearch;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Driver;
import uy.carga.domain.Waybill;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Locality;
import uy.carga.domain.Vehicle;

@Local
public interface WaybillServiceLocal {

    Waybill createWaybill(Long companyId, String user, CreateWaybillRequest request) throws BusinessException;

    Waybill assignVehicleAndDriver(Long waybillId, Long vehicleId, Long driverId) throws BusinessException;

    List<Waybill> listByCompany(Long companyId);

    Waybill get(Long waybillId) throws BusinessException;

    List<Industry> listIndustries();

    List<CargoType> listCargoTypes();

    List<Locality> listLocalities();

    AddressSearch searchAddresses(String localityName, String query) throws BusinessException;

    List<Vehicle> listAuthorizedVehicles(Long companyId, Long waybillId) throws BusinessException;

    List<Driver> listDrivers(Long companyId);
}
