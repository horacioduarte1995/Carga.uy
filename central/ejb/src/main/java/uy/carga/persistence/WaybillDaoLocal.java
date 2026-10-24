package uy.carga.persistence;

import jakarta.ejb.Local;
import java.util.List;
import uy.carga.domain.Waybill;

@Local
public interface WaybillDaoLocal {

    Waybill save(Waybill waybill);

    Waybill update(Waybill waybill);

    Waybill find(Long id);

    List<Waybill> listByCompany(Long companyId);

    List<Waybill> listAssignedToDriver(Long driverId);
}
