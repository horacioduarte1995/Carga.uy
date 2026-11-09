package uy.carga.business;

import jakarta.ejb.Remote;
import java.util.List;
import uy.carga.business.dto.CreateWaybillRequest;
import uy.carga.business.exception.AccessDeniedException;
import uy.carga.business.exception.BusinessException;
import uy.carga.domain.Driver;
import uy.carga.domain.Waybill;
import uy.carga.domain.Industry;
import uy.carga.domain.CargoType;
import uy.carga.domain.Vehicle;

@Remote
public interface WaybillServiceRemote {

    Waybill createWaybill(Actor actor, String createdBy, CreateWaybillRequest request)
            throws AccessDeniedException, BusinessException;

    Waybill assignVehicleAndDriver(Actor actor, Long waybillId, Long vehicleId, Long driverId)
            throws AccessDeniedException, BusinessException;

    List<Waybill> listByCompany(Actor actor) throws AccessDeniedException;

    Waybill get(Actor actor, Long waybillId) throws AccessDeniedException, BusinessException;

    List<Industry> listIndustries();

    List<CargoType> listCargoTypes();

    List<Vehicle> listAuthorizedVehicles(Actor actor, Long waybillId)
            throws AccessDeniedException, BusinessException;

    List<Driver> listDrivers(Actor actor) throws AccessDeniedException;
}
