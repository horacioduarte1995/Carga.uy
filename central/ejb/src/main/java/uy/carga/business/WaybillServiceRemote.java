package uy.carga.business;

import jakarta.ejb.Remote;
import java.util.List;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Driver;
import uy.carga.domain.Waybill;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Vehicle;

@Remote
public interface WaybillServiceRemote {

    Waybill createWaybill(Long companyId, String user, CreateWaybillRequest request) throws BusinessException;

    Waybill assignVehicleAndDriver(Long waybillId, Long vehicleId, Long driverId) throws BusinessException;

    List<Waybill> listByCompany(Long companyId);

    Waybill get(Long waybillId) throws BusinessException;

    List<Industry> listIndustries();

    List<CargoType> listCargoTypes();

    List<Vehicle> listAuthorizedVehicles(Long companyId, Long waybillId) throws BusinessException;

    List<Driver> listDrivers(Long companyId);
}
